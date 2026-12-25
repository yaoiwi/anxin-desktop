package io.github.yaoiwi.anxinlauncher

import androidx.core.content.edit

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * 通用提醒（v0.5.0）：复诊、缴费、生日、子女回家等，复用吃药提醒的精确闹钟与全屏提醒机制。
 * 纯逻辑与 Android 解耦，JVM 单测直接覆盖清洗与下一次触发时间计算。
 */
enum class ReminderRepeat(val label: String) {
    ONCE("仅一次"),
    DAILY("每天"),
    MONTHLY("每月"),
    YEARLY("每年"),
    ;
    companion object {
        fun of(raw: String): ReminderRepeat = values().firstOrNull { it.name == raw } ?: ONCE
    }
}

data class ElderReminder(
    val id: String,
    val title: String,
    /** 仅一次：yyyy-MM-dd；每月/每年：MM-dd；每天：空 */
    val date: String = "",
    val time: String,
    val note: String = "",
    val repeat: ReminderRepeat = ReminderRepeat.ONCE,
)

object ElderReminders {
    const val MAX_REMINDERS = 12
    const val TITLE_MAX = 16
    const val NOTE_MAX = 40
    private val MM_DD = Regex("""^(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])$""")

    fun isValidDate(date: String, repeat: ReminderRepeat): Boolean = when (repeat) {
        ReminderRepeat.DAILY -> true
        ReminderRepeat.ONCE -> try {
            LocalDate.parse(date.trim(), DateTimeFormatter.ISO_LOCAL_DATE)
            true
        } catch (_: Throwable) { false }
        ReminderRepeat.MONTHLY, ReminderRepeat.YEARLY -> MM_DD.matches(date.trim())
    }

    fun sanitize(raw: List<ElderReminder>): List<ElderReminder> {
        val out = LinkedHashMap<String, ElderReminder>()
        for (r in raw) {
            val title = r.title.trim().take(TITLE_MAX)
            val time = ElderMeds.normalizeTime(r.time)
            if (title.isEmpty() || time == null || !isValidDate(r.date, r.repeat)) continue
            val d = if (r.repeat == ReminderRepeat.DAILY) "" else r.date.trim()
            val key = "$title|$d|$time|${r.repeat.name}"
            if (out.containsKey(key)) continue
            out[key] = r.copy(
                id = r.id.trim().ifEmpty { "rem:$key:${out.size}" },
                title = title,
                date = d,
                time = time,
                note = r.note.trim().take(NOTE_MAX),
            )
            if (out.size >= MAX_REMINDERS) break
        }
        return out.values.toList()
    }

    /** 下一次触发时刻（毫秒），没有未来安排返回 null */
    fun nextFireAt(
        r: ElderReminder,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val lt = LocalTime.parse(ElderMeds.normalizeTime(r.time) ?: return null)
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        return when (r.repeat) {
            ReminderRepeat.DAILY -> ElderMeds.nextFireAt(r.time, nowMillis, zone)
            ReminderRepeat.ONCE -> {
                val d = try { LocalDate.parse(r.date, DateTimeFormatter.ISO_LOCAL_DATE) } catch (_: Throwable) { return null }
                val fire = ZonedDateTime.of(d, lt, zone).toInstant().toEpochMilli()
                fire.takeIf { it > nowMillis }
            }
            ReminderRepeat.MONTHLY, ReminderRepeat.YEARLY -> {
                val md = r.date.trim()
                if (!MM_DD.matches(md)) return null
                val month = md.substring(0, 2).toInt()
                val day = md.substring(3, 5).toInt()
                val years = if (r.repeat == ReminderRepeat.MONTHLY) 0..1 else 0..2
                val candidates = ArrayList<Long>(26)
                for (yOff in years) {
                    for (mOff in 0..(if (r.repeat == ReminderRepeat.MONTHLY) 12 else 0)) {
                        val ym = now.toLocalDate().plusYears(yOff.toLong()).withMonth(1).withDayOfMonth(1)
                            .plusMonths((month - 1).toLong() + mOff.toLong())
                        val safeDay = day.coerceAtMost(ym.lengthOfMonth())
                        candidates.add(ZonedDateTime.of(ym.withDayOfMonth(safeDay), lt, zone).toInstant().toEpochMilli())
                    }
                }
                candidates.filter { it > nowMillis }.minOrNull()
            }
        }
    }

    /** 最近一条提醒及其触发时刻 */
    fun soonest(
        reminders: List<ElderReminder>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Pair<ElderReminder, Long>? = reminders.mapNotNull { r ->
        nextFireAt(r, nowMillis, zone)?.let { r to it }
    }.minByOrNull { it.second }

    fun toJson(list: List<ElderReminder>): String {
        val arr = JSONArray()
        for (r in sanitize(list)) {
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("title", r.title)
                    .put("date", r.date)
                    .put("time", r.time)
                    .put("note", r.note)
                    .put("repeat", r.repeat.name),
            )
        }
        return arr.toString()
    }

    fun fromJson(text: String): List<ElderReminder> {
        if (text.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(text)
            val list = ArrayList<ElderReminder>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    ElderReminder(
                        id = o.optString("id", ""),
                        title = o.optString("title", ""),
                        date = o.optString("date", ""),
                        time = o.optString("time", ""),
                        note = o.optString("note", ""),
                        repeat = ReminderRepeat.of(o.optString("repeat", "ONCE")),
                    ),
                )
            }
            sanitize(list)
        } catch (_: Exception) { emptyList() }
    }
}

/** 通用提醒本地存储（与吃药记录分开，互不影响） */
class ElderRemindersStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("elder_reminders", Context.MODE_PRIVATE)

    fun load(): List<ElderReminder> = ElderReminders.fromJson(sp.getString("items", "").orEmpty())

    fun save(list: List<ElderReminder>): List<ElderReminder> {
        val clean = ElderReminders.sanitize(list)
        sp.edit { putString("items", ElderReminders.toJson(clean)) }
        return clean
    }
}
