package io.github.yaoiwi.anxinlauncher

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v0.15.0：天气 Android 薄封装——负责读内置城市字典、联网请求 Open-Meteo、写 SharedPreferences 缓存。
 *
 * 不申请定位权限、不读 IP 定位；只有子女在设置里选定城市并开启天气后才会请求网络。
 * 首页只调用 [refresh]（非强制）或读 [cachedReading]：后台协程执行，UI 组合从不阻塞网络。
 */
object ElderWeather {
    private val indexLock = Any()
    @Volatile private var cachedIndex: ElderCityIndex? = null

    private val refreshMutex = Mutex()
    private val backoffLock = Any()
    private var failCount: Int = 0
    private var retryAfterMs: Long = 0L
    private var lastSuccessMs: Long = 0L

    data class RefreshResult(
        val reading: ElderWeatherLogic.WeatherReading?,
        /** true = 本次真正联网拿到了新数据 */
        val updatedFromNetwork: Boolean,
        /** 给子女看的结果说明（设置页「立即刷新测试」展示用） */
        val message: String,
        /** v0.15.1：本次尝试联网是否失败（区别于「30 分钟缓存内未重复联网」） */
        val failed: Boolean = false,
    )

    suspend fun cityIndex(context: Context): ElderCityIndex = withContext(Dispatchers.IO) {
        cachedIndex ?: synchronized(indexLock) {
            cachedIndex ?: run {
                val text = context.applicationContext.assets.open("elder_cities.json")
                    .use { it.readBytes().toString(Charsets.UTF_8) }
                ElderCityIndex.parse(text).also { cachedIndex = it }
            }
        }
    }

    /** 只读本地已存缓存；仅当缓存属于当前选定城市时返回 */
    fun cachedReading(context: Context): ElderWeatherLogic.WeatherReading? {
        val prefs = ElderPrefs(context.applicationContext)
        if (!prefs.weatherEnabled || prefs.weatherCityCode == 0) return null
        val cityKey = prefs.weatherCityCode.toString()
        val r = ElderWeatherLogic.fromCacheJson(prefs.weatherCacheJson) ?: return null
        return if (r.cityKey == cityKey) r else null
    }

    suspend fun refresh(context: Context, force: Boolean): RefreshResult = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val prefs = ElderPrefs(app)
        if (!prefs.weatherEnabled || prefs.weatherCityCode == 0) {
            return@withContext RefreshResult(null, false, "天气未开启或还没选择城市")
        }
        val cityCode = prefs.weatherCityCode
        val cityKey = cityCode.toString()
        val cityName = prefs.weatherCityName.ifBlank { "当前城市" }
        val lat = prefs.weatherCityLat
        val lon = prefs.weatherCityLon
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0 || (lat == 0.0 && lon == 0.0)) {
            return@withContext RefreshResult(null, false, "城市坐标无效，请重新选择城市")
        }

        refreshMutex.withLock {
            val now = System.currentTimeMillis()
            val cached = cachedReading(app)

            // 非强制刷新：先看是否需要联网（TTL 30 分钟 + 失败退避）
            val lastFreshMs = maxOf(lastSuccessMs, cached?.fetchedAtMs ?: 0L)
            if (!ElderWeatherLogic.shouldRefresh(now, lastFreshMs, currentRetryAfter(), force)) {
                if (cached != null) {
                    val msg = if (now < currentRetryAfter()) {
                        "刚刷新过但未成功，等待自动重试（显示上次缓存）"
                    } else {
                        "30 分钟缓存内，未重复联网（显示 ${timeText(cached.fetchedAtMs)} 数据）"
                    }
                    return@withContext RefreshResult(cached, false, msg)
                }
            }

            val entry = loadEntryByAdcode(app, cityCode)
            val reqLat = entry?.lat ?: lat
            val reqLon = entry?.lon ?: lon
            val url = ElderWeatherLogic.buildUrl(reqLat, reqLon)

            val network = try {
                val body = httpGet(url)
                val parsed = ElderWeatherLogic.parseOpenMeteo(
                    body = body,
                    cityKey = cityKey,
                    cityName = cityName,
                    lat = reqLat,
                    lon = reqLon,
                    nowMs = now,
                )
                if (parsed == null) {
                    Result.failure(IllegalStateException("天气服务器返回格式不完整"))
                } else {
                    Result.success(parsed)
                }
            } catch (t: Throwable) {
                Result.failure(t)
            }

            network.fold(
                onSuccess = { fresh ->
                    synchronized(backoffLock) {
                        failCount = 0
                        retryAfterMs = 0L
                        lastSuccessMs = fresh.fetchedAtMs
                    }
                    prefs.weatherCacheJson = ElderWeatherLogic.toCacheJson(fresh)
                    prefs.weatherLastStatus = "成功（${timeText(fresh.fetchedAtMs)}）：${fresh.cityName} ${ElderWeatherLogic.primaryLine(fresh)}"
                    RefreshResult(
                        reading = fresh,
                        updatedFromNetwork = true,
                        message = "刷新成功：${fresh.cityName} ${ElderWeatherLogic.primaryLine(fresh)}（最低 ${fresh.lowC}° 最高 ${fresh.highC}°，Open-Meteo）",
                    )
                },
                onFailure = { err ->
                    val failMsg = friendlyError(err)
                    val delay = synchronized(backoffLock) {
                        failCount += 1
                        retryAfterMs = System.currentTimeMillis() + ElderWeatherLogic.backoffDelayMs(failCount)
                        ElderWeatherLogic.backoffDelayMs(failCount)
                    }
                    prefs.weatherLastStatus = "失败：$failMsg"
                    if (cached != null) {
                        RefreshResult(
                            reading = cached.copy(fromCache = true),
                            updatedFromNetwork = false,
                            message = "刷新失败：$failMsg；已沿用 ${timeText(cached.fetchedAtMs)} 的缓存天气，${delay / 60_000} 分钟后可自动重试",
                            failed = true,
                        )
                    } else {
                        RefreshResult(
                            reading = null,
                            updatedFromNetwork = false,
                            message = "刷新失败：$failMsg（请确认本机 WiFi/流量能访问国外公共接口 api.open-meteo.com）",
                            failed = true,
                        )
                    }
                },
            )
        }
    }

    private fun currentRetryAfter(): Long = synchronized(backoffLock) { retryAfterMs }

    private suspend fun loadEntryByAdcode(context: Context, adcode: Int): ElderCityIndex.Entry? = try {
        cityIndex(context).byAdcode(adcode)
    } catch (_: Throwable) {
        null
    }

    private fun httpGet(urlStr: String): String {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.connectTimeout = 5_000
        conn.readTimeout = 7_000
        conn.requestMethod = "GET"
        conn.setRequestProperty("Accept", "application/json")
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            text
        } finally {
            try { conn.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun friendlyError(t: Throwable): String = when (t) {
        is SocketTimeoutException -> "连接天气服务器超时（5~7 秒未响应）"
        is UnknownHostException -> "域名解析失败（当前网络可能无法解析 api.open-meteo.com）"
        is ConnectException -> "连接被拒绝（当前网络到 Open-Meteo 不通）"
        is IOException -> "网络连接中断（${t.javaClass.simpleName}）"
        else -> t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
    }

    private fun timeText(ms: Long): String =
        if (ms <= 0L) "未知时间" else SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
}
