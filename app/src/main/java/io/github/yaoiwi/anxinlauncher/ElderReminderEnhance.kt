package io.github.yaoiwi.anxinlauncher

import java.time.Instant
import java.time.ZoneId

/**
 * v0.12.0：提醒增强（参考乐龄桌面 / Senioren）。
 *
 * 1. 夜间勿扰：22:00–07:00 到点的吃药 / 日程提醒不响铃，自动推迟到早上 7:00 再提醒；
 *    紧急求助（长按 2 秒进求助页）不受影响。
 * 2. 提醒语音播报：提醒全屏页弹出时用本机 TTS 朗读药名 / 日程标题，老人不用戴眼镜看屏幕。
 * 纯逻辑，JVM 单测直接覆盖。
 */
object ElderQuietHours {
    const val START_HOUR = 22
    const val END_HOUR = 7

    /** 某个小时是否处于夜间勿扰时段（22:00–07:00，左闭右开） */
    fun isQuietHour(hour: Int, enabled: Boolean = true): Boolean =
        enabled && (hour >= START_HOUR || hour < END_HOUR)

    fun isQuietAt(nowMs: Long, enabled: Boolean = true, zone: ZoneId = ZoneId.systemDefault()): Boolean =
        isQuietHour(Instant.ofEpochMilli(nowMs).atZone(zone).hour, enabled)

    /**
     * 若正处于夜间勿扰时段，返回「早上 7:00」的时间戳（凌晨 0–7 点取当天 7:00，22–24 点取次日 7:00）；
     * 不在时段内或未开启夜间勿扰时原样返回 [nowMs]。
     */
    fun deferToMorning(nowMs: Long, enabled: Boolean = true, zone: ZoneId = ZoneId.systemDefault()): Long {
        val zdt = Instant.ofEpochMilli(nowMs).atZone(zone)
        if (!isQuietHour(zdt.hour, enabled)) return nowMs
        val base = zdt.toLocalDate().atTime(END_HOUR, 0).atZone(zone)
        val target = if (zdt.hour >= START_HOUR) base.plusDays(1) else base
        return target.toInstant().toEpochMilli()
    }

    fun summary(enabled: Boolean): String =
        if (enabled) "已开启：22:00–07:00 的吃药 / 日程提醒推迟到早上 7:00；紧急求助不受影响"
        else "未开启：夜里到点的提醒照常响铃"
}

object ElderDialSpeech {
    /** 拨号盘按键语音（纯函数）：数字原样读，* 读「星号」，# 读「井号」 */
    fun keyText(key: String): String = when (key) {
        "*" -> "星号"
        "#" -> "井号"
        else -> key.trim()
    }
}

object ElderReminderSpeech {
    /** 吃药提醒播报文本；[followUp] 表示未确认后的再次提醒 */
    fun medText(names: List<String>, followUp: Boolean = false): String {
        val clean = names.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty()) return if (followUp) "还没确认吃药，请查看提醒" else "该吃药了，请查看提醒"
        val list = clean.joinToString("、")
        return if (followUp) "还没确认吃药，请服用：$list" else "该吃药了，请服用：$list"
    }

    /** 日程提醒播报文本；[followUp] 表示未确认后的再次提醒 */
    fun generalText(titles: List<String>, followUp: Boolean = false): String {
        val clean = titles.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty()) return if (followUp) "还有日程提醒没确认，请查看" else "日程提醒，请查看"
        val list = clean.joinToString("、")
        return if (followUp) "还有日程提醒没确认：$list" else "日程提醒：$list"
    }
}
