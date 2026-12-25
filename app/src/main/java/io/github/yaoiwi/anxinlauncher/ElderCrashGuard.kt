package io.github.yaoiwi.anxinlauncher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Process
import androidx.core.content.edit
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v0.13.0：长辈桌面崩溃兜底（参考乐龄桌面 / 银杏 OldLauncher 的防崩溃思路）。
 *
 * 安心桌面是默认 HOME：一旦未捕获异常闪退，老人可能面对黑屏或回退到系统临时桌面。
 * 处理流程：
 *  1. 记录异常摘要到本机运行日志（tags=CRASH）并写一个待提示标记；
 *  2. 延迟约 0.8 秒用 AlarmManager 重新拉起桌面（不调用系统默认崩溃处理，避免「已停止运行」弹窗）；
 *  3. 下次进入桌面时顶部提示「上次运行意外退出，已记录日志，点这里查看」，点开就是运行日志；
 *  4. 60 秒内连续崩溃不再自动重启，避免无限重启循环把手机拖死。
 *
 * 只在本机处理，不上传、不联网；日志写入失败也不会影响重启与退出。
 */
object ElderCrashGuard {
    const val TAG = "CRASH"
    const val RESTART_DELAY_MS = 800L
    /** 两次自动重启的最小间隔：60 秒内再次崩溃只记录不重启，防止循环 */
    const val MIN_RESTART_INTERVAL_MS = 60_000L
    private const val NOTICE_FILE = "crash-last.txt"
    private const val PREFS_NAME = "elder_crash"
    private const val KEY_LAST_CRASH_AT = "lastCrashAtMs"
    private const val MAX_REASON_CHARS = 800

    /** 是否允许安排自动重启（纯函数）：从未崩溃过，或距上次崩溃已超过 60 秒 */
    fun shouldRestart(lastCrashAtMs: Long, nowMs: Long): Boolean =
        lastCrashAtMs <= 0L || nowMs - lastCrashAtMs >= MIN_RESTART_INTERVAL_MS

    /** 异常摘要：类名 + 消息 + 前 6 行堆栈（限长，避免把日志撑爆） */
    fun describe(throwable: Throwable): String {
        val head = throwable.javaClass.name + ": " + (throwable.message ?: "(无消息)")
        val stack = throwable.stackTrace.take(6).joinToString("\n") { "  at $it" }
        return (head + "\n" + stack).take(MAX_REASON_CHARS)
    }

    /** 下次进入桌面时显示的提示文案（纯函数） */
    fun noticeText(crashAtMs: Long): String {
        val t = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(crashAtMs))
        return "上次运行在 $t 意外退出，已记录日志。点这里查看 ›"
    }

    /**
     * 安装全局未捕获异常处理器（由 Application.onCreate 调用）。
     * 刻意不调用系统默认 handler：默认 handler 会弹出「应用已停止运行」并直接杀掉进程，
     * 对默认桌面而言就是老人面对黑屏/系统临时桌面；这里自己负责落盘日志、拉起桌面并结束进程。
     */
    @android.annotation.SuppressLint("DefaultUncaughtExceptionDelegation")
    fun install(context: Context) {
        val app = context.applicationContext
        Thread.setDefaultUncaughtExceptionHandler { _, error ->
            handleCrash(app, error)
        }
    }

    /** 读取并清除待提示标记；没有记录返回 null（读取失败也当作没有，不影响桌面启动） */
    fun consumePendingNotice(context: Context): String? {
        val f = noticeFile(context)
        return try {
            if (!f.exists()) return null
            val at = f.readText(Charsets.UTF_8).lineSequence().firstOrNull()?.trim()?.toLongOrNull()
            f.delete()
            noticeText(if (at != null && at > 0L) at else System.currentTimeMillis())
        } catch (_: Throwable) {
            try { f.delete() } catch (_: Throwable) {}
            null
        }
    }

    @Synchronized
    private fun handleCrash(app: Context, error: Throwable) {
        val now = System.currentTimeMillis()
        try {
            val lastAt = lastCrashAt(app)
            val reason = describe(error)
            // 先把关键标记落盘（commit 同步写），再写日志与提示文件
            crashPrefs(app).edit(commit = true) { putLong(KEY_LAST_CRASH_AT, now) }
            writeNotice(app, now, reason)
            ElderLog.log(app, TAG, "未捕获异常（thread=${Thread.currentThread().name}）\n$reason")
            // 方便开发时看 logcat；不调用系统默认处理器，避免弹出「应用已停止运行」
            error.printStackTrace()
            if (shouldRestart(lastAt, now)) scheduleRestart(app)
        } catch (_: Throwable) {
            try { scheduleRestart(app) } catch (_: Throwable) {}
        } finally {
            try { Process.killProcess(Process.myPid()) } catch (_: Throwable) {}
            kotlin.system.exitProcess(10)
        }
    }

    private fun lastCrashAt(context: Context): Long =
        try { crashPrefs(context).getLong(KEY_LAST_CRASH_AT, 0L) } catch (_: Throwable) { 0L }

    private fun crashPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun noticeFile(context: Context): File =
        File(context.applicationContext.filesDir, NOTICE_FILE)

    private fun writeNotice(context: Context, atMs: Long, reason: String) {
        try {
            val f = noticeFile(context)
            f.parentFile?.mkdirs()
            f.writeText("$atMs\n$reason", Charsets.UTF_8)
        } catch (_: Throwable) {}
    }

    private fun scheduleRestart(context: Context) {
        val app = context.applicationContext
        val launch = Intent(app, ElderHomeActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        val pi = PendingIntent.getActivity(
            app, 7101, launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val am = app.getSystemService(AlarmManager::class.java)
        if (am != null) {
            // 用普通 set（非精确闹钟，免特殊权限）：延迟不到 1 秒，系统一般会准时拉起
            am.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + RESTART_DELAY_MS, pi)
        } else {
            try { app.startActivity(launch) } catch (_: Throwable) {}
        }
    }
}
