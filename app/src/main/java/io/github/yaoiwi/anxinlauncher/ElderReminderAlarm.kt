package io.github.yaoiwi.anxinlauncher

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 通用提醒闹钟（v0.5.0）：与吃药提醒一样用 setAlarmClock 精确触发，免特殊权限 */
object ElderReminderAlarm {
    private const val REQUEST_CODE = 4101
    const val CHANNEL_ID = "general_reminder"

    fun scheduleNext(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        val list = try { ElderRemindersStore(app).load() } catch (_: Throwable) { emptyList() }
        val next = ElderReminders.soonest(list, nowMillis)
        if (next == null) {
            cancel(app)
            return
        }
        val pi = PendingIntent.getBroadcast(
            app, REQUEST_CODE, Intent(app, ElderReminderAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            am.setAlarmClock(AlarmManager.AlarmClockInfo(next.second, pi), pi)
        } catch (_: Throwable) {}
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            val pi = PendingIntent.getBroadcast(
                app, REQUEST_CODE, Intent(app, ElderReminderAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            am.cancel(pi)
        } catch (_: Throwable) {}
    }

    fun snooze(context: Context, minutes: Int) {
        val app = context.applicationContext
        val fireAt = System.currentTimeMillis() + minutes.coerceIn(1, 120) * 60_000L
        val pi = PendingIntent.getBroadcast(
            app, REQUEST_CODE, Intent(app, ElderReminderAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            am.setAlarmClock(AlarmManager.AlarmClockInfo(fireAt, pi), pi)
        } catch (_: Throwable) {}
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "日程提醒", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "复诊、缴费、生日等日程到点全屏提醒"
                setBypassDnd(true)
                enableVibration(true)
            },
        )
    }
}

class ElderReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        val list = try { ElderRemindersStore(app).load() } catch (_: Throwable) { emptyList() }
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(now))
        val mmDd = today.substring(5)
        val due = list.filter { r ->
            r.time == time && when (r.repeat) {
                ReminderRepeat.DAILY -> true
                ReminderRepeat.ONCE -> r.date == today
                ReminderRepeat.MONTHLY, ReminderRepeat.YEARLY -> r.date == mmDd
            }
        }
        if (due.isNotEmpty()) notifyFullScreen(app, due)
        ElderReminderAlarm.scheduleNext(app, now + 60_000L)
    }

    private fun notifyFullScreen(context: Context, due: List<ElderReminder>) {
        ElderReminderAlarm.ensureChannel(context)
        val launch = PendingIntent.getActivity(
            context, 4102,
            Intent(context, ElderReminderAlarmActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = due.first().title
        val text = if (due.size == 1) "该「$title」了" else "有 ${due.size} 项提醒：${due.joinToString("、") { it.title }}"
        val notification: Notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, ElderReminderAlarm.CHANNEL_ID)
                .setContentTitle("日程提醒：$title")
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setSmallIcon(android.R.drawable.ic_notification_overlay)
                .setCategory(Notification.CATEGORY_ALARM)
                .setFullScreenIntent(launch, true)
                .setAutoCancel(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
                .setContentTitle("日程提醒：$title")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_notification_overlay)
                .setPriority(Notification.PRIORITY_MAX)
                .setFullScreenIntent(launch, true)
                .setAutoCancel(true)
                .build()
        }
        try {
            context.getSystemService(NotificationManager::class.java)?.notify(4103, notification)
        } catch (_: Throwable) {}
    }
}

/** 通用提醒全屏大字页 */
class ElderReminderAlarmActivity : ComponentActivity() {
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
        val list = try { ElderRemindersStore(this).load() } catch (_: Throwable) { emptyList() }
        val now = System.currentTimeMillis()
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(now))
        val mmDd = today.substring(5)
        val due = list.filter { r ->
            r.time == time && when (r.repeat) {
                ReminderRepeat.DAILY -> true
                ReminderRepeat.ONCE -> r.date == today
                ReminderRepeat.MONTHLY, ReminderRepeat.YEARLY -> r.date == mmDd
            }
        }
        setContent {
            val context = LocalContext.current
            DisposableEffect(Unit) {
                val w = (context as? android.app.Activity)?.window
                w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                onDispose { w?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            }
            BackHandler { /* 点「知道了」或「稍后再提醒」关闭，避免误触绕过 */ }
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xFF101418)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("日程提醒", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFC94D))
                    Spacer(Modifier.height(6.dp))
                    Text(time, fontSize = 20.sp, color = Color(0xFFC9D1DC))
                    Spacer(Modifier.height(22.dp))
                    if (due.isEmpty()) {
                        Text("有一条设置的日程提醒。", fontSize = 24.sp, color = Color(0xFFF3F5F8), textAlign = TextAlign.Center)
                    } else {
                        for (r in due) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xFF1C2026))
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                            ) {
                                Text(r.title, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF3F5F8))
                                if (r.note.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(r.note, fontSize = 17.sp, color = Color(0xFFC9D1DC))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF2E7D46))
                                .clickable {
                                    ElderReminderAlarm.scheduleNext(this@ElderReminderAlarmActivity)
                                    finish()
                                }
                                .padding(vertical = 22.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("知道了 ✓", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF2A3039))
                                .clickable {
                                    ElderReminderAlarm.snooze(this@ElderReminderAlarmActivity, 10)
                                    finish()
                                }
                                .padding(vertical = 22.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("10 分钟后再提醒", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC9D1DC))
                        }
                    }
                }
            }
        }
    }
}
