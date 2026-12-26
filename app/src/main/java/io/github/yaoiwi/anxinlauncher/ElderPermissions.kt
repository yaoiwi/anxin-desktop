package io.github.yaoiwi.anxinlauncher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * 首次使用权限引导的清单与纯逻辑（v0.5.4）。
 *
 * 设计原则：
 * - 纯本地、无 root、不申请存储权限；通讯录权限不放进首次集中引导，只在「打电话」内置通讯录页按需单独申请；
 * - 首次进入「子女设置」时集中逐项说明用途并请求，可逐项允许、一次允许或全部跳过；
 * - 每项权限都对应一个可降级的基础功能，拒绝后长辈桌面仍可正常使用；
 * - 之后可在设置页「权限管理」随时补齐。
 */
object ElderPermissions {
    data class Item(
        val key: String,
        val title: String,
        val reason: String,
        val permission: String,
        val minSdk: Int = Build.VERSION_CODES.O,
    )

    val CALL = Item(
        key = "call",
        title = "一键直拨电话",
        reason = "点家人卡片直接呼出；不给也能打开系统拨号盘，由老人按绿色键确认",
        permission = Manifest.permission.CALL_PHONE,
    )
    val DEFAULT_SIM = Item(
        key = "default_sim",
        title = "沿用系统默认电话卡",
        reason = "双卡手机拨号直接使用系统默认卡，不再每次弹窗选卡；只读取电话卡状态，不读通讯录",
        permission = Manifest.permission.READ_PHONE_STATE,
    )
    val CALL_LOG = Item(
        key = "call_log",
        title = "未接来电提醒",
        reason = "桌面时钟下提示漏接电话，点一下直接回拨",
        permission = Manifest.permission.READ_CALL_LOG,
    )
    val NOTIFICATION = Item(
        key = "notification",
        title = "提醒通知",
        reason = "吃药、复诊、缴费、生日到点在锁屏全屏大字提醒",
        // API 33 常量被内联，写成字符串避免 InlinedApi 告警（值与系统常量一致）
        permission = "android.permission.POST_NOTIFICATIONS",
        minSdk = Build.VERSION_CODES.TIRAMISU,
    )
    val SOS_SMS = Item(
        key = "sos_sms",
        title = "紧急求助自动短信",
        reason = "长按 2 秒进紧急求助时，自动给家人发求助短信（默认关闭，需再开开关）",
        permission = Manifest.permission.SEND_SMS,
    )
    val LOCATION = Item(
        key = "location",
        title = "求助短信附位置",
        reason = "求助短信带上最后已知位置；不给则附紧急信息卡里的家庭住址",
        permission = Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    val ALL: List<Item> = listOf(CALL, DEFAULT_SIM, CALL_LOG, NOTIFICATION, SOS_SMS, LOCATION)

    /** 当前系统版本需要/支持的权限项（通知权限仅 Android 13+ 存在） */
    fun itemsFor(sdkInt: Int): List<Item> = ALL.filter { sdkInt >= it.minSdk }

    /** 一次性请求时使用的全部权限数组 */
    fun allPermissions(sdkInt: Int): Array<String> =
        itemsFor(sdkInt).map { it.permission }.distinct().toTypedArray()

    fun isGranted(item: Item, status: Map<String, Boolean>): Boolean =
        status[item.permission] == true

    /** 根据授权结果推导设置页各开关应处的状态与已授权项数 */
    data class Outcome(
        val directDial: Boolean,
        val sosAutoSms: Boolean,
        val grantedCount: Int,
        val totalCount: Int,
    )

    fun evaluate(sdkInt: Int, status: Map<String, Boolean>): Outcome {
        val items = itemsFor(sdkInt)
        return Outcome(
            directDial = status[CALL.permission] == true,
            sosAutoSms = status[SOS_SMS.permission] == true,
            grantedCount = items.count { isGranted(it, status) },
            totalCount = items.size,
        )
    }

    /** 用户勾选了「不再询问」时，引导到系统应用权限设置页手动开启 */
    fun openAppSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Throwable) { /* 忽略：极少数定制系统无设置页 */ }
        }
    }
}
