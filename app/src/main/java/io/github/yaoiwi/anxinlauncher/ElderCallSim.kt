package io.github.yaoiwi.anxinlauncher

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

/**
 * v0.7.3：双卡拨号沿用「系统默认电话卡」，不再每次弹窗选卡。
 *
 * 原理：
 *  - Android 5.1+ 的 ACTION_CALL / ACTION_DIAL 支持 `TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE`；
 *  - 通过 `getDefaultOutgoingPhoneAccount("tel")` / `getUserSelectedOutgoingPhoneAccount()` 读取
 *    系统里已设好的默认通话卡，把它明确放进 Intent，第三方拨号路径就不再弹选卡框；
 *  - 读取电话账户需要 `READ_PHONE_STATE` 运行时权限；没有授权时什么都不改，由系统照旧处理；
 *  - 若系统把通话卡设成「每次都询问」，则依次退到系统默认语音卡 / 流量卡 / 卡1，
 *    仍然避免每次弹窗（并在设置页与日志里写明用了哪张卡）。
 * v0.8.1：设置页「默认电话卡」可选「跟随系统 / 卡1 / 卡2」，指定卡槽优先于系统默认，
 * 插卡变化后指定卡槽没检测到卡会自动回落到系统默认卡，不会拨不出去。
 */
object ElderCallSim {
    private const val TAG = "CALLSIM"
    private const val EXTRA_SLOT = "com.android.phone.extra.slot"
    private const val EXTRA_FORCE_SLOT = "com.android.phone.force.slot"
    private const val EXTRA_SUBSCRIPTION = "subscription"

    /** 纯逻辑模型：不直接依赖 Android 对象，便于 JVM 单测 */
    data class Account(
        val id: String,
        val subId: Int? = null,
        val slotIndex: Int? = null,
    )

    data class Selection(
        val accountId: String,
        val subId: Int?,
        val slotIndex: Int?,
        val source: String,
    )

    fun parseSubId(accountId: String): Int? = accountId.trim().toIntOrNull()?.takeIf { it >= 0 }

    /**
     * 选出要使用的电话卡（纯函数）。优先级：
     * 应用内指定卡槽 → 系统默认通话卡 → 用户已选通话卡 → 唯一可用卡 → 系统默认语音卡 → 系统默认流量卡 → 第一个可用卡。
     * [preferredSlot] 为 null 或负数表示跟随系统；指定卡槽没插卡时自动回落到后面的系统依据。
     */
    fun pickDefault(
        accounts: List<Account>,
        defaultOutgoingId: String?,
        userSelectedId: String?,
        defaultVoiceSubId: Int?,
        defaultDataSubId: Int?,
        preferredSlot: Int? = null,
    ): Selection? {
        if (accounts.isEmpty()) return null
        fun pick(predicate: (Account) -> Boolean, source: String): Selection? =
            accounts.firstOrNull(predicate)?.let { Selection(it.id, it.subId, it.slotIndex, source) }

        if (preferredSlot != null && preferredSlot >= 0) {
            pick({ it.slotIndex == preferredSlot }, "应用内指定")?.let { return it }
        }
        pick({ !defaultOutgoingId.isNullOrEmpty() && it.id == defaultOutgoingId }, "系统默认通话卡")?.let { return it }
        pick({ !userSelectedId.isNullOrEmpty() && it.id == userSelectedId }, "系统已选通话卡")?.let { return it }
        if (accounts.size == 1) {
            val only = accounts[0]
            return Selection(only.id, only.subId, only.slotIndex, "唯一电话卡")
        }
        pick({ it.subId != null && it.subId == defaultVoiceSubId }, "系统默认语音卡")?.let { return it }
        pick({ it.subId != null && it.subId == defaultDataSubId }, "系统默认流量卡")?.let { return it }
        val first = accounts.minByOrNull { it.slotIndex ?: Int.MAX_VALUE } ?: accounts[0]
        return Selection(first.id, first.subId, first.slotIndex, "首个可用电话卡（系统未设默认卡）")
    }

    fun hasPhoneState(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    /** 是否值得为了默认电话卡申请一次电话状态权限（无电话硬件或明确单卡时不打扰） */
    fun mayNeedPermission(context: Context): Boolean {
        if (hasPhoneState(context)) return false
        val pm = context.packageManager
        if (!pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) return false
        return try {
            val tm = context.getSystemService(TelephonyManager::class.java) ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                tm.activeModemCount > 1
            } else {
                @Suppress("DEPRECATION")
                tm.phoneCount > 1
            }
        } catch (_: Throwable) {
            // 部分 ROM 查卡槽数也要权限；拿不到时按双卡处理，让用户决定是否允许
            true
        }
    }

    /**
     * 把系统默认电话卡写进拨号 Intent。成功返回 true；未授权 / 无电话卡 / 异常返回 false。
     */
    fun applyDefaultSim(context: Context, intent: Intent): Boolean {
        val resolved = resolve(context)
        if (resolved == null) {
            ElderLog.log(
                context, TAG,
                "未指定电话卡(READ_PHONE_STATE=${hasPhoneState(context)})，交由系统处理 action=${intent.action}",
            )
            return false
        }
        val handle = resolved.first
        val sel = resolved.second
        try {
            intent.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
            if (sel.slotIndex != null) {
                intent.putExtra(EXTRA_SLOT, sel.slotIndex)
                if (intent.action == Intent.ACTION_CALL) {
                    intent.putExtra(EXTRA_FORCE_SLOT, true)
                }
            }
            if (sel.subId != null) intent.putExtra(EXTRA_SUBSCRIPTION, sel.subId)
            ElderLog.log(
                context, TAG,
                "拨号使用「${cardLabel(sel.slotIndex)}」(${sel.source}) account=${handle.id} " +
                    "slot=${sel.slotIndex ?: "-"} sub=${sel.subId ?: "-"} action=${intent.action}",
            )
            return true
        } catch (_: Throwable) {
            return false
        }
    }

    /** 设置页 / 日志里的当前默认卡说明 */
    fun status(context: Context): String {
        if (!hasPhoneState(context)) {
            return "未允许读取电话状态，无法识别卡1/卡2；点此授权后可选默认电话卡"
        }
        val preferred = preferredSlot(context)
        val resolved = resolve(context) ?: return "未检测到可用电话卡"
        val count = resolved.third
        val sel = resolved.second
        if (count <= 1) {
            return if (preferred >= 0) "单卡，无需选择（已设 ${cardLabel(preferred)}，插卡后生效）" else "单卡，无需选择"
        }
        return when {
            preferred < 0 -> "双卡：跟随系统，现在用${cardLabel(sel.slotIndex)}（${sel.source}）"
            sel.source == "应用内指定" -> "双卡：固定用${cardLabel(sel.slotIndex)}（应用内指定）"
            else -> "双卡：设置的${cardLabel(preferred)}没检测到卡，暂用${cardLabel(sel.slotIndex)}（${sel.source}）"
        }
    }

    /** 应用内选择的默认卡槽：-1 跟随系统 / 0 卡1 / 1 卡2（读取失败按跟随系统处理） */
    fun preferredSlot(context: Context): Int =
        try { ElderPrefs(context).preferredSimSlot } catch (_: Throwable) { -1 }

    /** 写入运行日志抬头的一行电话卡摘要 */
    fun describeForLog(context: Context): String {
        if (!hasPhoneState(context)) return "未授权READ_PHONE_STATE"
        return try {
            val tm = context.getSystemService(TelecomManager::class.java)
            val handles = tm?.callCapablePhoneAccounts.orEmpty()
            if (handles.isEmpty()) return "无可用电话账户"
            val resolved = resolve(context)
            val sel = resolved?.second
            val slots = slotMap(context)
            val accounts = handles.joinToString(",") { h ->
                val sub = parseSubId(h.id)
                val slot = sub?.let { slots[it] }
                val slotText = if (slot != null && slot >= 0) "卡槽${slot + 1}" else "卡槽?"
                "${h.id}($slotText)"
            }
            if (sel == null) "账户=[$accounts] 未选出默认"
            else "账户数=${handles.size} [$accounts] 选中=${sel.accountId}(${cardLabel(sel.slotIndex)},${sel.source})"
        } catch (_: Throwable) {
            "读取失败"
        }
    }

    fun cardLabel(slotIndex: Int?): String {
        val slot = slotIndex ?: return "默认卡"
        return if (slot >= 0) "卡${slot + 1}" else "默认卡"
    }

    @SuppressLint("MissingPermission")
    private fun slotMap(context: Context): Map<Int, Int> {
        return try {
            val sm = context.getSystemService(SubscriptionManager::class.java) ?: return emptyMap()
            sm.activeSubscriptionInfoList.orEmpty()
                .associate { it.subscriptionId to it.simSlotIndex }
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolve(context: Context): Triple<PhoneAccountHandle, Selection, Int>? {
        if (!hasPhoneState(context)) return null
        val tm = context.getSystemService(TelecomManager::class.java) ?: return null
        val handles = try { tm.callCapablePhoneAccounts } catch (_: Throwable) { emptyList() }
        if (handles.isEmpty()) return null
        val slots = slotMap(context)
        val accounts = handles.map { h ->
            val sub = parseSubId(h.id)
            val slot = sub?.let { sid -> slots[sid]?.takeIf { it >= 0 } }
            Account(id = h.id, subId = sub, slotIndex = slot)
        }
        val defaultOut = try { tm.getDefaultOutgoingPhoneAccount(PhoneAccount.SCHEME_TEL)?.id } catch (_: Throwable) { null }
        val userSel = try { tm.userSelectedOutgoingPhoneAccount?.id } catch (_: Throwable) { null }
        val voiceSub = try { SubscriptionManager.getDefaultVoiceSubscriptionId() } catch (_: Throwable) { -1 }
        val dataSub = try { SubscriptionManager.getDefaultDataSubscriptionId() } catch (_: Throwable) { -1 }
        val selection = pickDefault(
            accounts = accounts,
            defaultOutgoingId = defaultOut,
            userSelectedId = userSel,
            defaultVoiceSubId = voiceSub.takeIf { it >= 0 },
            defaultDataSubId = dataSub.takeIf { it >= 0 },
            preferredSlot = preferredSlot(context).takeIf { it >= 0 },
        ) ?: return null
        val handle = handles.firstOrNull { it.id == selection.accountId } ?: handles.first()
        return Triple(handle, selection, handles.size)
    }
}
