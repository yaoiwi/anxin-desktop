package io.github.yaoiwi.anxinlauncher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text

/**
 * v0.12.0：找手机全屏页。家人发短信「找手机」后弹出，锁屏也会亮屏，并循环播放系统闹钟铃声；
 * 老人点「找到了，停止响铃」或按返回即可停止，5 分钟无人处理自动停止，避免一直响。
 */
class ElderFindPhoneActivity : ComponentActivity() {
    private var player: MediaPlayer? = null
    private var fallbackRingtone: android.media.Ringtone? = null
    /** v0.13.0：是否已开启提醒音量提升与持续震动 */
    private var alertStarted = false
    /** v0.15.7：找手机临时调大的闹钟音量原值与目标值，停止响铃时恢复（原代码只拉满不恢复） */
    private var savedAlarmVolume: Int = -1
    private var maxAlarmVolumeSet: Int = -1
    private val handler = Handler(Looper.getMainLooper())
    private val autoStop = Runnable {
        if (!isFinishing) {
            stopRinging()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        startRinging()
        handler.postDelayed(autoStop, 5 * 60_000L)
        setContent {
            val context = LocalContext.current
            DisposableEffect(Unit) {
                val w = (context as? android.app.Activity)?.window
                w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                onDispose { w?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }
            BackHandler {
                stopRinging()
                finish()
            }
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xFF101418)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("我在这里", fontSize = 52.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFC94D))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "家人正在找你，手机在响铃",
                        fontSize = 22.sp,
                        color = Color(0xFFF3F5F8),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(36.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().height(78.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF2E7D46))
                            .clickable {
                                stopRinging()
                                finish()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("找到了，停止响铃", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }

    private fun startRinging() {
        // v0.13.0：响铃期间同时提高媒体音量到 70% 以上并持续震动，直到老人点停止或自动结束
        if (!alertStarted) {
            alertStarted = true
            try { ElderAlertBoost.begin(this) } catch (_: Throwable) {}
            try { ElderAlertVibrator.start(this) } catch (_: Throwable) {}
        }
        try {
            val am = getSystemService(AudioManager::class.java)
            try {
                val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                val cur = am.getStreamVolume(AudioManager.STREAM_ALARM)
                if (cur < max) {
                    am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0)
                    savedAlarmVolume = cur
                    maxAlarmVolumeSet = max
                }
            } catch (_: Throwable) { /* 勿扰 / 音量策略限制时继续尝试播放 */ }
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: return
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(this, uri)
            mp.isLooping = true
            mp.prepare()
            mp.start()
            player = mp
        } catch (_: Throwable) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: return
                val r = RingtoneManager.getRingtone(applicationContext, uri)
                r.play()
                fallbackRingtone = r
            } catch (_: Throwable) {}
        }
    }

    private fun stopRinging() {
        handler.removeCallbacks(autoStop)
        if (alertStarted) {
            alertStarted = false
            try { ElderAlertVibrator.stop(this) } catch (_: Throwable) {}
            try { ElderAlertBoost.end(this) } catch (_: Throwable) {}
        }
        try { player?.stop() } catch (_: Throwable) {}
        try { player?.release() } catch (_: Throwable) {}
        player = null
        try { fallbackRingtone?.stop() } catch (_: Throwable) {}
        fallbackRingtone = null
        // v0.15.7：恢复找手机前的闹钟音量（若期间用户自己调过音量则不覆盖）
        val saved = savedAlarmVolume
        val target = maxAlarmVolumeSet
        savedAlarmVolume = -1
        maxAlarmVolumeSet = -1
        if (saved >= 0 && target >= 0) {
            try {
                val am = getSystemService(AudioManager::class.java)
                if (am != null && ElderAlertLogic.shouldRestore(
                        am.getStreamVolume(AudioManager.STREAM_ALARM), target,
                    )
                ) {
                    am.setStreamVolume(AudioManager.STREAM_ALARM, saved, 0)
                }
            } catch (_: Throwable) {}
        }
    }

    override fun onDestroy() {
        stopRinging()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "find_phone"
        private const val NOTIFICATION_ID = 5002

        private fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "找手机", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "家人发短信「找手机」时的响铃与全屏提醒"
                    setBypassDnd(true)
                    enableVibration(true)
                }
            )
        }

        /** 由通知监听服务调用：发全屏通知 + 直接拉起兜底 */
        fun trigger(context: Context, fromName: String) {
            val app = context.applicationContext
            ensureChannel(app)
            val intent = Intent(app, ElderFindPhoneActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pi = PendingIntent.getActivity(
                app, 5001, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val name = fromName.trim().take(12).ifEmpty { "家人" }
            val notification: Notification = Notification.Builder(app, CHANNEL_ID)
                .setContentTitle("家人正在找手机")
                .setContentText("$name 发来「找手机」，点这里停止响铃")
                .setSmallIcon(android.R.drawable.ic_notification_overlay)
                .setCategory(Notification.CATEGORY_ALARM)
                .setFullScreenIntent(pi, true)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            try {
                app.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification)
            } catch (_: Throwable) {}
            try { app.startActivity(intent) } catch (_: Throwable) {}
        }
    }
}
