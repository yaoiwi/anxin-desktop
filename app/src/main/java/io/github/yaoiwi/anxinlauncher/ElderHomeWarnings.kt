package io.github.yaoiwi.anxinlauncher

/**
 * v0.12.0：首页「异常才出现」提示条（参考乐龄桌面「正常时安静，异常时大声」）。
 * 平时不显示；只有保活里系统能检测的项没做好时才在桌面顶部出现一条，点一下直达保活检查。
 *
 * v0.13.0：补上「助手掉线」提示——无障碍服务、通知使用权都属于系统随时可能收回的特殊授权，
 * 回桌面时（onResume 刷新）检查一次，掉线才显示黄条并直达对应系统设置页。
 */
object ElderHomeWarnings {
    /** 点击黄条跳到系统无障碍设置 */
    const val TARGET_ACCESSIBILITY = "accessibility"
    /** 点击黄条跳到系统通知使用权设置 */
    const val TARGET_NOTIFICATION_ACCESS = "notification_access"

    data class ServiceWarning(val target: String, val text: String)

    fun issues(status: ElderKeepAlive.Status): List<String> = buildList {
        if (!status.notificationsOn) add("通知")
        if (!status.isDefaultHome) add("默认桌面")
        if (!status.batteryIgnored) add("电池优化")
        if (status.backgroundRestricted) add("后台限制")
    }

    fun banner(issues: List<String>): String =
        if (issues.isEmpty()) ""
        else "还有 ${issues.size} 项没设置好（${issues.joinToString("、")}），点这里处理 ›"

    /** 桌面卡片里有没有依赖「微信通话助手」无障碍的入口（微信通话 / 专属卡 / 微信扫码收款码） */
    fun needsWeChatHelper(tiles: List<String>): Boolean = tiles.any {
        ElderGuard.isWeChatKey(it) || it == ElderGuard.ACTION_WX_SCAN || it == ElderGuard.ACTION_WX_RECEIVE_QR
    }

    /**
     * 判断需要提示的「掉线」情况（纯函数便于单测）：
     *  - 无障碍：桌面有微信/扫码卡片，且系统无障碍里确实开启过本服务，但服务当前没连上（被系统杀了）；
     *    从未开启过属于「还没配置」，不在首页反复提示，留给首次向导与一键体检；
     *  - 通知使用权：短信报平安 / 找手机已开启，但通知使用权被系统收回（常见于清数据、系统升级后）。
     */
    fun serviceWarnings(
        needsWeChatHelper: Boolean,
        accessibilityEnabledInSettings: Boolean,
        accessibilityConnected: Boolean,
        remoteSmsOn: Boolean,
        notificationAccess: Boolean,
    ): List<ServiceWarning> = buildList {
        if (needsWeChatHelper && accessibilityEnabledInSettings && !accessibilityConnected) {
            add(
                ServiceWarning(
                    TARGET_ACCESSIBILITY,
                    "微信通话助手被系统关闭了，点这里重新开启 ›",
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
    }
}
