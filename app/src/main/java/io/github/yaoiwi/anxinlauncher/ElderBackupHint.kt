package io.github.yaoiwi.anxinlauncher

/**
 * v0.9.0：备份超期提醒的纯逻辑。
 * 超过 7 天没有导出备份，或者有数据但从没导出过，就在首页和设置页温和提示一次。
 */
object ElderBackupHint {
    const val OVERDUE_DAYS = 7
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    /** 距上次导出过了几天（按完整天数向下取整，刚刚导出算今天）；从未导出或时间异常返回 -1 */
    fun daysSince(lastMs: Long, nowMs: Long): Int {
        if (lastMs <= 0L || nowMs < lastMs) return -1
        return ((nowMs - lastMs) / DAY_MS).toInt().coerceAtLeast(0)
    }

    /** 是否需要提醒导出备份 */
    fun shouldRemind(lastMs: Long, nowMs: Long, hasData: Boolean): Boolean {
        if (!hasData) return false
        if (lastMs <= 0L) return true
        return nowMs - lastMs >= OVERDUE_DAYS * DAY_MS
    }

    /** 设置页「导出备份」一行的上次导出说明 */
    fun exportSummary(lastMs: Long, nowMs: Long): String {
        val base = "把桌面卡片、信息卡、家人列表和界面偏好存成一个 JSON 文件（不含 PIN），换手机/备份用"
        val days = daysSince(lastMs, nowMs)
        val tail = when {
            days < 0 -> "还没有导出过备份"
            days == 0 -> "上次导出：今天"
            else -> "上次导出：$days 天前"
        }
        return "$base · $tail"
    }

    /** 首页提示条文案 */
    fun bannerText(lastMs: Long, nowMs: Long): String {
        val days = daysSince(lastMs, nowMs)
        return if (days < 0) "还没有导出过备份，点这里去备份 ›"
        else "已经 $days 天没备份了，点这里去导出 ›"
    }
}
