package io.github.appgate.appgate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import io.github.appgate.appgate.ui.ElderHomeScreen
import java.io.File

/**
 * 长辈桌面入口（Launcher）：与 ElderSettingsActivity（子女设置）分开的两个 Activity。
 * - 声明 HOME + DEFAULT intent-filter 后可被设为系统默认桌面，按 Home 键进入；
 * - 子女点应用图标进 ElderSettingsActivity（子女设置，受 PIN 保护）；
 * - 只读 config.json 拿磁贴列表，不跑 shell、不等 root、不联网，秒开不卡。
 */
class ElderHomeActivity : ComponentActivity() {
    private val tiles = mutableStateOf<List<String>>(ElderGuard.DEFAULT_TILES)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        reloadTiles()
        setContent {
            ElderHomeScreen(configuredTiles = tiles.value, onRefreshTiles = { reloadTiles() })
        }
    }

    override fun onResume() {
        super.onResume()
        reloadTiles()
    }

    private fun reloadTiles() {
        tiles.value = try {
            val f = File(filesDir, "config.json")
            if (f.exists()) Config.fromJson(f.readText()).elderTiles else ElderGuard.DEFAULT_TILES
        } catch (_: Exception) { ElderGuard.DEFAULT_TILES }
    }
}
