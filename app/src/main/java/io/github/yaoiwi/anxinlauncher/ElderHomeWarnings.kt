package io.github.yaoiwi.anxinlauncher

/**
 * v0.12.0：首页「异常才出现」提示条（参考乐龄桌面「正常时安静，异常时大声」）。
 * 平时不显示；只有保活里系统能检测的项没做好时才在桌面顶部出现一条，点一下直达保活检查。
 *
 * v0.13.0：补上「助手掉线」提示——无障碍服务、通知使用权都属于系统随时可能收回的特殊授权，
 * 回桌面时（onResume 刷新）检查一次，掉线才显示黄条并直达对应系统设置页。
 */
object ElderHomeWarnings {
    /** v0.15.1：开机 / 覆盖更新 / 进程重启后的无障碍重连宽限期（宽限期内不弹「掉线」提示） */
    const val RECONNECT_GRACE_MS = 2 * 60_000L

    /**
     * v0.15.1：是否仍处于无障碍自动重连宽限期（纯函数）。
     * 开机 2 分钟内、或本应用进程启动 2 分钟内、或 APK 覆盖安装更新 2 分钟内均算宽限期。
     */
    fun isWithinReconnectGrace(
        msSinceBoot: Long,
        msSinceProcessStart: Long,
        msSinceUpdate: Long,
    ): Boolean =
        (msSinceBoot >= 0L && msSinceBoot < RECONNECT_GRACE_MS) ||
            (msSinceProcessStart >= 0L && msSinceProcessStart < RECONNECT_GRACE_MS) ||
            (msSinceUpdate >= 0L && msSinceUpdate < RECONNECT_GRACE_MS)

    /** 点击黄条跳到系统无障碍设置 */
    const val TARGET_ACCESSIBILITY = "accessibility"
    /** 点击黄条跳到系统通知使用权设置 */
    const val TARGET_NOTIFICATION_ACCESS = "notification_access"
    /** 点击黄条去重新允许「发送短信」运行时权限 */
    const val TARGET_SMS_PERMISSION = "sms_permission"

    data class ServiceWarning(val target: String, val text: String)

    fun issues(status: ElderKeepAlive.Status): List<String> = buildList {
        if (!status.notificationsOn) add("通知")
        if (status.fullScreenSettingAvailable && !status.fullScreenIntentOn) add("全屏提醒")
        if (!status.isDefaultHome) add("默认桌面")
        if (!status.batteryIgnored) add("电池优化")
        if (status.backgroundRestricted) add("后台限制")
    }

    fun banner(issues: List<String>): String =
        if (issues.isEmpty()) ""
        else "还有 ${issues.size} 项没设置好（${issues.joinToString("、")}），点这里处理 ›"

    /** 桌面卡片里有没有依赖「微信通话助手」无障碍的入口（微信通话 / 专属卡 / 微信扫码收款码） */
    fun needsWeChatHelper(tiles: List<String>): Boolean = tiles.any {
        ElderGuard.isWeChatKey(it) || it == ElderGuard.ACTION_WX_SCAN ||
            it == ElderGuard.ACTION_WX_RECEIVE_QR || it == ElderGuard.ACTION_WX_PAY
    }

    /**
     * 判断需要提示的「掉线」情况（纯函数便于单测）：
     *  - 无障碍：桌面有微信/扫码卡片，系统无障碍开关确实开着、但服务暂时没连上且已过 2 分钟重连宽限期。
     *    开关还开着说明不是「被系统关闭」，文案如实写「暂未连上」；宽限期内完全静默，避免更新后误报；
     *  - 从未开启过无障碍属于「还没配置」，不在首页反复提示，留给首次向导与家属配置清单；
     *  - 通知使用权：短信报平安 / 找手机已开启，但通知使用权被系统收回（常见于清数据、系统升级后）。
     */
    fun serviceWarnings(
        needsWeChatHelper: Boolean,
        accessibilityEnabledInSettings: Boolean,
        accessibilityConnected: Boolean,
        remoteSmsOn: Boolean,
        notificationAccess: Boolean,
        inReconnectGrace: Boolean = false,
        sosSmsOn: Boolean = false,
        smsPermissionGranted: Boolean = true,
    ): List<ServiceWarning> = buildList {
        if (needsWeChatHelper && accessibilityEnabledInSettings && !accessibilityConnected && !inReconnectGrace) {
            add(
                ServiceWarning(
                    TARGET_ACCESSIBILITY,
                    "微信通话助手暂未连上（系统开关仍开着），点这里查看 ›",
                )
            )
        }
        if (remoteSmsOn && !notificationAccess) {
            add(
                ServiceWarning(
                    TARGET_NOTIFICATION_ACCESS,
                    "短信报平安 / 找手机的通知使用权被系统关了，点这里重新开启 ›",
                )
            )
        }
        if (sosSmsOn && !smsPermissionGranted) {
            add(
                ServiceWarning(
                    TARGET_SMS_PERMISSION,
                    "紧急求助自动短信的「发送短信」权限未允许（可能被系统收回），点这里去允许 ›",
                )
            )
        }
    }
}
