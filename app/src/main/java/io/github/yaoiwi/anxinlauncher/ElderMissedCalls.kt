package io.github.yaoiwi.anxinlauncher

import android.annotation.SuppressLint
import android.content.Context
import android.provider.CallLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 未接来电提醒（v0.5.0）：
 *  - 只读取系统通话记录里 TYPE_MISSED 的条目（需 READ_CALL_LOG，子女在设置里显式授权）；
 *  - 按号码聚合并按最近时间倒序，老人点一下即可回拨；
 *  - 不上传、不联网、不读取通话内容，通话记录只在内存里即时查询。
 */
data class MissedCall(
    val number: String,
    val lastAtMs: Long,
    val count: Int,
)

object ElderMissedCalls {
    /** 按号码聚合未接来电，最近一次优先（纯函数，JVM 单测可直接覆盖） */
    fun group(records: List<Pair<String, Long>>): List<MissedCall> {
        val map = LinkedHashMap<String, MissedCall>()
        for ((rawNumber, atMs) in records) {
            val number = rawNumber.trim().ifEmpty { "未知号码" }
            val prev = map[number]
            map[number] = if (prev == null) {
                MissedCall(number, atMs, 1)
            } else {
                MissedCall(number, maxOf(prev.lastAtMs, atMs), prev.count + 1)
            }
        }
        return map.values.sortedByDescending { it.lastAtMs }
    }

    fun formatTime(atMs: Long): String =
        SimpleDateFormat("M月d日 HH:mm", Locale.CHINESE).format(Date(atMs))

    /** 查询 [sinceMs] 之后的未接来电，按号码聚合；异常时返回空列表（绝不崩桌面） */
    // cursor 已在下方 use{} 中关闭；Lint 对 ?: return 链式调用误报 Recycle
    @SuppressLint("Recycle")
    fun query(context: Context, sinceMs: Long): List<MissedCall> {
        val records = ArrayList<Pair<String, Long>>(32)
        try {
            val cursor = context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE),
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.DATE} > ?",
                arrayOf(CallLog.Calls.MISSED_TYPE.toString(), sinceMs.toString()),
                "${CallLog.Calls.DATE} DESC",
            ) ?: return emptyList()
            cursor.use { c ->
                val ni = c.getColumnIndex(CallLog.Calls.NUMBER)
                val di = c.getColumnIndex(CallLog.Calls.DATE)
                while (c.moveToNext()) {
                    val number = if (ni >= 0) c.getString(ni).orEmpty() else ""
                    val date = if (di >= 0) c.getLong(di) else 0L
                    records.add(number to date)
                }
            }
        } catch (_: Throwable) { return emptyList() }
        return group(records)
    }
}
