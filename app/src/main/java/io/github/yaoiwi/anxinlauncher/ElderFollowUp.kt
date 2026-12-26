package io.github.yaoiwi.anxinlauncher

import androidx.core.content.edit

import android.content.Context

/**
 * v0.9.0：提醒未确认重复响铃的纯逻辑与本机计数。
 *
 * 首次到点响铃后，如果老人没有点「已服用 / 知道了」，超过 10 分钟仍未确认就再响一次，
 * 最多 3 次（含首次）；点「稍后提醒」会开启新的一轮（重新计 3 次）。
 * 吃药按「同一天同一服药时间」为一批，日程按「同一天同一时间」为一批。
 */
object ElderFollowUp {
    /** 两次响铃间隔：10 分钟 */
    const val INTERVAL_MS = 10 * 60_000L
    /** 最多响 3 次（含首次） */
    const val MAX_ATTEMPTS = 3

    /** 本次响铃后是否还要继续重复（attempts 是本次是第几次） */
    fun shouldRepeat(attempts: Int): Boolean = attempts in 1 until MAX_ATTEMPTS

    /** 下一轮计数 */
    fun nextAttempts(attempts: Int): Int = (attempts + 1).coerceAtMost(MAX_ATTEMPTS)

    /** 下一次重复响铃的时间 */
    fun nextFireAt(nowMs: Long): Long = nowMs + INTERVAL_MS

    /** 吃药批次键：同一天同一服药时间算一批 */
    fun medKey(dateKey: String, time: String): String = "M|$dateKey|$time"

    /** 日程批次键：同一天同一时间算一批 */
    fun reminderKey(dateKey: String, time: String): String = "R|$dateKey|$time"

    /** 从一批待确认项里剔除已完成项，返回还需要继续响的 id（纯函数） */
    fun pendingIds(allIds: List<String>, doneIds: Set<String>): List<String> =
        allIds.filter { it !in doneIds }

    /** 批次键里的日期（yyyy-MM-dd）；格式不对返回空串 */
    fun dateOf(key: String): String {
        val parts = key.split('|')
        return if (parts.size >= 3 && parts[1].length == 10) parts[1] else ""
    }

    /**
     * v0.15.7：按批次 key 生成独立 PendingIntent requestCode，避免所有批次共用同一个 requestCode 时
     * 后一个「稍后提醒 / 未确认跟进」把前一个的 PendingIntent extras 和触发时间覆盖掉。
     */
    fun followRequestCode(base: Int, key: String): Int =
        base + Math.floorMod(key.hashCode(), 20_000)

    /** 精确取消某批次后剩余需要保留的活跃 key；targetKey 为空表示取消全部 */
    fun activeKeysAfterCancel(current: Set<String>, targetKey: String?): Set<String> =
        if (targetKey.isNullOrEmpty()) emptySet() else current - targetKey

    /** 空 key 时按 id 列表生成稳定兜底批次 key，避免空 key 无法清除计数 */
    fun effectiveKey(key: String, ids: List<String>): String =
        key.trim().ifEmpty { "ids:" + ids.map { it.trim() }.filter { it.isNotEmpty() }.sorted().joinToString(",") }
}

/** 每批提醒已响次数（只存本机 SharedPreferences） */
class ElderFollowStore(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("elder_follow", Context.MODE_PRIVATE)

    fun attempts(key: String): Int = sp.getInt(key, 0)

    /** 首次到点：记为第 1 次，顺带清理 30 天前的旧键 */
    fun start(key: String): Int {
        pruneOld()
        sp.edit { putInt(key, 1) }
        return 1
    }

    /** 未确认重复响铃：次数 +1，返回新次数 */
    fun bump(key: String): Int {
        val next = ElderFollowUp.nextAttempts(attempts(key))
        sp.edit { putInt(key, next) }
        return next
    }

    fun clear(key: String) {
        if (key.isEmpty()) return
        sp.edit { remove(key) }
    }

    // —— v0.15.7：跟进闹钟活跃批次 key 注册表（供按批次精确取消 PendingIntent） ——

    @Synchronized
    fun activeFollowKeys(tag: String): Set<String> =
        sp.getStringSet("activeFollowKeys|$tag", emptySet())?.toSet() ?: emptySet()

    @Synchronized
    fun addActiveFollowKey(tag: String, key: String) {
        if (key.isEmpty()) return
        val next = HashSet(activeFollowKeys(tag))
        next.add(key)
        sp.edit { putStringSet("activeFollowKeys|$tag", next) }
    }

    @Synchronized
    fun removeActiveFollowKey(tag: String, key: String?) {
        val next = HashSet(ElderFollowUp.activeKeysAfterCancel(activeFollowKeys(tag), key))
        sp.edit { putStringSet("activeFollowKeys|$tag", next) }
    }

    private fun pruneOld() {
        try {
            val keys = sp.all.keys
            if (keys.size <= 48) return
            val cutoff = java.time.LocalDate.now().minusDays(30).toString()
            sp.edit {
                for (k in keys) {
                    val d = ElderFollowUp.dateOf(k)
                    if (d.isNotEmpty() && d < cutoff) remove(k)
                }
            }
        } catch (_: Throwable) {}
    }
}
