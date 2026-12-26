package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import java.util.Locale

/**
 * v0.15.0：免 Key 天气（Open-Meteo）纯逻辑层——解析、缓存 TTL、失败退避与展示文本。
 *
 * 原则（参考同类桌面调研后按安心桌面边界收敛）：
 * - 数据源只用免 Key 的 Open-Meteo（非商业免费），按固定经纬度查；不申请定位权限、不用 IP 定位；
 * - 30 分钟缓存有效期；连续失败按 1 → 5 → 15 分钟退避；断网/失败优先展示上次成功的缓存，不弹窗；
 * - 首页天气块纯展示：不可点、不语音播报。
 */
object ElderWeatherLogic {
    /** 缓存有效期：30 分钟 */
    const val CACHE_TTL_MS = 30 * 60_000L
    const val BACKOFF_FIRST_MS = 60_000L
    const val BACKOFF_SECOND_MS = 5 * 60_000L
    const val BACKOFF_MAX_MS = 15 * 60_000L

    data class WeatherReading(
        val cityKey: String,
        val cityName: String,
        val lat: Double,
        val lon: Double,
        val tempC: Int,
        val code: Int,
        val text: String,
        val highC: Int,
        val lowC: Int,
        val fetchedAtMs: Long,
        /** true = 当前展示的来自缓存（未重新联网或刚联网失败沿用旧数据） */
        val fromCache: Boolean = false,
    )

    fun weatherText(code: Int): String = when (code) {
        0 -> "晴"
        1 -> "少云"
        2 -> "多云"
        3 -> "阴"
        45, 48 -> "雾"
        51, 53, 55 -> "毛毛雨"
        56, 57 -> "冻雨"
        61 -> "小雨"
        63 -> "中雨"
        65 -> "大雨"
        66, 67 -> "冻雨"
        71 -> "小雪"
        73 -> "中雪"
        75, 77 -> "大雪"
        80 -> "阵雨"
        81 -> "阵雨"
        82 -> "暴雨"
        85, 86 -> "阵雪"
        95 -> "雷阵雨"
        96, 99 -> "雷雨冰雹"
        else -> "—"
    }

    /** 是否需要发起网络刷新（纯函数） */
    fun shouldRefresh(nowMs: Long, lastFetchMs: Long, retryAfterMs: Long, force: Boolean): Boolean {
        if (force) return true
        if (retryAfterMs > nowMs) return false
        if (lastFetchMs <= 0L) return true
        return nowMs - lastFetchMs >= CACHE_TTL_MS
    }

    /** 失败退避：第 1 次 1 分钟、第 2 次 5 分钟、第 3 次起封顶 15 分钟 */
    fun backoffDelayMs(failCount: Int): Long = when {
        failCount <= 1 -> BACKOFF_FIRST_MS
        failCount == 2 -> BACKOFF_SECOND_MS
        else -> BACKOFF_MAX_MS
    }

    /** 解析 Open-Meteo `/v1/forecast` 返回；缺关键字段返回 null */
    fun parseOpenMeteo(
        body: String,
        cityKey: String,
        cityName: String,
        lat: Double,
        lon: Double,
        nowMs: Long,
    ): WeatherReading? {
        return try {
            val root = JSONObject(body)
            val cur = root.optJSONObject("current") ?: return null
            if (!cur.has("temperature_2m")) return null
            val temp = cur.optDouble("temperature_2m", Double.NaN)
            if (temp.isNaN()) return null
            val code = cur.optInt("weather_code", -1)
            val daily = root.optJSONObject("daily")
            val highs = daily?.optJSONArray("temperature_2m_max")
            val lows = daily?.optJSONArray("temperature_2m_min")
            val high = if (highs != null && highs.length() > 0) highs.optDouble(0, temp) else temp
            val low = if (lows != null && lows.length() > 0) lows.optDouble(0, temp) else temp
            if (high.isNaN() || low.isNaN()) return null
            WeatherReading(
                cityKey = cityKey,
                cityName = cityName,
                lat = lat,
                lon = lon,
                tempC = kotlin.math.round(temp).toInt(),
                code = code,
                text = weatherText(code),
                highC = kotlin.math.round(high).toInt(),
                lowC = kotlin.math.round(low).toInt(),
                fetchedAtMs = nowMs,
                fromCache = false,
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun buildUrl(lat: Double, lon: Double): String = String.format(
        Locale.US,
        "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
            "&current=temperature_2m,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min&timezone=Asia%%2FShanghai&forecast_days=1",
        lat, lon,
    )

    /** 缓存序列化（只存客观天气字段，不存任何位置轨迹） */
    fun toCacheJson(r: WeatherReading): String = JSONObject()
        .put("cityKey", r.cityKey)
        .put("cityName", r.cityName)
        .put("lat", r.lat)
        .put("lon", r.lon)
        .put("tempC", r.tempC)
        .put("code", r.code)
        .put("highC", r.highC)
        .put("lowC", r.lowC)
        .put("fetchedAtMs", r.fetchedAtMs)
        .toString()

    fun fromCacheJson(text: String): WeatherReading? = try {
        if (text.isBlank()) return null
        val o = JSONObject(text)
        val code = o.optInt("code", -1)
        WeatherReading(
            cityKey = o.optString("cityKey", ""),
            cityName = o.optString("cityName", ""),
            lat = o.optDouble("lat", 0.0),
            lon = o.optDouble("lon", 0.0),
            tempC = o.optInt("tempC", 0),
            code = code,
            text = weatherText(code),
            highC = o.optInt("highC", 0),
            lowC = o.optInt("lowC", 0),
            fetchedAtMs = o.optLong("fetchedAtMs", 0L),
            fromCache = true,
        )
    } catch (_: Throwable) {
        null
    }

    /** 首页主行文案：如「2° 晴」 */
    fun primaryLine(r: WeatherReading): String = "${r.tempC}° ${r.text}"

    /** v0.15.1：紧凑主行（无空格，窄屏/特大字体防挤压）：如「2°晴」 */
    fun compactPrimaryLine(r: WeatherReading): String = "${r.tempC}°${r.text}"

    /** 首页副行文案（最低 ~ 最高温）：如「-7° ~ 0°」 */
    fun rangeLine(r: WeatherReading): String = "${r.lowC}° ~ ${r.highC}°"

    /** v0.15.1：首页温度醒目色分类（不可点、不播报前提下的视觉提示） */
    enum class TempEmphasis { NONE, HOT, COLD, PRECIP }

    const val HOT_THRESHOLD_C = 35
    const val COLD_THRESHOLD_C = 0

    fun isPrecipCode(code: Int): Boolean = code in 51..99

    /** 高温优先，其次低温，再其次雨雪天气；普通晴/多云/阴不变色 */
    fun tempEmphasis(r: WeatherReading): TempEmphasis = when {
        r.tempC >= HOT_THRESHOLD_C -> TempEmphasis.HOT
        r.tempC <= COLD_THRESHOLD_C -> TempEmphasis.COLD
        isPrecipCode(r.code) -> TempEmphasis.PRECIP
        else -> TempEmphasis.NONE
    }

    /** v0.15.1：天气设置弹窗「上次更新」状态行文案（纯函数便于单测） */
    fun updateStatusLine(fetchedAtMs: Long, lastAttemptFailed: Boolean, nowMs: Long): String {
        if (fetchedAtMs <= 0L) return "还没有成功更新过天气 · 来源 Open-Meteo（需联网）"
        val fmt = java.text.SimpleDateFormat(
            if (isSameDay(fetchedAtMs, nowMs)) "'今天' HH:mm" else "M月d日 HH:mm",
            Locale.getDefault(),
        )
        val timePart = fmt.format(java.util.Date(fetchedAtMs))
        return if (lastAttemptFailed) {
            "上次更新：$timePart · 最近刷新失败，显示缓存"
        } else {
            "上次更新：$timePart · 来源 Open-Meteo"
        }
    }

    private fun isSameDay(a: Long, b: Long): Boolean {
        val ca = java.util.Calendar.getInstance().apply { timeInMillis = a }
        val cb = java.util.Calendar.getInstance().apply { timeInMillis = b }
        return ca.get(java.util.Calendar.YEAR) == cb.get(java.util.Calendar.YEAR) &&
            ca.get(java.util.Calendar.DAY_OF_YEAR) == cb.get(java.util.Calendar.DAY_OF_YEAR)
    }
}
