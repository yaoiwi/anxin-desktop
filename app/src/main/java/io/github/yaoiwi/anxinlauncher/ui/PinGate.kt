package io.github.yaoiwi.anxinlauncher.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderPrefs
import kotlinx.coroutines.delay
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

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

    val p = elderColors
    var input by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("输入密码进入子女设置") }
    // v0.9.0：PIN 提示（可选），忘了密码时可点开回忆
    val savedHint = remember { prefs.pinHint }
    var showPinHint by remember { mutableStateOf(false) }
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
    var nowTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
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
            .background(p.bg)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("子女设置验证", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = p.ink)
        Spacer(Modifier.height(12.dp))
        Text(
            if (isLocked) "已临时锁定 ${(lockedMs + 999) / 1000} 秒，请稍候" else hint,
            fontSize = 18.sp,
            color = if (isLocked || hint.startsWith("密码不对")) p.danger else p.subInk,
        )
        Spacer(Modifier.height(24.dp))

        // v0.15.0：防旁人窥屏推算密码长度——不画固定数量空槽，也不显示「已输入 X 位 / 4~8 位」文字；
        // 未输入时只留一条固定宽度的短横线作输入区提示，输入时按实际按键逐个出现实心圆点。
        Box(
            modifier = Modifier.height(22.dp).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            if (input.isEmpty()) {
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(p.segmentOff),
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(input.length) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(p.accentFill),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))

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
                            .background(p.card)
                            .clickable(enabled = !isLocked) {
                                when (k) {
                                    "清空" -> input = ""
                                    "删除" -> if (input.isNotEmpty()) input = input.dropLast(1)
                                    else -> if (input.length < ElderGuard.PIN_MAX_LEN) input += k
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(k, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = p.ink)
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
                .background(if (isLocked) p.muted else p.accentFill)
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
            Text("确认", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = p.onAccent)
        }

        Spacer(Modifier.height(14.dp))
        if (savedHint.isNotBlank()) {
            if (showPinHint) {
                Text("提示：$savedHint", fontSize = 16.sp, color = p.accent)
                Spacer(Modifier.height(4.dp))
                Text(
                    "收起提示",
                    fontSize = 15.sp, color = p.subInk,
                    modifier = Modifier.clickable { showPinHint = false },
                )
            } else {
                Text(
                    "忘记密码？点这里查看提示",
                    fontSize = 15.sp, color = p.accent,
                    modifier = Modifier.clickable { showPinHint = true },
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        // 永不锁死：随时退出回桌面
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable { (context as? Activity)?.finish() },
            contentAlignment = Alignment.Center,
        ) {
            Text("返回", fontSize = 20.sp, color = p.subInk)
        }
    }
}


/**
 * v0.7.9：长辈桌面二级页里「添加联系人」前的 PIN 验证弹窗。
 * 只有子女设置已开启 PIN 保护时才出现；未设 PIN 直接放行到家人管理弹窗。
 * 键盘与锁定规则完全复用 ElderPrefs.verify / ElderGuard 的失败计数，输错会锁定，不会绕过。
 */
@Composable
internal fun ElderPinVerifyDialog(
    title: String = "添加联系人前验证子女密码",
    hintText: String = "输入 PIN 后点「确认」",
    onVerified: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { ElderPrefs(context) }
    val p = elderColors
    var input by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf(hintText) }
    var savedHint by remember { mutableStateOf(prefs.pinHint) }
    var showPinHint by remember { mutableStateOf(false) }
    var failState by remember { mutableStateOf(ElderGuard.PinFailState(0, 0L)) }
    var nowTick by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        val remain = prefs.lockoutRemainingMs()
        if (remain > 0L) {
            failState = ElderGuard.PinFailState(0, System.currentTimeMillis() + remain)
            hint = "密码错误次数过多，请稍后再试"
        }
    }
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.ink)
            Spacer(Modifier.height(6.dp))
            Text(
                if (isLocked) "已临时锁定 ${(lockedMs + 999) / 1000} 秒，请稍候" else hint,
                fontSize = 14.sp,
                color = if (isLocked || hint.startsWith("密码不对")) p.danger else p.subInk,
            )
            Spacer(Modifier.height(12.dp))
            Box(modifier = Modifier.height(18.dp), contentAlignment = Alignment.Center) {
                if (input.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(p.segmentOff),
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(input.length) {
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(p.accentFill),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "清空", "0", "删除")
            keys.chunked(3).forEach { rowKeys ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowKeys.forEach { k ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(p.card)
                                .clickable(enabled = !isLocked) {
                                    when (k) {
                                        "清空" -> input = ""
                                        "删除" -> if (input.isNotEmpty()) input = input.dropLast(1)
                                        else -> if (input.length < ElderGuard.PIN_MAX_LEN) input += k
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(k, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = p.ink)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (savedHint.isNotBlank() && !showPinHint) {
                Text(
                    "忘记密码？点这里查看提示",
                    fontSize = 13.sp, color = p.accent,
                    modifier = Modifier
                        .clickable { showPinHint = true }
                        .padding(bottom = 6.dp),
                )
            } else if (showPinHint) {
                Text(
                    "提示：$savedHint",
                    fontSize = 13.sp, color = p.accent,
                    modifier = Modifier
                        .clickable { showPinHint = false }
                        .padding(bottom = 6.dp),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                AppButton(text = "取消", onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                AppButton(
                    text = "确认",
                    enabled = !isLocked && input.length >= ElderGuard.PIN_MIN_LEN,
                    onClick = {
                        when (val r = prefs.verify(input)) {
                            is ElderPrefs.VerifyResult.Unlocked -> onVerified()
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
                )
            }
        }
    }
}
