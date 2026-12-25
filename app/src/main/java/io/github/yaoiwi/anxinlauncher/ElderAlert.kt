package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * v0.13.0：提醒「听得到」加固——纯逻辑部分（JVM 单测可直接跑）。
 * 老人常把媒体音量调到 0（TTS 播报走媒体通道），或者把手机放在桌上感觉不到短震；
 * 提醒全屏 / 找手机页弹出时把媒体音量临时提到至少 70%，并在响铃期间持续震动到老人确认。
 */
object ElderAlertLogic {
    /** 目标音量约 70%：够响但不至于突然把老人吓到 */
    const val BOOST_PERCENT = 70
    const val VIBRATE_ON_MS = 600L
    const val VIBRATE_OFF_MS = 800L

    /** 计算临时提升后的媒体音量：不高于当前值（只升不降），最大值非正时保持当前值 */
    fun targetVolume(max: Int, current: Int, percent: Int = BOOST_PERCENT): Int {
        if (max <= 0) return current.coerceAtLeast(0)
        val want = (max * percent.coerceIn(1, 100) + 99) / 100
        return maxOf(current, want)
    }

    /** 结束时是否该恢复原音量：只有当前值仍等于我们临时设的值才恢复（用户手动调过就不覆盖） */
    fun shouldRestore(current: Int, boostedTo: Int): Boolean =
        boostedTo >= 0 && current == boostedTo

    /** 循环震动波形：[先停 0ms, 震 600ms, 停 800ms]（timings 第 0 项为开始前的停顿，repeat=0 循环） */
    fun vibrationPattern(): LongArray = longArrayOf(0L, VIBRATE_ON_MS, VIBRATE_OFF_MS)
}

/**
 * 临时提升媒体音量（STREAM_MUSIC）。需要 MODIFY_AUDIO_SETTINGS（普通权限，安装即授予）。
 * 用引用计数：吃药、日程、找手机几个全屏页可能叠在一起，全部结束后才恢复原值。
 * 任何一步失败都静默跳过，不能因为音量调节失败影响提醒本身。
 */
object ElderAlertBoost {
    private var activeCount = 0
    private var savedVolume = -1
    private var boostedTo = -1

    @Synchronized
    fun begin(context: Context) {
        activeCount++
        if (boostedTo >= 0) return
        try {
            val am = context.applicationContext.getSystemService(AudioManager::class.java) ?: return
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val want = ElderAlertLogic.targetVolume(max, current)
            if (want > current) {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, want, 0)
                savedVolume = current
                boostedTo = want
            }
        } catch (_: Throwable) { /* 勿扰 / 厂商策略限制时继续提醒 */ }
    }

    @Synchronized
    fun end(context: Context) {
        if (activeCount > 0) activeCount--
        if (activeCount > 0) return
        val to = boostedTo
        val saved = savedVolume
        boostedTo = -1
        savedVolume = -1
        if (to < 0 || saved < 0) return
        try {
            val am = context.applicationContext.getSystemService(AudioManager::class.java) ?: return
            val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (ElderAlertLogic.shouldRestore(current, to)) {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, saved, 0)
            }
        } catch (_: Throwable) {}
    }
}

/**
 * 提醒期间持续循环震动，直到全屏提醒页关闭（已服用 / 知道了 / 停止响铃）。
 * 需要 VIBRATE 权限（普通权限，安装即授予）。
 */
object ElderAlertVibrator {
    /** 引用计数：吃药页和找手机页可能同时响，最后一个关闭时才真正停止震动 */
    private var activeCount = 0

    @Synchronized
    fun start(context: Context) {
        activeCount++
        if (activeCount > 1) return
        try {
            val v = vibrator(context) ?: return
            if (!v.hasVibrator()) return
            val pattern = ElderAlertLogic.vibrationPattern()
            v.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } catch (_: Throwable) {}
    }

    @Synchronized
    fun stop(context: Context) {
        if (activeCount > 0) activeCount--
        if (activeCount > 0) return
        try { vibrator(context)?.cancel() } catch (_: Throwable) {}
    }

    private fun vibrator(context: Context): Vibrator? {
        val app = context.applicationContext
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
