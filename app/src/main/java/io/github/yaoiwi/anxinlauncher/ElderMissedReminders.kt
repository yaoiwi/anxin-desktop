package io.github.yaoiwi.anxinlauncher

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * v0.8.0：错过提醒的当天补提示（纯逻辑，JVM 单测直接覆盖）。
 *
 * 场景：吃药 / 复诊等提醒到点时手机没电、关机或被系统拦住，没弹出来，老人也就没确认。
 * 当天回到桌面时提示一次「今天还有 N 项没确认」，点开后确认（已服用 / 知道了）即消失；
 * 超过一小时的宽限才提示，避免刚弹出提醒页还没点就误报。只提示「今天」的，不翻旧账。
 */
data class MissedReminderItem(
    val kind: String,
    val id: String,
    val title: String,
    val time: String,
) {
    companion object {
        const val KIND_MED = "med"
        const val KIND_REMINDER = "reminder"
    }
}

object ElderMissedReminders {
    /** 到点超过 1 小时仍未确认才算错过 */
    const val GRACE_MS = 60 * 60 * 1000L

    fun todayKey(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toString()

    /** 通用提醒确认记录键：日期 + 提醒 id（按天去重，第二天自动失效） */
    fun ackKey(dateKey: String, id: String): String = "$dateKey|$id"

    /** 今天这个时间点已经过去多久（毫秒）；时间非法返回 null */
    private fun lateMillis(time: String, nowMillis: Long, zone: ZoneId): Long? {
        val t = ElderMeds.normalizeTime(time) ?: return null
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val plan = ZonedDateTime.of(now.toLocalDate(), LocalTime.parse(t), zone)
        return nowMillis - plan.toInstant().toEpochMilli()
    }

    /** 今天已到点超过宽限、且还没点「已服用」的药 */
    fun missedMeds(
        meds: List<ElderMed>,
        takenTodayIds: Set<String>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<MissedReminderItem> {
        val out = ArrayList<MissedReminderItem>()
        for (m in meds) {
            if (m.id in takenTodayIds) continue
            val late = lateMillis(m.time, nowMillis, zone) ?: continue
            if (late >= GRACE_MS) {
                out.add(MissedReminderItem(MissedReminderItem.KIND_MED, m.id, m.name, m.time))
            }
        }
        return out.sortedBy { it.time }
    }

    /** 通用提醒今天是否到期（仅一次看完整日期，每月 / 每年看月日，每天恒到期） */
    fun isDueToday(r: ElderReminder, date: LocalDate): Boolean = when (r.repeat) {
        ReminderRepeat.DAILY -> true
        ReminderRepeat.ONCE -> r.date.trim() == date.toString()
        ReminderRepeat.MONTHLY, ReminderRepeat.YEARLY -> {
            val md = r.date.trim()
            md.length == 5 && md == "%02d-%02d".format(date.monthValue, date.dayOfMonth)
        }
    }

    /** 今天已到点超过宽限、且还没点「知道了」的通用提醒 */
    fun missedReminders(
        reminders: List<ElderReminder>,
        ackedKeys: Set<String>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<MissedReminderItem> {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val date = now.toLocalDate()
        val dateKey = date.toString()
        val out = ArrayList<MissedReminderItem>()
        for (r in reminders) {
            if (!isDueToday(r, date)) continue
            if (ackKey(dateKey, r.id) in ackedKeys) continue
            val late = lateMillis(r.time, nowMillis, zone) ?: continue
            if (late >= GRACE_MS) {
                out.add(MissedReminderItem(MissedReminderItem.KIND_REMINDER, r.id, r.title, r.time))
            }
        }
        return out.sortedBy { it.time }
    }

    /** 汇总当天所有未确认项（先药后日程，各自按时间排序） */
    fun collect(
        meds: List<ElderMed>,
        takenTodayIds: Set<String>,
        reminders: List<ElderReminder>,
        ackedKeys: Set<String>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<MissedReminderItem> =
        missedMeds(meds, takenTodayIds, nowMillis, zone) + missedReminders(reminders, ackedKeys, nowMillis, zone)
}
