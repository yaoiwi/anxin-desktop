package io.github.appgate.appgate.ui

import android.content.Intent
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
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
import io.github.appgate.appgate.ElderFamily
import io.github.appgate.appgate.ElderFamilyStore
import io.github.appgate.appgate.ElderVoiceFind
import io.github.appgate.appgate.MissedCall
import io.github.appgate.appgate.VoiceMatch
import top.yukonga.miuix.kmp.basic.Text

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
    var status by remember { mutableStateOf("正在听，请说「给大女儿打电话」…") }
    var error by remember { mutableStateOf("") }
    var runId by remember { mutableStateOf(0) }

    DisposableEffect(runId) {
        val sr = try { SpeechRecognizer.createSpeechRecognizer(context) } catch (_: Throwable) { null }
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {
                status = "正在听，请说话…"
                error = ""
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { status = "听完了，正在找…" }
            override fun onError(code: Int) {
                status = "没听清，请再说一次"
                error = when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "可试着说「给大女儿打电话」或「打开手电筒」"
                    SpeechRecognizer.ERROR_AUDIO -> "麦克风没准备好，请重试"
                    else -> "语音识别暂时不可用，可点下方返回"
                }
            }
            override fun onResults(results: android.os.Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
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
                status = "语音识别启动失败"
                error = "请确认系统已安装语音输入法"
            }
        } else {
            status = "此设备不支持语音识别"
            error = "可直接在桌面点卡片操作"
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
        BigActionButton(text = "再说一次", fontTier = fontTier, onClick = { runId++ })
        Spacer(Modifier.height(10.dp))
        BigActionButton(text = "返回桌面", fontTier = fontTier, onClick = onBack)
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
