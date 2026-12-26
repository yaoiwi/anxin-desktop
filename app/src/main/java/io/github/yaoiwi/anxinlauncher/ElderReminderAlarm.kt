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

/**
 * 通用提醒闹钟（v0.5.0，v0.9.0 加未确认重复响铃）：与吃药提醒一样用 setAlarmClock 精确触发，免特殊权限。
 * v0.9.0：
 *  - 点「知道了」会写入当天确认记录（首页「今天有 N 项没确认」随之消失）；
 *  - 「10 分钟后再提醒」与「未确认重复响铃」走带提醒 id 的跟进闹钟，不再依赖时间精确匹配，
 *    修复了原来点稍后提醒后到点不响的问题；
 *  - 没确认就每 10 分钟再响一次，最多 3 次（含首次），可在设置页关闭。
 */
object ElderReminderAlarm {
    private const val REQUEST_CODE = 4101
    private const val REQUEST_CODE_FOLLOW = 4104
    private const val FOLLOW_REQUEST_BASE = 60_000
    private const val FOLLOW_TAG = "rem"
    const val CHANNEL_ID = "general_reminder"
    const val ACTION_FOLLOW = "io.github.yaoiwi.anxinlauncher.action.REMINDER_FOLLOW"
    const val EXTRA_IDS = "reminder_ids"
    const val EXTRA_KEY = "follow_key"
    const val EXTRA_FOLLOW = "follow_up"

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
            cancelFollowUp(app)
        } catch (_: Throwable) {}
    }

    /** v0.9.0：排带提醒 id 的跟进闹钟（稍后再提醒 / 未确认重复响铃） */
    fun scheduleFollowUp(context: Context, ids: List<String>, atMs: Long, key: String) {
        if (ids.isEmpty()) return
        val app = context.applicationContext
        val realKey = ElderFollowUp.effectiveKey(key, ids)
        val intent = Intent(app, ElderReminderAlarmReceiver::class.java).apply {
            action = ACTION_FOLLOW
            putStringArrayListExtra(EXTRA_IDS, ArrayList(ids))
            putExtra(EXTRA_KEY, realKey)
        }
        val pi = PendingIntent.getBroadcast(
            app, ElderFollowUp.followRequestCode(FOLLOW_REQUEST_BASE, realKey), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            am.setAlarmClock(AlarmManager.AlarmClockInfo(atMs, pi), pi)
            try { ElderFollowStore(app).addActiveFollowKey(FOLLOW_TAG, realKey) } catch (_: Throwable) {}
        } catch (_: Throwable) {}
    }

    /** v0.15.7：传 key 只取消该批次跟进闹钟；key 为空才取消全部（兼容清空数据场景） */
    fun cancelFollowUp(context: Context, key: String? = null) {
        val app = context.applicationContext
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            val store = try { ElderFollowStore(app) } catch (_: Throwable) { null }
            fun cancelOne(k: String?) {
                val rc = if (k.isNullOrEmpty()) REQUEST_CODE_FOLLOW
                    else ElderFollowUp.followRequestCode(FOLLOW_REQUEST_BASE, k)
                val pi = PendingIntent.getBroadcast(
                    app, rc,
                    Intent(app, ElderReminderAlarmReceiver::class.java).apply { action = ACTION_FOLLOW },
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                if (pi != null) {
                    am.cancel(pi)
                    try { pi.cancel() } catch (_: Throwable) {}
                }
            }
            if (!key.isNullOrEmpty()) {
                cancelOne(key)
                store?.removeActiveFollowKey(FOLLOW_TAG, key)
            } else {
                for (k in store?.activeFollowKeys(FOLLOW_TAG).orEmpty()) cancelOne(k)
                cancelOne(null)
                store?.removeActiveFollowKey(FOLLOW_TAG, null)
            }
        } catch (_: Throwable) {}
    }

    fun snooze(context: Context, minutes: Int, ids: List<String> = emptyList(), key: String = "") {
        val app = context.applicationContext
        val fireAt = System.currentTimeMillis() + minutes.coerceIn(1, 120) * 60_000L
        if (ids.isNotEmpty()) {
            scheduleFollowUp(app, ids, fireAt, key)
            return
        }
        val pi = PendingIntent.getBroadcast(
            app, REQUEST_CODE, Intent(app, ElderReminderAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            am.setAlarmClock(AlarmManager.AlarmClockInfo(fireAt, pi), pi)
        } catch (_: Throwable) {}
    }

    /** 此刻到点的提醒（按「HH:mm + 重复规则」匹配；纯函数便于单测） */
    fun dueAt(list: List<ElderReminder>, nowMillis: Long): List<ElderReminder> {
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(nowMillis))
        val mmDd = today.substring(5)
        return list.filter { r ->
            r.time == time && when (r.repeat) {
                ReminderRepeat.DAILY -> true
                ReminderRepeat.ONCE -> r.date == today
                ReminderRepeat.MONTHLY, ReminderRepeat.YEARLY -> r.date == mmDd
            }
        }
    }

    fun ensureChannel(context: Context) {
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
        val prefs = try { ElderPrefs(app) } catch (_: Throwable) { null }
        val repeatOn = prefs?.repeatUnconfirmed ?: true
        val quietOn = prefs?.quietHours ?: true
        val morningAt = ElderQuietHours.deferToMorning(now, quietOn)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(now))
        val store = ElderFollowStore(app)
        if (intent.action == ElderReminderAlarm.ACTION_FOLLOW) {
            val ids = intent.getStringArrayListExtra(ElderReminderAlarm.EXTRA_IDS)?.toList().orEmpty()
            val key = intent.getStringExtra(ElderReminderAlarm.EXTRA_KEY).orEmpty()
            val acked = prefs?.reminderAckKeys() ?: emptySet()
            val done = ids.filter { ElderMissedReminders.ackKey(today, it) in acked }.toSet()
            val pending = ElderFollowUp.pendingIds(ids, done)
            val due = list.filter { it.id in pending }
            if (pending.isEmpty() || due.isEmpty()) {
                store.clear(key)
                ElderReminderAlarm.cancelFollowUp(app, key)
            } else if (morningAt > now) {
                // v0.12.0 夜间勿扰：不响铃，推迟到早上 7:00（不计入重复次数）
                ElderReminderAlarm.scheduleFollowUp(app, pending, morningAt, key)
            } else {
                val attempts = store.bump(key)
                notifyFullScreen(app, due, pending, key, followUp = true)
                if (repeatOn && ElderFollowUp.shouldRepeat(attempts)) {
                    ElderReminderAlarm.scheduleFollowUp(app, pending, ElderFollowUp.nextFireAt(now), key)
                } else {
                    ElderReminderAlarm.cancelFollowUp(app, key)
                }
            }
        } else {
            val due = ElderReminderAlarm.dueAt(list, now)
            if (due.isNotEmpty()) {
                val ids = due.map { it.id }
                val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
                val key = ElderFollowUp.reminderKey(today, time)
                store.start(key)
                if (morningAt > now) {
                    // v0.12.0 夜间勿扰：夜里到点的日程推迟到早上 7:00 提醒
                    ElderReminderAlarm.scheduleFollowUp(app, ids, morningAt, key)
                } else {
                    notifyFullScreen(app, due, ids, key, followUp = false)
                    if (repeatOn && ElderFollowUp.shouldRepeat(1)) {
                        ElderReminderAlarm.scheduleFollowUp(app, ids, ElderFollowUp.nextFireAt(now), key)
                    }
                }
            }
        }
        ElderReminderAlarm.scheduleNext(app, now + 60_000L)
    }

    private fun notifyFullScreen(
        context: Context,
        due: List<ElderReminder>,
        ids: List<String> = emptyList(),
        key: String = "",
        followUp: Boolean = false,
    ) {
        ElderReminderAlarm.ensureChannel(context)
        val launchIntent = Intent(context, ElderReminderAlarmActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putStringArrayListExtra(ElderReminderAlarm.EXTRA_IDS, ArrayList(ids))
            .putExtra(ElderReminderAlarm.EXTRA_KEY, key)
            .putExtra(ElderReminderAlarm.EXTRA_FOLLOW, followUp)
        val launch = PendingIntent.getActivity(
            context, if (followUp) 4105 else 4102, launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = due.first().title
        val text = if (due.size == 1) "该「$title」了" else "有 ${due.size} 项提醒：${due.joinToString("、") { it.title }}"
        // minSdk 26：直接用 NotificationChannel（App 自带渠道），无需旧版分支
        val notification: Notification = Notification.Builder(context, ElderReminderAlarm.CHANNEL_ID)
            .setContentTitle(if (followUp) "日程提醒（还没确认）：$title" else "日程提醒：$title")
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setSmallIcon(android.R.drawable.ic_notification_overlay)
            .setCategory(Notification.CATEGORY_ALARM)
            .setFullScreenIntent(launch, true)
            .setAutoCancel(true)
            .build()
        try {
            context.getSystemService(NotificationManager::class.java)?.notify(4103, notification)
        } catch (_: Throwable) {}
    }
}

/** 通用提醒全屏大字页 */
class ElderReminderAlarmActivity : ComponentActivity() {
    /** v0.13.0：是否已临时提高媒体音量并开启持续震动 */
    private var alertStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // v0.13.0：提醒期间临时提高媒体音量（TTS 走媒体通道）并持续震动，结束后恢复
        startAlert()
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
        // v0.9.0：稍后提醒 / 未确认重复响铃带提醒 id 进来，按 id 显示；普通到点仍按时间匹配
        val ids = intent.getStringArrayListExtra(ElderReminderAlarm.EXTRA_IDS)?.toList().orEmpty()
        val followKey = intent.getStringExtra(ElderReminderAlarm.EXTRA_KEY).orEmpty()
        val due = if (ids.isNotEmpty()) list.filter { it.id in ids } else ElderReminderAlarm.dueAt(list, now)
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
        val followUp = intent.getBooleanExtra(ElderReminderAlarm.EXTRA_FOLLOW, false)
        // v0.12.0：日程提醒到点语音播报
        try {
            if (ElderPrefs(this).speakReminders) {
                ElderSpeech.speak(this, ElderReminderSpeech.generalText(due.map { it.title }, followUp))
            }
        } catch (_: Throwable) {}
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
                                    // v0.9.0：点「知道了」写入当天确认记录，首页未确认提示随之消失
                                    try {
                                        val prefs = ElderPrefs(this@ElderReminderAlarmActivity)
                                        val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                                        for (r in due) {
                                            prefs.ackReminder(ElderMissedReminders.ackKey(dateKey, r.id), dateKey)
                                        }
                                        if (followKey.isNotEmpty()) {
                                            ElderFollowStore(this@ElderReminderAlarmActivity).clear(followKey)
                                            ElderReminderAlarm.cancelFollowUp(this@ElderReminderAlarmActivity, followKey)
                                        } else {
                                            ElderReminderAlarm.cancelFollowUp(this@ElderReminderAlarmActivity)
                                        }
                                    } catch (_: Throwable) {}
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
                                    // 稍后提醒：重新计一轮，按提醒 id 在 10 分钟后再提醒
                                    try { if (followKey.isNotEmpty()) ElderFollowStore(this@ElderReminderAlarmActivity).clear(followKey) } catch (_: Throwable) {}
                                    ElderReminderAlarm.snooze(this@ElderReminderAlarmActivity, 10, due.map { it.id }, followKey)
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
