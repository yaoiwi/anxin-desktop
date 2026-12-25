package io.github.appgate.appgate.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.appgate.appgate.ElderGuard
import io.github.appgate.appgate.ElderPrefs
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * 子女设置 PIN 门：包在 ElderSettingsActivity 内容外层。
 * 未开启 PIN / 未设 PIN / 5 分钟免密期内 → 直接放行；
 * 否则显示全屏 PIN 键盘，验证通过才渲染安心桌面子女设置界面。
 * 注意：这里只保护 ElderSettingsActivity，ElderHomeActivity（长辈桌面）不进 PIN 门，老人桌面永不锁。
 */
@Composable
fun PinGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { ElderPrefs(context) }
    var unlocked by remember { mutableStateOf(!prefs.needsGate()) }
    if (unlocked) {
        content()
        return
    }

    MiuixTheme(controller = remember { ThemeController(colorSchemeMode = ColorSchemeMode.Light) }) {
        var input by remember { mutableStateOf("") }
        var hint by remember { mutableStateOf("输入密码进入子女设置") }
        var failState by remember {
            mutableStateOf(ElderGuard.PinFailState(0, 0L))
        }
        // 初始读一次锁定期（上次输错退出后重进）
        LaunchedEffect(Unit) {
            val remain = prefs.lockoutRemainingMs()
            if (remain > 0L) {
                failState = ElderGuard.PinFailState(0, System.currentTimeMillis() + remain)
                hint = "密码错误次数过多，请稍后再试"
            }
        }
        var nowTick by remember { mutableStateOf(System.currentTimeMillis()) }
        LaunchedEffect(failState.lockUntilMs) {
            if (failState.lockUntilMs > 0L) {
                while (System.currentTimeMillis() < failState.lockUntilMs) {
                    nowTick = System.currentTimeMillis()
                    delay(500L)
                }
                nowTick = System.currentTimeMillis()
                if (ElderGuard.lockoutRemainingMs(failState, nowTick) == 0L) {
                    failState = ElderGuard.PinFailState(0, 0L)
                    hint = "请重新输入密码"
                }
            }
        }
        val lockedMs = ElderGuard.lockoutRemainingMs(failState, nowTick)
        val isLocked = lockedMs > 0L

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF4F5F7))
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("子女设置验证", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111111))
            Spacer(Modifier.height(12.dp))
            Text(
                if (isLocked) "已临时锁定 ${(lockedMs + 999) / 1000} 秒，请稍候" else hint,
                fontSize = 18.sp,
                color = if (isLocked || hint.startsWith("密码不对")) Color(0xFFB3261E) else Color(0xFF2B2F36),
            )
            Spacer(Modifier.height(24.dp))

            // PIN 圆点回显 + 字数提示（颜色只作辅助，错误另有明确文字提示）
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(ElderGuard.PIN_MAX_LEN) { i ->
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (i < input.length) Color(0xFF1565C0) else Color(0xFFCFD4DC)),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "已输入 ${input.length} 位（${ElderGuard.PIN_MIN_LEN}~${ElderGuard.PIN_MAX_LEN} 位数字）",
                fontSize = 16.sp, color = Color(0xFF2B2F36),
            )
            Spacer(Modifier.height(20.dp))

            // 数字键盘：3 列，按钮高 68dp
            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "清空", "0", "删除")
            keys.chunked(3).forEach { rowKeys ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowKeys.forEach { k ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFFFFFFF))
                                .clickable(enabled = !isLocked) {
                                    when (k) {
                                        "清空" -> input = ""
                                        "删除" -> if (input.isNotEmpty()) input = input.dropLast(1)
                                        else -> if (input.length < ElderGuard.PIN_MAX_LEN) input += k
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(k, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111111))
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            // 确认按钮
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isLocked) Color(0xFF9AA0A6) else Color(0xFF1565C0))
                    .clickable(enabled = !isLocked) {
                        when (val r = prefs.verify(input)) {
                            is ElderPrefs.VerifyResult.Unlocked -> unlocked = true
                            is ElderPrefs.VerifyResult.LockedOut -> {
                                failState = ElderGuard.PinFailState(0, System.currentTimeMillis() + r.remainingMs)
                                nowTick = System.currentTimeMillis()
                                input = ""
                            }
                            is ElderPrefs.VerifyResult.Wrong -> {
                                hint = "密码不对，还可尝试 ${r.attemptsLeft} 次"
                                input = ""
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("确认", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFFFFF))
            }

            Spacer(Modifier.height(14.dp))
            // 永不锁死：随时退出回桌面
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable { (context as? Activity)?.finish() },
                contentAlignment = Alignment.Center,
            ) {
                Text("返回", fontSize = 20.sp, color = Color(0xFF2B2F36))
            }
        }
    }
}
