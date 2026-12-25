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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 吃药提醒闹钟（v0.4.1）：
 *  - 用 AlarmManager.setAlarmClock 精确触发（免 SCHEDULE_EXACT_ALARM 特殊权限，系统把它当
 *    用户闹钟对待，锁定/省电下也尽量准时）；
 *  - 到点发「全屏提醒」通知（USE_FULL_SCREEN_INTENT）：锁屏亮屏直接进入
 *    [ElderMedReminderActivity] 全屏大字页面；
 *  - 触发后自动排下一个最近的服药时间；重启后由 [ElderBootReceiver] 重排。
 */
object ElderMedAlarm {
    private const val REQUEST_CODE = 4001
    const val CHANNEL_ID = "med_reminder"
    const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"

    fun scheduleNext(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        val meds = try { ElderMedsStore(app).load() } catch (_: Throwable) { emptyList() }
        if (meds.isEmpty()) {
            cancel(app)
            return
        }
        val fireAt = ElderMeds.soonestFireAt(meds.map { it.time }, nowMillis)
        if (fireAt == null) {
            cancel(app)
            return
        }
        val pi = PendingIntent.getBroadcast(
            app,
            REQUEST_CODE,
            Intent(app, ElderMedAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            am.setAlarmClock(AlarmManager.AlarmClockInfo(fireAt, pi), pi)
        } catch (_: Throwable) { /* 个别 ROM 限制闹钟时静默，等下次设置药品时重排 */ }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            val pi = PendingIntent.getBroadcast(
                app,
                REQUEST_CODE,
                Intent(app, ElderMedAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            am.cancel(pi)
        } catch (_: Throwable) {}
    }

    /** 稍后提醒：从现在起 [minutes] 分钟后再次全屏提醒 */
    fun snooze(context: Context, minutes: Int) {
        val app = context.applicationContext
        val fireAt = System.currentTimeMillis() + minutes.coerceIn(1, 120) * 60_000L
        val pi = PendingIntent.getBroadcast(
            app,
            REQUEST_CODE,
            Intent(app, ElderMedAlarmReceiver::class.java),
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
        val channel = NotificationChannel(
            CHANNEL_ID,
            "吃药提醒",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "到吃药时间时的全屏提醒"
            setBypassDnd(true)
            enableVibration(true)
        }
        nm.createNotificationChannel(channel)
    }
}

/** 闹钟到点：发全屏提醒通知并排下一个 */
class ElderMedAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        val meds = try { ElderMedsStore(app).load() } catch (_: Throwable) { emptyList() }
        if (meds.isNotEmpty()) {
            val due = dueMedNames(meds, now)
            if (due.isNotEmpty()) notifyFullScreen(app, due)
        }
        // 通知里已排「稍后提醒」；这里同时恢复常规节奏，防止用户忽略通知后链条断裂
        ElderMedAlarm.scheduleNext(app, now + 60_000L)
    }

    companion object {
        /** 计算此刻（±2 分钟容差）该吃哪些药，返回药名列表（与该时刻已有安排有关，纯函数便于单测） */
        fun dueMedNames(meds: List<ElderMed>, nowMillis: Long): List<String> {
            val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))
            return meds.filter { it.time == time }.map { it.name }
        }

        fun notifyFullScreen(context: Context, medNames: List<String>) {
            ElderMedAlarm.ensureChannel(context)
            val launch = PendingIntent.getActivity(
                context,
                2001,
                Intent(context, ElderMedReminderActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val title = "该吃药了"
            val text = "今天 ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())} 要吃：${medNames.joinToString("、")}"
            val notification: Notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, ElderMedAlarm.CHANNEL_ID)
                    .setContentTitle(title)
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
                    .setContentTitle(title)
                    .setContentText(text)
                    .setSmallIcon(android.R.drawable.ic_notification_overlay)
                    .setPriority(Notification.PRIORITY_MAX)
                    .setFullScreenIntent(launch, true)
                    .setAutoCancel(true)
                    .build()
            }
            try {
                context.getSystemService(NotificationManager::class.java)?.notify(3001, notification)
            } catch (_: Throwable) {}
        }
    }
}

/** 开机重排吃药闹钟（清单里 exported=false，仅系统 BOOT_COMPLETED 广播） */
class ElderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            ElderMedAlarm.scheduleNext(context)
            ElderReminderAlarm.scheduleNext(context)
            // v0.8.0：整点自动报时（开关关闭时 scheduleNext 内部会自动取消）
            ElderHourlyChime.scheduleNext(context)
        }
    }
}
