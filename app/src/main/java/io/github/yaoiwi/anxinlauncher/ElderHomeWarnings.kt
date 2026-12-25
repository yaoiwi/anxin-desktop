package io.github.yaoiwi.anxinlauncher

/**
 * v0.12.0：首页「异常才出现」提示条（参考乐龄桌面「正常时安静，异常时大声」）。
 * 平时不显示；只有保活里系统能检测的项没做好时才在桌面顶部出现一条，点一下直达保活检查。
 */
object ElderHomeWarnings {
    fun issues(status: ElderKeepAlive.Status): List<String> = buildList {
        if (!status.notificationsOn) add("通知")
        if (!status.isDefaultHome) add("默认桌面")
        if (!status.batteryIgnored) add("电池优化")
        if (status.backgroundRestricted) add("后台限制")
    }

    fun banner(issues: List<String>): String =
        if (issues.isEmpty()) ""
        else "还有 ${issues.size} 项没设置好（${issues.joinToString("、")}），点这里处理 ›"
}
