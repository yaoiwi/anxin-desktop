package io.github.appgate.appgate.ui

import android.content.Intent
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.appgate.appgate.ElderFamily
import io.github.appgate.appgate.ElderFamilyStore
import io.github.appgate.appgate.ElderVoiceFind
import io.github.appgate.appgate.MissedCall
import io.github.appgate.appgate.VoiceMatch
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
                                "${io.github.appgate.appgate.ElderMissedCalls.formatTime(c.lastAtMs)} · 未接 ${c.count} 次",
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
 * 语音找人浮层（系统 SpeechRecognizer，中文离线优先）：
 *  - 只有子女在设置里授权麦克风、老人点「语音找人」后才启动一次识别；
 *  - 识别结果交给 [ElderVoiceFind.match] 匹配家人或内置功能，立即执行；
 *  - 不录音、不上传，识别引擎由系统提供，用完即销毁。
 */
@Composable
internal fun VoiceFindOverlay(
    fontTier: Int,
    onResult: (VoiceMatch) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var status by remember { mutableStateOf("正在启动语音识别…") }
    var error by remember { mutableStateOf("") }
    var runId by remember { mutableStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var showManual by remember { mutableStateOf(false) }
    var manualInput by remember { mutableStateOf("") }

    val handleSpoken: (String) -> Unit = { spoken ->
        val family = try { ElderFamilyStore(context).load() } catch (_: Throwable) { emptyList() }
        val match = ElderVoiceFind.match(spoken, family)
        if (match != null) {
            Toast.makeText(context, "明白了：$spoken", Toast.LENGTH_SHORT).show()
            onResult(match)
        } else {
            status = "没听懂「$spoken」"
            error = "请说家人名字，或「打开手电筒」「报时」「扫一扫」"
        }
    }

    // 兜底路径：系统语音输入界面（部分国产 ROM 的后台 SpeechRecognizer 静默失效，但系统输入法可用）
    val systemVoiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) handleSpoken(spoken)
            else {
                status = "没听到声音，请再说一次"
                error = ""
            }
        } else {
            status = "已取消系统语音输入"
            error = ""
        }
    }
    val launchSystemVoice: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "请说要找谁，或要打开哪项功能")
        }
        val target = try { intent.resolveActivity(context.packageManager) } catch (_: Throwable) { null }
        if (target == null) {
            status = "此设备没有系统语音输入界面"
            error = "请点「手动输入要找谁」，或到「子女设置 → 语音引擎设置」安装语音输入"
        } else {
            try {
                systemVoiceLauncher.launch(intent)
            } catch (_: Throwable) {
                status = "系统语音输入启动失败"
                error = "请点「手动输入要找谁」，或到「子女设置 → 语音引擎设置」检查"
            }
        }
    }

    // 超时保护：9 秒内引擎既没进入聆听也没报错，视为静默挂起，给出明确降级入口
    LaunchedEffect(runId) {
        ready = false
        status = "正在启动语音识别…"
        error = ""
        delay(9_000L)
        if (!ready) {
            status = "语音引擎没响应"
            error = "请点「用系统语音输入」或「手动输入要找谁」"
        }
    }

    DisposableEffect(runId) {
        val available = try { SpeechRecognizer.isRecognitionAvailable(context) } catch (_: Throwable) { false }
        val sr = if (available) try { SpeechRecognizer.createSpeechRecognizer(context) } catch (_: Throwable) { null } else null
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {
                ready = true
                status = "正在听，请说话…"
                error = ""
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { status = "听完了，正在找…" }
            override fun onError(code: Int) {
                ready = true
                status = "没听清，请再说一次"
                error = when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "可试着说「给大女儿打电话」或「打开手电筒」"
                    SpeechRecognizer.ERROR_AUDIO -> "麦克风没准备好，请点「用系统语音输入」"
                    else -> "语音识别暂时不可用，请点「用系统语音输入」或返回桌面"
                }
            }
            override fun onResults(results: android.os.Bundle?) {
                ready = true
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                handleSpoken(spoken)
            }
            override fun onPartialResults(partial: android.os.Bundle?) {}
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        }
        if (sr != null) {
            sr.setRecognitionListener(listener)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            try { sr.startListening(intent) } catch (_: Throwable) {
                ready = true
                status = "语音识别启动失败"
                error = "请点「用系统语音输入」或「手动输入要找谁」"
            }
        } else {
            ready = true
            status = "此设备不支持后台语音识别"
            error = "可点「用系统语音输入」或「手动输入要找谁」"
        }
        onDispose {
            try { sr?.cancel() } catch (_: Throwable) {}
            try { sr?.destroy() } catch (_: Throwable) {}
        }
    }

    BackHandler { onBack() }
    Column(
        modifier = Modifier.fillMaxSize().background(ElderBg).padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("语音找人", fontSize = tierSp(32, fontTier), fontWeight = FontWeight.Bold, color = ElderInk)
        Spacer(Modifier.height(24.dp))
        Box(
            modifier = Modifier.size(128.dp).clip(RoundedCornerShape(64.dp))
                .background(if (error.isEmpty()) ElderAccentFill else ElderCard),
            contentAlignment = Alignment.Center,
        ) {
            Text("🎤", fontSize = 64.sp)
        }
        Spacer(Modifier.height(24.dp))
        Text(status, fontSize = tierSp(24, fontTier), fontWeight = FontWeight.Bold, color = ElderInk, textAlign = TextAlign.Center)
        if (error.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(error, fontSize = tierSp(16, fontTier), color = ElderSubInk, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "能说：给大女儿打电话 / 给大女儿打微信视频 / 打开手电筒 / 收款码 / 扫一扫 / 报时 / 未接来电",
            fontSize = 14.sp, color = ElderSubInk, textAlign = TextAlign.Center,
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
            BigActionButton(text = "用系统语音输入", fontTier = fontTier, onClick = launchSystemVoice)
            Spacer(Modifier.height(10.dp))
            BigActionButton(text = "手动输入要找谁", fontTier = fontTier, onClick = { showManual = true })
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.weight(1f).height(bigButtonHeightDp(fontTier))
                        .clip(RoundedCornerShape(20.dp)).background(ElderCard)
                        .clickable { runId++ },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("再说一次", fontSize = tierSp(18, fontTier), fontWeight = FontWeight.SemiBold, color = ElderInk)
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
