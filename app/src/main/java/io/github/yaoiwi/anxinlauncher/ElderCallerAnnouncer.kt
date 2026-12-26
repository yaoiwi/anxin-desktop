package io.github.yaoiwi.anxinlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

/**
 * v0.9.0：家人来电语音播报；v0.11.1 增加陌生来电提醒。
 *
 * 系统来电响起（PHONE_STATE = RINGING）时，读取来电号码并与「管理家人」里的号码比对：
 *  - 命中家人且开了家人播报：播报「XX 来电话了，快接电话」；
 *  - 不在家人名单且开了陌生提醒：播报「陌生号码来电话了，请小心，不要随便转账」；
 *  - 无号码（对方隐藏号码或未允许读取通话记录）一律静默，不打扰也不泄露。纯本地，不联网。
 */
object ElderCallerAnnouncer {
    const val STRANGER_TEXT = "陌生号码来电话了，请小心，不要随便转账"
    /** 号码规整：只保留数字，去掉 +86 / 0086 前缀；不足 4 位视为无效 */
    fun normalize(number: String?): String {
        val digits = number?.filter { it.isDigit() }.orEmpty()
        if (digits.length < 4) return ""
        return when {
            digits.startsWith("0086") && digits.length > 7 -> digits.drop(4)
            digits.startsWith("86") && digits.length > 7 -> digits.drop(2)
            else -> digits
        }
    }

    /**
     * 两个号码是否算同号：短号（<7 位）必须完全一致；
     * 长号（手机 11 位 / 带区号座机）比较末 8 位，兼容 +86、区号写法差异。
     */
    fun matches(a: String?, b: String?): Boolean {
        val x = normalize(a)
        val y = normalize(b)
        if (x.isEmpty() || y.isEmpty()) return false
        if (x.length < 7 || y.length < 7) return x == y
        return x.takeLast(8) == y.takeLast(8)
    }

    /** 到来电号码匹配家人，命中返回该家人（纯函数，便于单测） */
    fun matchFamily(number: String?, contacts: List<FamilyContact>): FamilyContact? =
        contacts.firstOrNull { it.phone.isNotBlank() && matches(it.phone, number) }

    /** 播报文本；非家人或空名返回空串（不播） */
    fun announcement(contact: FamilyContact?): String {
        val name = contact?.name?.trim().orEmpty()
        if (name.isEmpty()) return ""
        return "${name.take(12)}来电话了，快接电话"
    }

    /** 是否应按陌生号码提醒：开关开启、号码有效、且不在家人名单 */
    fun shouldWarnStranger(number: String?, contacts: List<FamilyContact>, warnStranger: Boolean): Boolean =
        warnStranger && normalize(number).isNotEmpty() && matchFamily(number, contacts) == null

    /** 陌生来电播报文本；号码无效（隐藏号码）返回空串，不播 */
    fun strangerAnnouncement(number: String?): String =
        if (normalize(number).isEmpty()) "" else STRANGER_TEXT

    /**
     * 决定这次来电要播报什么：命中家人按家人播报（受 [announceFamily] 控制），
     * 否则按陌生号码提醒（受 [warnStranger] 控制）；都没有或号码无效返回空串。
     */
    fun announcementFor(
        number: String?,
        contacts: List<FamilyContact>,
        announceFamily: Boolean,
        warnStranger: Boolean,
    ): String {
        val hit = matchFamily(number, contacts)
        return when {
            hit != null -> if (announceFamily) announcement(hit) else ""
            else -> if (shouldWarnStranger(number, contacts, warnStranger)) strangerAnnouncement(number) else ""
        }
    }
}

/** 来电状态广播：响铃时播报家人姓名（清单里只接收系统 PHONE_STATE） */
class ElderCallerAnnounceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        // v0.12.0：从安心桌面拨出的系统电话挂断后自动回桌面（其他状态正常处理播报）
        if (state == TelephonyManager.EXTRA_STATE_OFFHOOK) {
            lastCallState = state
            val app = context.applicationContext
            // 拨号后 10 分钟内接通，才算「从桌面拨出的电话」；无论是否算都清掉拨号标记，避免过期误判
            lastCallFromLauncher = ElderCallReturn.isLauncherCall(
                ElderCallReturn.dialAtMs(app), System.currentTimeMillis(), ElderCallReturn.enabled(app)
            )
            // v0.15.2：持久化本次接通记录，通话中途进程被杀后挂断广播仍能恢复「从桌面拨出」状态
            if (lastCallFromLauncher) ElderCallReturn.markCallConnectedFromHome(app)
            else ElderCallReturn.clearCallConnected(app)
            ElderCallReturn.clear(app)
            return
        }
        if (state == TelephonyManager.EXTRA_STATE_IDLE) {
            lastCallState = state
            lastNumber = ""
            val app = context.applicationContext
            val nowMs = System.currentTimeMillis()
            // v0.15.2：进程被杀后内存 lastCallFromLauncher 丢失，用持久化 OFFHOOK 记录兜底；
            // 同时无论本次是否拉回，都清掉拨号/接通标记（修复未接通就取消拨号时 dialAtMs 残留 10 分钟的漏洞）
            val persistedMatch = ElderCallReturn.shouldReturnForPersistedCall(
                try { ElderPrefs(app).callFromHomeOffhookAtMs } catch (_: Throwable) { 0L },
                nowMs,
                true,
            )
            val shouldHandle = try { ElderCallReturn.enabled(app) && (lastCallFromLauncher || persistedMatch) } catch (_: Throwable) { false }
            lastCallFromLauncher = false
            ElderCallReturn.clear(app)
            ElderCallReturn.clearCallConnected(app)
            if (shouldHandle) {
                try {
                    val pending = goAsync()
                    val idleAtMs = nowMs
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        try {
                            if (!ElderCallReturn.enabled(app)) {
                                pending.finish()
                                return@postDelayed
                            }
                            // v0.15.6：延迟这 1 秒内若有新来电响铃/新拨号，不拽回来电界面
                            val ep = ElderPrefs(app)
                            if (!ElderCallReturn.shouldRunDelayedCallReturn(
                                    lastCallState,
                                    ep.callFromHomeAtMs,
                                    idleAtMs,
                                    ep.callFromHomeOffhookAtMs,
                                )
                            ) {
                                try { pending.finish() } catch (_: Throwable) {}
                                return@postDelayed
                            }
                            // v0.15.1：挂断后 1 秒从服务实时窗口读取前台包名（服务未连时回退 3 秒内新鲜缓存）
                            val fg = WeChatCallAccessibilityService.instance?.recentForegroundPackage()
                            if (ElderCallReturn.shouldPullHomeForCallEnd(fg, app.packageName)) {
                                val ok = ElderCallReturn.returnHome(app)
                                ElderLog.log(app, "CALL", (if (ok) "通话结束，已自动回到安心桌面" else "通话结束，自动回桌面被系统拦截") + "（前台=$fg）")
                            } else {
                                ElderLog.log(app, "CALL", "通话结束，但用户已主动切到其他应用（$fg），不强行拉回")
                            }
                        } catch (_: Throwable) {}
                        try { pending.finish() } catch (_: Throwable) {}
                    }, 1_000L)
                } catch (_: Throwable) {}
            }
            return
        }
        if (state != TelephonyManager.EXTRA_STATE_RINGING) return
        val app = context.applicationContext
        // v0.15.4：呼叫等待（本机通话中又有来电响铃）不清除已接通标记，否则挂断后不再自动回桌面
        val persistedOffhook = try { ElderPrefs(app).callFromHomeOffhookAtMs } catch (_: Throwable) { 0L }
        if (ElderCallReturn.shouldClearTrackingOnRinging(lastCallState, persistedOffhook)) {
            lastCallFromLauncher = false // 全新来电，之前的未接通拨号标记作废
            ElderCallReturn.clear(app)
            ElderCallReturn.clearCallConnected(app)
        }
        lastCallState = state
        val prefs = try { ElderPrefs(app) } catch (_: Throwable) { return }
        // v0.11.1：家人播报和陌生提醒任一开启都需要读取来电号码
        if (!prefs.announceCaller && !prefs.warnStranger) return
        val number = try {
            @Suppress("DEPRECATION")
            intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        } catch (_: Throwable) { null }
        if (number.isNullOrBlank()) return
        val now = System.currentTimeMillis()
        // 同一次来电系统可能重复发 RINGING，1 分钟内同号只播一次
        if (number == lastNumber && now - lastAt < 60_000L) return
        val contacts = try { ElderFamilyStore(app).load() } catch (_: Throwable) { emptyList() }
        val hit = ElderCallerAnnouncer.matchFamily(number, contacts)
        val text = ElderCallerAnnouncer.announcementFor(
            number = number,
            contacts = contacts,
            announceFamily = prefs.announceCaller,
            warnStranger = prefs.warnStranger,
        )
        if (text.isEmpty()) return
        lastNumber = number
        lastAt = now
        val tail = number.filter { it.isDigit() }.takeLast(4)
        ElderLog.log(
            app, "CALL",
            if (hit != null) "家人来电播报：${hit.name}（号码尾号 $tail）"
            else "陌生来电播报（号码尾号 $tail）",
        )
        try {
            val pending = goAsync()
            // 来电时屏幕刚亮、系统可能正处于省电策略：短暂持有唤醒锁，避免 TTS 刚读一半被打断
            val wakeLock = try {
                (app.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager)
                    ?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "anxin:callerAnnounce")
                    ?.apply { acquire(16_000L) }
            } catch (_: Throwable) { null }
            val done = {
                try { wakeLock?.release() } catch (_: Throwable) {}
                try { pending.finish() } catch (_: Throwable) {}
            }
            ElderSpeech.speak(app, text) {}
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ done() }, 15_000L)
        } catch (_: Throwable) {
            ElderSpeech.speak(app, text)
        }
    }

    private companion object {
        @Volatile private var lastNumber: String = ""
        @Volatile private var lastAt: Long = 0L
        @Volatile private var lastCallState: String = ""
        @Volatile private var lastCallFromLauncher: Boolean = false
    }
}
