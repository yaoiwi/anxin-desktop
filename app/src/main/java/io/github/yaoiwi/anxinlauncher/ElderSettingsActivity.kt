package io.github.yaoiwi.anxinlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.yaoiwi.anxinlauncher.ui.ElderSettingsScreen
import io.github.yaoiwi.anxinlauncher.ui.ElderTheme
import io.github.yaoiwi.anxinlauncher.ui.PinGate
import io.github.yaoiwi.anxinlauncher.ui.enableElderEdgeToEdge

/**
 * 「安心桌面」子女设置入口：应用图标、桌面右上角「子女设置」都进这里。
 * 外层统一过 PIN 门（PinGate）；未设 PIN 或已关闭保护时直接进入。
 * 只做桌面相关设置（默认桌面 / 磁贴 / PIN），不含防护功能的 root/LSPosed 配置。
 */
class ElderSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ElderLog.init(applicationContext)
        enableElderEdgeToEdge(ElderPrefs(this).darkMode)
        setContent {
            val prefs = remember { ElderPrefs(this) }
            var darkMode by remember { mutableStateOf(prefs.darkMode) }
            ElderTheme(dark = darkMode) {
                PinGate {
                    Box(Modifier.fillMaxSize()) {
                        ElderSettingsScreen(
                            darkMode = darkMode,
                            onDarkModeChange = {
                                prefs.darkMode = it
                                darkMode = it
                            },
                            // v0.10.0：从桌面首次提醒可直达「给权限」或「保活」面板
                            initialPanel = intent.getStringExtra(ElderGuard.EXTRA_SETTINGS_PANEL),
                        )
                    }
                }
            }
        }
    }
}
