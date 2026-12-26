package io.github.yaoiwi.anxinlauncher

import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 吃药提醒全屏页（v0.4.1）：锁屏也会亮屏弹出，老人只需要看大字、按一个键。
 * - 「已服用」记录确认并结束提醒（当天该药显示已服用）；
 * - 「10 分钟后再提醒」稍后重新弹；
 * - 不做「跳过」：返回键不关闭，漏服情况可在子女设置里看当天状态。
 */
class ElderMedReminderActivity : ComponentActivity() {
    /** v0.13.0：是否已临时提高媒体音量并开启持续震动（防止重复开始/结束） */
    private var alertStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // v0.13.0：提醒期间临时提高媒体音量（TTS 走媒体通道）并持续震动，结束后恢复
        startAlert()
        // 锁屏上也显示并点亮屏幕（API 27+ 用官方 API，26 走 flag 兜底）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        val store = ElderMedsStore(this)
        val meds = store.load()
        // v0.9.0：稍后提醒 / 未确认重复响铃带药 id 进来，按 id 显示；普通到点仍按当前时间匹配
        val ids = intent.getStringArrayListExtra(ElderMedAlarm.EXTRA_IDS)?.toList().orEmpty()
        val followKey = intent.getStringExtra(ElderMedAlarm.EXTRA_KEY).orEmpty()
        val dueNames = ElderMedAlarmReceiver.dueMedNames(meds, System.currentTimeMillis()).toSet()
        val dueMeds = if (ids.isNotEmpty()) meds.filter { it.id in ids } else meds.filter { it.name in dueNames }
        val dateKey = java.time.LocalDate.now().toString()
        val followUp = intent.getBooleanExtra(ElderMedAlarm.EXTRA_FOLLOW, false)
        // v0.12.0：提醒到点语音播报，老人不用戴眼镜看屏幕
        try {
            if (ElderPrefs(this).speakReminders) {
                ElderSpeech.speak(this, ElderReminderSpeech.medText(dueMeds.map { it.name }, followUp))
            }
        } catch (_: Throwable) {}

        setContent {
            MedReminderContent(
                meds = dueMeds,
                takenIds = store.takenToday(dateKey),
                onTaken = { id -> store.markTaken(id, dateKey) },
                onFinish = {
                    // 已服用：清除本批重复响铃计数与待触发的跟进闹钟
                    try { ElderFollowStore(this).clear(followKey) } catch (_: Throwable) {}
                    try {
                        if (followKey.isNotEmpty()) ElderMedAlarm.cancelFollowUp(this, followKey)
                        else ElderMedAlarm.cancelFollowUp(this)
                    } catch (_: Throwable) {}
                    ElderMedAlarm.scheduleNext(this)
                    finish()
                },
                onSnooze = {
                    // 稍后提醒：重新计一轮，按药 id 在 10 分钟后再提醒（不再依赖时间精确匹配）
                    try { ElderFollowStore(this).clear(followKey) } catch (_: Throwable) {}
                    ElderMedAlarm.snooze(this, 10, dueMeds.map { it.id }, followKey)
                    finish()
                },
            )
        }
    }

    override fun onDestroy() {
        stopAlert()
        try { ElderSpeech.stop() } catch (_: Throwable) {}
        super.onDestroy()
    }

    private fun startAlert() {
        if (alertStarted) return
        alertStarted = true
        try { ElderAlertBoost.begin(this) } catch (_: Throwable) {}
        try { ElderAlertVibrator.start(this) } catch (_: Throwable) {}
    }

    private fun stopAlert() {
        if (!alertStarted) return
        alertStarted = false
        try { ElderAlertVibrator.stop(this) } catch (_: Throwable) {}
        try { ElderAlertBoost.end(this) } catch (_: Throwable) {}
    }
}

@Composable
private fun MedReminderContent(
    meds: List<ElderMed>,
    takenIds: Set<String>,
    onTaken: (String) -> Unit,
    onFinish: () -> Unit,
    onSnooze: () -> Unit,
) {
    val context = LocalContext.current
    // 提醒期间保持亮屏
    DisposableEffect(Unit) {
        val window = (context as? android.app.Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    BackHandler { /* 必须选择「已服用」或「稍后再提醒」，避免误触返回键绕过提醒 */ }

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF101418)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("该吃药了", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFC94D))
            Spacer(Modifier.height(6.dp))
            Text(
                SimpleDateFormat("HH:mm", androidx.compose.ui.platform.LocalConfiguration.current.locales[0]).format(Date()),
                fontSize = 20.sp,
                color = Color(0xFFC9D1DC),
            )
            Spacer(Modifier.height(18.dp))

            if (meds.isEmpty()) {
                Text(
                    "现在是设置的吃药时间。\n打开「子女设置 → 吃药提醒」可查看药单。",
                    fontSize = 24.sp,
                    lineHeight = 36.sp,
                    color = Color(0xFFF3F5F8),
                    textAlign = TextAlign.Center,
                )
            } else {
                for (m in meds) {
                    val taken = m.id in takenIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (taken) Color(0xFF1F3A2A) else Color(0xFF1C2026))
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MedPhoto(m.photoFile)
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.name, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF3F5F8))
                            if (m.note.isNotBlank()) {
                                Text(m.note, fontSize = 15.sp, color = Color(0xFFC9D1DC))
                            }
                        }
                        Text(
                            if (taken) "已服用 ✓" else m.time,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (taken) Color(0xFF7BD88F) else Color(0xFFC9D1DC),
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF2E7D46))
                        .clickable {
                            meds.forEach { if (it.id !in takenIds) onTaken(it.id) }
                            onFinish()
                        }
                        .padding(vertical = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("已服用 ✓", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF2A3039))
                        .clickable(onClick = onSnooze)
                        .padding(vertical = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("10 分钟后再提醒", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC9D1DC))
                }
            }
        }
    }
}

@Composable
private fun MedPhoto(photoFile: String) {
    val context = LocalContext.current
    val bmp = remember(photoFile) {
        if (photoFile.isBlank()) null
        else ElderMedPhotos.file(context, photoFile)?.let {
            try { BitmapFactory.decodeFile(it.absolutePath) } catch (_: Throwable) { null }
        }
    }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.size(56.dp).clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(
            modifier = Modifier.size(56.dp).clip(CircleShape).background(Color(0xFF2A3039)),
            contentAlignment = Alignment.Center,
        ) {
            Text("药", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFC94D))
        }
    }
}
