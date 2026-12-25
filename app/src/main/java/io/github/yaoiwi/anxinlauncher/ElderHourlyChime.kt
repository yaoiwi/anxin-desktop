package io.github.yaoiwi.anxinlauncher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * v0.8.0：整点自动报时（可选，默认关闭）。
 *
 * 与吃药提醒同一套 setAlarmClock 精确闹钟（免特殊权限），只在 7:00–21:00 的整点响；
 * 每次只排下一个整点，触发后再排下一个，开机由 [ElderBootReceiver] 重排。
 * 语音仍用系统自带 TTS（[ElderSpeech]），不联网、不上传。
 */
object ElderHourlyChime {
    private const val REQUEST_CODE = 4201
    const val FIRST_HOUR = 7
    const val LAST_HOUR = 21

    /**
     * 下一个整点报时时刻（今天当前整点之后，7..21 点内）：
     * 例如 6:30 → 今天 7:00；7:00 整 → 8:00；21:30 → 明天 7:00。
     */
    fun nextChimeAt(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        var t = ZonedDateTime.of(now.toLocalDate(), LocalTime.of(now.hour, 0), zone).plusHours(1)
        repeat(24) {
            if (t.hour in FIRST_HOUR..LAST_HOUR) return t.toInstant().toEpochMilli()
            t = t.plusHours(1)
        }
        return t.toInstant().toEpochMilli()
    }

    fun scheduleNext(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        val prefs = try { ElderPrefs(app) } catch (_: Throwable) { return }
        if (!prefs.hourlyChime) {
            cancel(app)
            return
        }
        val fireAt = nextChimeAt(nowMillis)
        val pi = PendingIntent.getBroadcast(
            app,
            REQUEST_CODE,
            Intent(app, ElderHourlyChimeReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            am.setAlarmClock(AlarmManager.AlarmClockInfo(fireAt, pi), pi)
        } catch (_: Throwable) { /* 个别 ROM 限制闹钟时静默，下次开关或开机重排 */ }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        try {
            val am = app.getSystemService(AlarmManager::class.java) ?: return
            val pi = PendingIntent.getBroadcast(
                app,
                REQUEST_CODE,
                Intent(app, ElderHourlyChimeReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            am.cancel(pi)
        } catch (_: Throwable) {}
    }
}

/** 整点报时闹钟触发：排下一个整点，并朗读当前时间 */
class ElderHourlyChimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val prefs = try { ElderPrefs(app) } catch (_: Throwable) { return }
        if (!prefs.hourlyChime) return
        val now = System.currentTimeMillis()
        ElderHourlyChime.scheduleNext(app, now + 60_000L)
        try {
            val pending = goAsync()
            // 息屏/锁屏整点报时：短暂持有 CPU 唤醒锁，避免 TTS 刚读一半就被系统休眠打断
            val wakeLock = try {
                (app.getSystemService(Context.POWER_SERVICE) as? PowerManager)
                    ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "anxin:hourlyChime")
                    ?.apply { acquire(16_000L) }
            } catch (_: Throwable) { null }
            ElderSpeech.speak(app, ElderSpeech.timeAnnouncement(now)) {}
            // 系统 TTS 异步朗读；给足 15 秒再结束广播，期间保持进程活跃
            Handler(Looper.getMainLooper()).postDelayed({
                try { wakeLock?.release() } catch (_: Throwable) {}
                try { pending.finish() } catch (_: Throwable) {}
            }, 15_000L)
        } catch (_: Throwable) {}
    }
}
