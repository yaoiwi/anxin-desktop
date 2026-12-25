package io.github.appgate.appgate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import io.github.appgate.appgate.ui.ElderHomeScreen
import io.github.appgate.appgate.ui.enableElderEdgeToEdge
import java.io.File

/**
 * 长辈桌面入口（Launcher）：与 ElderSettingsActivity（子女设置）分开的两个 Activity。
 * - 声明 HOME + DEFAULT intent-filter 后可被设为系统默认桌面，按 Home 键进入；
 * - 子女点应用图标进 ElderSettingsActivity（子女设置，受 PIN 保护）；
 * - 只读 config.json 拿磁贴列表，不跑 shell、不等 root、不联网，秒开不卡。
 */
class ElderHomeActivity : ComponentActivity() {
    private val tiles = mutableStateOf<List<String>>(ElderGuard.DEFAULT_TILES)
    private val fontTier = mutableStateOf(0)
    private val darkMode = mutableStateOf(false)

    /** 每次回到桌面自增，让界面重新查询可启动应用（刚装的应用/刚改的磁贴无需重启桌面） */
    private val refreshTick = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableElderEdgeToEdge(ElderPrefs(this).darkMode)
        reload()
        setContent {
            ElderHomeScreen(
                configuredTiles = tiles.value,
                fontTier = fontTier.value,
                darkMode = darkMode.value,
                refreshTick = refreshTick.value,
                onRefreshTiles = { reload() },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    /** 从子女设置返回时重读：磁贴顺序 + 字号档位都即时生效，不需要重启桌面 */
    private fun reload() {
        tiles.value = try {
            val f = File(filesDir, "config.json")
            if (f.exists()) Config.fromJson(f.readText()).elderTiles else ElderGuard.DEFAULT_TILES
        } catch (_: Exception) { ElderGuard.DEFAULT_TILES }
        val prefs = ElderPrefs(this)
        fontTier.value = prefs.fontTier
        darkMode.value = prefs.darkMode
        refreshTick.value += 1
    }
}
