package io.github.yaoiwi.anxinlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.mutableStateOf
import io.github.yaoiwi.anxinlauncher.ui.ElderHomeScreen
import io.github.yaoiwi.anxinlauncher.ui.enableElderEdgeToEdge
import io.github.yaoiwi.anxinlauncher.ui.resolveElderDark

/**
 * 长辈桌面入口（Launcher）：与 ElderSettingsActivity（子女设置）分开的两个 Activity。
 * - 声明 HOME + DEFAULT intent-filter 后可被设为系统默认桌面，按 Home 键进入；
 * - 子女点应用图标进 ElderSettingsActivity（子女设置，受 PIN 保护）；
 * - 只读本地磁贴配置（顺序 + 自定义名称），不跑 shell、不等 root、秒开。
 */
class ElderHomeActivity : ComponentActivity() {
    private val tiles = mutableStateOf<List<String>>(ElderGuard.DEFAULT_TILES)
    private val tileLabels = mutableStateOf<Map<String, String>>(emptyMap())
    private val tileColors = mutableStateOf<Map<String, Int>>(emptyMap())
    private val fontTier = mutableStateOf(0)
    /** v0.11.0：深色模式设置（system 跟随系统 / light 浅色 / dark 深色） */
    private val darkThemeMode = mutableStateOf(ElderGuard.DARK_MODE_SYSTEM)
    /** v0.4.3：磁贴主题（0 简约卡片 / 1 Windows 磁贴），子女设置切换后回到桌面即生效 */
    private val homeStyle = mutableStateOf(1)

    /** 每次回到桌面或编辑卡片后自增，让界面重新查询可启动应用 */
    private val refreshTick = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ElderLog.init(applicationContext)
        enableElderEdgeToEdge(resolveElderDark(ElderPrefs(this).darkThemeMode))
        reload()
        setContent {
            val systemDark = isSystemInDarkTheme()
            ElderHomeScreen(
                configuredTiles = tiles.value,
                tileLabels = tileLabels.value,
                tileColors = tileColors.value,
                fontTier = fontTier.value,
                darkMode = ElderGuard.isDarkTheme(darkThemeMode.value, systemDark),
                homeStyle = homeStyle.value,
                refreshTick = refreshTick.value,
                onRefreshTiles = { reload() },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    /** 从子女设置返回或编辑卡片后重读：磁贴顺序、自定义名称、字号、主题与深色模式立即生效 */
    private fun reload() {
        val snapshot = try {
            ElderTileStore(this).load()
        } catch (_: Throwable) {
            ElderTileStore.Snapshot(ElderGuard.DEFAULT_TILES, emptyMap())
        }
        tiles.value = snapshot.tiles
        tileLabels.value = snapshot.labels
        tileColors.value = snapshot.colors
        val prefs = ElderPrefs(this)
        fontTier.value = prefs.fontTier
        darkThemeMode.value = prefs.darkThemeMode
        homeStyle.value = prefs.homeStyle
        refreshTick.value += 1
    }
}
