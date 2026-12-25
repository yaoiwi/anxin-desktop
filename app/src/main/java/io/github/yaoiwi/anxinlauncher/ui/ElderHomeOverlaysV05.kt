package io.github.yaoiwi.anxinlauncher.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderFamily
import io.github.yaoiwi.anxinlauncher.ElderOfflineSpeech
import io.github.yaoiwi.anxinlauncher.ElderFamilyStore
import io.github.yaoiwi.anxinlauncher.ElderVoiceFind
import io.github.yaoiwi.anxinlauncher.MissedCall
import io.github.yaoiwi.anxinlauncher.VoiceMatch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField

/** 未接来电大字列表：点一下直接回拨，点「全部已读」清空提醒 */
@Composable
internal fun MissedCallsOverlay(
    calls: List<MissedCall>,
    fontTier: Int,
    onDial: (String) -> Unit,
    onMarkRead: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val family = remember { try { ElderFamilyStore(context).load() } catch (_: Throwable) { emptyList() } }
    BackHandler { onBack() }
    Column(
        modifier = Modifier.fillMaxSize().background(ElderBg).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("未接来电", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(4.dp))
        Text(
            if (calls.isEmpty()) "最近没有未接来电" else "点一位家人名字，直接回拨给他",
            fontSize = tierSp(16, fontTier),
            color = ElderSubInk,
        )
        Spacer(Modifier.height(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (calls.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(24.dp))
                        .background(ElderCard),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("放心，没有漏接的电话", fontSize = tierSp(22, fontTier), color = ElderSubInk)
                }
            } else {
                for (c in calls.take(12)) {
                    val name = family.firstOrNull { ElderFamily.normalizePhone(it.phone) == c.number }?.name
                        ?: c.number
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(ElderCard)
                            .clickable { onDial(c.number) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                name,
                                fontSize = tierSp(23, fontTier),
                                fontWeight = FontWeight.Bold,
                                color = ElderInk,
                                maxLines = 1,
                            )
                            Text(
                                "${io.github.yaoiwi.anxinlauncher.ElderMissedCalls.formatTime(c.lastAtMs)} · 未接 ${c.count} 次",
                                fontSize = 14.sp,
                                color = ElderSubInk,
                            )
                        }
                        Text("回拨", fontSize = tierSp(19, fontTier), fontWeight = FontWeight.Bold, color = ElderAccent)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (calls.isNotEmpty()) {
            BigActionButton(text = "全部已读", fontTier = fontTier, onClick = onMarkRead)
            Spacer(Modifier.height(10.dp))
        }
        BigActionButton(text = "返回桌面", fontTier = fontTier, onClick = onBack)
    }
}

/** 内置大字拨号盘：3x4 大按键，点「拨打」按当前一键直拨设置呼出 */
@Composable
internal fun DialPadOverlay(
    fontTier: Int,
    onDial: (String) -> Unit,
    onBack: () -> Unit,
) {
    var number by remember { mutableStateOf("") }
    BackHandler { onBack() }
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#")
    Column(
        modifier = Modifier.fillMaxSize().background(ElderBg).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text("大字拨号", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(ElderCard).padding(horizontal = 16.dp, vertical = 18.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = number.ifEmpty { "请输入电话号码" },
                fontSize = tierSp(34, fontTier),
                fontWeight = FontWeight.Bold,
                color = if (number.isEmpty()) ElderSubInk else ElderInk,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0..3) {
                Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (col in 0..2) {
                        val k = keys[row * 3 + col]
                        Box(
                            modifier = Modifier.weight(1f).fillMaxSize()
                                .clip(RoundedCornerShape(20.dp))
                                .background(ElderCard)
                                .clickable { if (number.length < 20) number += k },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(k, fontSize = tierSp(36, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.weight(1f).height(bigButtonHeightDp(fontTier))
                    .clip(RoundedCornerShape(20.dp))
                    .background(ElderCard)
                    .clickable { number = number.dropLast(1) },
                contentAlignment = Alignment.Center,
            ) {
                Text("删一位", fontSize = tierSp(20, fontTier), fontWeight = FontWeight.SemiBold, color = ElderInk)
            }
            Box(
                modifier = Modifier.weight(1.5f).height(bigButtonHeightDp(fontTier))
                    .clip(RoundedCornerShape(20.dp))
                    .background(ElderAccentFill)
                    .clickable(enabled = number.isNotEmpty()) { onDial(number) },
                contentAlignment = Alignment.Center,
            ) {
                Text("拨打 ✓", fontSize = tierSp(24, fontTier), fontWeight = FontWeight.Bold, color = ElderOnAccent)
            }
        }
        Spacer(Modifier.height(10.dp))
        BigActionButton(text = "返回桌面", fontTier = fontTier, onClick = onBack)
    }
}

/**
 * 语音找人浮层（v0.6.0 内置离线中文识别）：
 *  - 只有子女在设置里授权麦克风、老人点「语音找人」后才启动一次识别；
 *  - 模型随 APK 提供，不依赖系统语音引擎、不联网、不上传；
 *  - 识别结果交给 [ElderVoiceFind.match] 匹配家人或内置功能，立即执行；
 *  - 听不清或打不开时可点「手动输入要找谁」兜底。
 */
@Composable
internal fun VoiceFindOverlay(
    fontTier: Int,
    onResult: (VoiceMatch) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var status by remember { mutableStateOf("正在准备内置语音…") }
    var partial by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var runId by remember { mutableStateOf(0) }
    var showManual by remember { mutableStateOf(false) }
    var manualInput by remember { mutableStateOf("") }

    val handleSpoken: (String) -> Unit = { spoken ->
        val family = try { ElderFamilyStore(context).load() } catch (_: Throwable) { emptyList() }
        val match = ElderVoiceFind.match(spoken, family)
        if (match != null) {
            Toast.makeText(context, "听到了：$spoken", Toast.LENGTH_SHORT).show()
            onResult(match)
        } else {
            status = "没听懂「$spoken」"
            error = "请说家人名字，或「打开手电筒」「报时」「扫一扫」"
        }
    }

    DisposableEffect(runId) {
        partial = ""
        error = ""
        val granted = context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) {
            status = "没有麦克风权限"
            error = "请返回桌面重新点「🎤 说话」，并允许麦克风"
            return@DisposableEffect onDispose {}
        }
        status = "正在准备内置语音…"
        val session = ElderOfflineSpeech.Session(context)
        var finished = false
        session.start(
            onReady = {
                if (!finished) status = "正在听，请说话…"
            },
            onPartial = { text ->
                if (!finished) {
                    partial = text
                    status = "正在听，请说话…"
                }
            },
            onFinal = { spoken ->
                if (!finished) {
                    finished = true
                    session.stop()
                    partial = ""
                    if (spoken.isBlank()) {
                        status = "没听到，请再说一次"
                        error = "点「再说一次」，或点「手动输入要找谁」"
                    } else {
                        handleSpoken(spoken)
                    }
                }
            },
            onError = { msg ->
                if (!finished) {
                    finished = true
                    status = "内置语音启动失败"
                    error = "请点「手动输入要找谁」；$msg"
                }
            },
        )
        onDispose { session.close() }
    }

    BackHandler { onBack() }
    Column(
        modifier = Modifier.fillMaxSize().background(ElderBg).padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("语音找人", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier.size(112.dp).clip(RoundedCornerShape(56.dp))
                .background(if (error.isEmpty()) ElderAccentFill else ElderCard),
            contentAlignment = Alignment.Center,
        ) {
            Text("🎤", fontSize = 56.sp)
        }
        Spacer(Modifier.height(18.dp))
        Text(status, fontSize = tierSp(23, fontTier), fontWeight = FontWeight.Bold, color = ElderInk, textAlign = TextAlign.Center)
        if (partial.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                "听到：$partial",
                fontSize = tierSp(18, fontTier),
                fontWeight = FontWeight.SemiBold,
                color = ElderAccent,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
        if (error.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(error, fontSize = tierSp(15, fontTier), color = ElderSubInk, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "内置离线中文识别，不联网、不上传；能说：给大女儿打电话 / 给大女儿打微信视频 / 打开手电筒 / 报时 / 扫一扫 / 收款码 / 未接来电 / 紧急求助",
            fontSize = 13.sp, lineHeight = 19.sp, color = ElderSubInk, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        if (showManual) {
            TextField(
                value = manualInput,
                onValueChange = { manualInput = it.take(40) },
                label = "输入要找的家人或功能（如：给大女儿打电话）",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.weight(1f).height(bigButtonHeightDp(fontTier))
                        .clip(RoundedCornerShape(20.dp)).background(ElderCard)
                        .clickable { showManual = false; manualInput = "" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("收起", fontSize = tierSp(18, fontTier), fontWeight = FontWeight.SemiBold, color = ElderInk)
                }
                Box(
                    modifier = Modifier.weight(1.5f).height(bigButtonHeightDp(fontTier))
                        .clip(RoundedCornerShape(20.dp)).background(ElderAccentFill)
                        .clickable(enabled = manualInput.isNotBlank()) {
                            val text = manualInput.trim()
                            showManual = false
                            manualInput = ""
                            if (text.isNotEmpty()) handleSpoken(text)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("确定 ✓", fontSize = tierSp(20, fontTier), fontWeight = FontWeight.Bold, color = ElderOnAccent)
                }
            }
        } else {
            BigActionButton(text = "再说一次", fontTier = fontTier, onClick = {
                runId++
                partial = ""
                error = ""
            })
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.weight(1f).height(bigButtonHeightDp(fontTier))
                        .clip(RoundedCornerShape(20.dp)).background(ElderCard)
                        .clickable { showManual = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("手动输入要找谁", fontSize = tierSp(18, fontTier), fontWeight = FontWeight.SemiBold, color = ElderInk)
                }
                Box(
                    modifier = Modifier.weight(1f).height(bigButtonHeightDp(fontTier))
                        .clip(RoundedCornerShape(20.dp)).background(ElderCard)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("返回桌面", fontSize = tierSp(18, fontTier), fontWeight = FontWeight.SemiBold, color = ElderInk)
                }
            }
        }
    }
}

/** 与 BigActionButton 同款的全宽大按钮，颜色可指定（用于强调主操作） */
@Composable
internal fun BigActionButtonColored(
    text: String,
    fontTier: Int,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth().height(bigButtonHeightDp(fontTier))
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = tierSp(22, fontTier), fontWeight = FontWeight.Bold, color = fg)
    }
}
