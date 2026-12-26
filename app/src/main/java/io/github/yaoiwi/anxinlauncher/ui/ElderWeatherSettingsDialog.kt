package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yaoiwi.anxinlauncher.ElderCityIndex
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import io.github.yaoiwi.anxinlauncher.ElderWeather
import io.github.yaoiwi.anxinlauncher.ElderWeatherLogic
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * v0.15.0：天气设置与城市选择弹窗（仅子女在 PIN 验证后的设置页进入）。
 * - 城市离线索引搜索（内置字典），也可以直接点常用城市快捷项，无需打字；
 * - 选定城市即保存固定经纬度并开启天气，同时自动做一次「立即刷新测试」，当场验证网络能否连通 Open-Meteo；
 * - 全程不需要、也不申请手机定位权限。
 */
@Composable
internal fun ElderWeatherSettingsDialog(
    onChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { ElderPrefs(context) }
    val scope = rememberCoroutineScope()

    var enabled by remember { mutableStateOf(prefs.weatherEnabled) }
    var cityCode by remember { mutableIntStateOf(prefs.weatherCityCode) }
    var cityLabel by remember { mutableStateOf(prefs.weatherCityName) }
    var query by remember { mutableStateOf("") }
    var index by remember { mutableStateOf<ElderCityIndex?>(null) }
    var results by remember { mutableStateOf<List<ElderCityIndex.Entry>>(emptyList()) }
    var testing by remember { mutableStateOf(false) }
    var lastAttemptFailed by remember { mutableStateOf(prefs.weatherLastStatus.startsWith("失败")) }
    var cachedSnapshot by remember { mutableStateOf(ElderWeather.cachedReading(context)) }
    var statusMsg by remember {
        mutableStateOf(
            prefs.weatherLastStatus.ifBlank { "尚未刷新过天气。选择城市后会自动测试一次联网刷新。" }
        )
    }

    LaunchedEffect(Unit) {
        index = try { ElderWeather.cityIndex(context) } catch (_: Throwable) { null }
    }
    LaunchedEffect(query, index) {
        val idx = index ?: return@LaunchedEffect
        results = idx.search(query, limit = 30)
    }

    fun selectCity(entry: ElderCityIndex.Entry) {
        prefs.weatherCityCode = entry.adcode
        prefs.weatherCityName = entry.name
        prefs.weatherCityLat = entry.lat
        prefs.weatherCityLon = entry.lon
        prefs.weatherEnabled = true
        enabled = true
        cityCode = entry.adcode
        cityLabel = entry.name
        query = ""
        onChanged()
        testing = true
        statusMsg = "已选择「${entry.name}」，正在测试联网刷新…"
        scope.launch {
            val r = ElderWeather.refresh(context, force = true)
            statusMsg = r.message
            lastAttemptFailed = r.failed
            cachedSnapshot = ElderWeather.cachedReading(context) ?: r.reading
            testing = false
            onChanged()
        }
    }

    val hotCities = remember(index) {
        val codes = listOf(110000, 310000, 120000, 500000, 440100, 440300, 330100, 320100, 510100, 420100, 610100, 230100)
        val idx = index
        if (idx == null) emptyList() else codes.mapNotNull { idx.byAdcode(it) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(20.dp),
        ) {
            Text("桌面天气设置", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "显示在开始屏幕「大时间」右侧：大号温度与天气 + 最低~最高温。纯展示不可点、不语音播报；不获取手机定位。",
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (cityCode != 0) "当前城市：$cityLabel" else "当前城市：未选择",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        if (enabled) "状态：已在桌面显示" else "状态：未在桌面显示",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                AppButton(
                    text = if (enabled) "关闭天气" else if (cityCode != 0) "开启天气" else "选城市后开启",
                    onClick = {
                        if (!enabled && cityCode == 0) {
                            statusMsg = "请先在下方搜索或点击一个常用城市，选定后会自动开启并测试刷新。"
                        } else {
                            enabled = !enabled
                            prefs.weatherEnabled = enabled
                            onChanged()
                        }
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            // v0.15.1：固定「上次成功更新时间」行，便于区分新数据与旧缓存（不受上方本次测试结果文案影响）
            Text(
                text = ElderWeatherLogic.updateStatusLine(
                    fetchedAtMs = cachedSnapshot?.fetchedAtMs ?: 0L,
                    lastAttemptFailed = lastAttemptFailed,
                    nowMs = System.currentTimeMillis(),
                ),
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = if (lastAttemptFailed) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (testing) "正在联网刷新…" else statusMsg,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = if (statusMsg.startsWith("刷新失败")) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            AppButton(
                text = if (testing) "刷新中…" else "立即刷新测试（检查当前城市联网）",
                modifier = Modifier.fillMaxWidth(),
                enabled = !testing && cityCode != 0,
                onClick = {
                    testing = true
                    statusMsg = "正在连接 Open-Meteo 天气服务器…"
                    scope.launch {
                        val r = ElderWeather.refresh(context, force = true)
                        statusMsg = r.message
                        lastAttemptFailed = r.failed
                        cachedSnapshot = ElderWeather.cachedReading(context) ?: r.reading
                        testing = false
                        onChanged()
                    }
                },
            )

            Spacer(Modifier.height(12.dp))
            Text("选择城市（输入城市/区县名，或点下方常用城市）", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SettingsSubInk)
            Spacer(Modifier.height(6.dp))
            TextField(
                value = query,
                onValueChange = { query = it },
                label = if (index == null) "正在加载城市字典…" else "如：北京、朝阳、杭州西湖、哈市",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.heightIn(max = 192.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (query.isBlank()) {
                    item(key = "hot_label") {
                        Text("常用城市（一键选定）", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    // 两列排布常用城市按钮
                    hotCities.chunked(2).forEachIndexed { idx, pair ->
                        item(key = "hot_$idx") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { c ->
                                    AppButton(
                                        text = c.name,
                                        modifier = Modifier.weight(1f),
                                        onClick = { selectCity(c) },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (results.isEmpty()) {
                        item(key = "no_result") {
                            Text("没找到「$query」，试试去掉「区/县/市」后缀再搜。", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                    items(results, key = { it.adcode }) { e ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MiuixTheme.colorScheme.surfaceVariant)
                                .clickable { selectCity(e) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(e.name, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.onSurface)
                                Text(
                                    "${e.subtitle} · 固定坐标查询",
                                    fontSize = 12.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Text("选定 ›", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "天气数据：Open-Meteo（CC BY 4.0，非商业免费接口，免注册免 Key）。桌面可见时约每 30 分钟检查一次更新，断网或失败沿用上次缓存、不弹窗。本接口服务器在国外，若当前网络无法连通，可在上方「关闭天气」隐藏。",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(10.dp))
            AppButton(text = "返回设置", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
        }
    }
}
