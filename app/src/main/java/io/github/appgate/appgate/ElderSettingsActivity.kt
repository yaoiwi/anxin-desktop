package io.github.appgate.appgate

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import io.github.appgate.appgate.ui.ElderSettingsScreen
import io.github.appgate.appgate.ui.PinGate
import io.github.appgate.appgate.ui.enableElderEdgeToEdge

/**
 * 「安心桌面」子女设置入口：应用图标、桌面右上角「子女设置」都进这里。
 * 外层统一过 PIN 门（PinGate）；未设 PIN 或已关闭保护时直接进入。
 * 只做桌面相关设置（默认桌面 / 磁贴 / PIN），不含防护功能的 root/LSPosed 配置。
 */
class ElderSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableElderEdgeToEdge()
        setContent {
            PinGate {
                Box(Modifier.fillMaxSize()) {
                    ElderSettingsScreen()
                }
            }
        }
    }
}
