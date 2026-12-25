package io.github.yaoiwi.anxinlauncher

import androidx.core.content.edit

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 吃药提醒（v0.4.1，参考 BaldPhone / Senioren 的核心功能）：
 * 子女在设置里录入药名 + 每天服用时间，到点全屏大字提醒（锁屏也会亮屏），
 * 老人点「已服用」留下确认记录；当天没吃不会连环轰炸——错过的一次不补报，只报下一个。
 *
 * 纯逻辑与 Android 解耦，JVM 单测直接覆盖：
 *  - 时间格式校验 / 列表清洗（[sanitize]）
 *  - 下一次触发时间计算（[nextFireAt] / [soonestFireAt]，跨午夜自动落到明天）
 *  - 已服用记录（[markTaken] / [pruneTaken]）
 */
data class ElderMed(
    val id: String,
    val name: String,
    /** 每天服用时间，HH:mm（24 小时制） */
    val time: String,
    val note: String = "",
    /** 本地药盒照片文件名（选填，如 pill_123.png，存 files/med_photos 下） */
    val photoFile: String = "",
)

object ElderMeds {
    const val MAX_MEDS = 8
    const val NAME_MAX = 16
    const val NOTE_MAX = 40
    private val TIME_REGEX = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

    fun isValidTime(raw: String): Boolean = TIME_REGEX.matches(raw.trim())

    fun normalizeTime(raw: String): String? {
        val t = raw.trim()
        if (!isValidTime(t)) return null
        return t
    }

    /**
     * 清洗药品列表（纯函数）：名字去空白限长（空名丢弃）、时间非法丢弃、同名同时间去重、封顶。
     */
    fun sanitize(raw: List<ElderMed>): List<ElderMed> {
        val out = LinkedHashMap<String, ElderMed>()
        for (m in raw) {
            val time = normalizeTime(m.time) ?: continue
            val name = m.name.trim()
            if (name.isEmpty()) continue
            val key = "${name.take(NAME_MAX)}|$time"
            if (out.containsKey(key)) continue
            val id = m.id.trim().ifEmpty { "med:$key:${out.size}" }
            out[key] = ElderMed(
                id = id,
                name = name.take(NAME_MAX),
                time = time,
                note = m.note.trim().take(NOTE_MAX),
                photoFile = m.photoFile.trim(),
            )
            if (out.size >= MAX_MEDS) break
        }
        return out.values.toList()
    }

    /**
     * 某个 HH:mm 在 [nowMillis] 之后的下一次触发时刻（纯函数，[zone] 可注入便于单测）。
     * 今天的时刻已过则顺延到明天。
     */
    fun nextFireAt(time: String, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val t = normalizeTime(time) ?: return null
        val lt = LocalTime.parse(t)
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        var date: LocalDate = now.toLocalDate()
        var zdt = ZonedDateTime.of(date, lt, zone)
        if (zdt.toInstant().toEpochMilli() <= nowMillis) {
            date = date.plusDays(1)
            zdt = ZonedDateTime.of(date, lt, zone)
        }
        return zdt.toInstant().toEpochMilli()
    }

    /** 所有服药时间里最近的一次触发时刻（纯函数）；列表里没有合法时间返回 null */
    fun soonestFireAt(times: List<String>, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long? =
        times.mapNotNull { nextFireAt(it, nowMillis, zone) }.minOrNull()

    /**
     * 勾掉一次「已服用」（纯函数）：dateKey 形如 yyyy-MM-dd；返回新记录表。
     */
    fun markTaken(current: Map<String, Set<String>>, dateKey: String, medId: String): Map<String, Set<String>> {
        val d = dateKey.trim()
        val id = medId.trim()
        if (d.isEmpty() || id.isEmpty()) return current
        val next = current.toMutableMap()
        next[d] = (next[d] ?: emptySet()) + id
        return next
    }

    /** 某药今天是否已服用（纯函数） */
    fun isTaken(log: Map<String, Set<String>>, dateKey: String, medId: String): Boolean =
        log[dateKey]?.contains(medId) == true

    /** 只保留最近 [keepDays] 天的记录（纯函数） */
    fun pruneTaken(current: Map<String, Set<String>>, oldestKeptDateKey: String): Map<String, Set<String>> =
        current.filterKeys { it >= oldestKeptDateKey }

    fun toJson(list: List<ElderMed>): String {
        val arr = JSONArray()
        for (m in sanitize(list)) {
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("name", m.name)
                    .put("time", m.time)
                    .put("note", m.note)
                    .put("photoFile", m.photoFile),
            )
        }
        return arr.toString()
    }

    fun fromJson(text: String): List<ElderMed> {
        if (text.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(text)
            val list = ArrayList<ElderMed>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    ElderMed(
                        id = o.optString("id", ""),
                        name = o.optString("name", ""),
                        time = o.optString("time", ""),
                        note = o.optString("note", ""),
                        photoFile = o.optString("photoFile", ""),
                    ),
                )
            }
            sanitize(list)
        } catch (_: Exception) { emptyList() }
    }
}

/** 吃药提醒本地存储：药品清单与「已服用」日志分开存，互不影响 */
class ElderMedsStore(context: android.content.Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("elder_meds", android.content.Context.MODE_PRIVATE)

    fun load(): List<ElderMed> = ElderMeds.fromJson(sp.getString("meds", "").orEmpty())

    /** 保存并返回清洗后的列表，调用方保存后应调用 ElderMedAlarm.scheduleNext 重排闹钟 */
    fun save(list: List<ElderMed>): List<ElderMed> {
        val clean = ElderMeds.sanitize(list)
        sp.edit { putString("meds", ElderMeds.toJson(clean)) }
        return clean
    }

    fun loadTaken(): Map<String, Set<String>> = try {
        val o = JSONObject(sp.getString("taken", "{}").orEmpty().ifBlank { "{}" })
        val out = LinkedHashMap<String, Set<String>>()
        o.keys().forEach { d ->
            val arr = o.optJSONArray(d) ?: return@forEach
            out[d] = (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        }
        out
    } catch (_: Exception) { emptyMap() }

    fun saveTaken(log: Map<String, Set<String>>) {
        val o = JSONObject()
        log.forEach { (d, ids) -> o.put(d, JSONArray(ids.toList())) }
        sp.edit { putString("taken", o.toString()) }
    }

    /** 记录一次已服用（含裁剪），返回当天已服集合 */
    fun markTaken(medId: String, dateKey: String): Set<String> {
        val next = ElderMeds.pruneTaken(
            ElderMeds.markTaken(loadTaken(), dateKey, medId),
            oldestKeptDateKey(),
        )
        saveTaken(next)
        return next[dateKey] ?: emptySet()
    }

    fun takenToday(dateKey: String): Set<String> = loadTaken()[dateKey] ?: emptySet()

    private fun oldestKeptDateKey(): String {
        val d = java.time.LocalDate.now().minusDays(29)
        return d.toString()
    }
}
