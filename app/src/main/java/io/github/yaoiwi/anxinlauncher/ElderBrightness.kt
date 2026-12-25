package io.github.yaoiwi.anxinlauncher

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri
import kotlin.math.roundToInt

/**
 * v0.12.0：屏幕亮度快捷调档磁贴（参考老人桌面的亮度循环切档）。
 * 点一下按 25% → 50% → 75% → 100% 循环；需要系统「修改系统设置」权限，首次点击会引导去开启。
 * 不常驻、不后台监听，只在点磁贴时写一次系统亮度（顺便关掉自动亮度，确保调了立刻生效）。
 */
object ElderBrightness {
    val TIERS: List<Float> = listOf(0.25f, 0.50f, 0.75f, 1.0f)

    /** 下一档亮度：比当前大的第一档，没有就回到第一档（纯函数） */
    fun next(current: Float?): Float {
        val cur = current ?: 0f
        return TIERS.firstOrNull { it > cur + 0.02f } ?: TIERS.first()
    }

    fun percent(value: Float): Int = (value * 100f).roundToInt().coerceIn(0, 100)

    fun label(value: Float): String = "${percent(value)}%"

    /** 把 0–255 的亮度值转成 0..1（纯函数） */
    fun normalize(raw: Int): Float = (raw.coerceIn(0, 255) / 255f)

    fun canWrite(context: Context): Boolean =
        try { Settings.System.canWrite(context) } catch (_: Throwable) { false }

    fun current(context: Context): Float? {
        return try {
            val raw = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, -1)
            if (raw in 0..255) normalize(raw) else null
        } catch (_: Throwable) { null }
    }

    /** 切到下一档并写入系统；返回新亮度（0..1），失败返回 null */
    fun toggle(context: Context): Float? {
        if (!canWrite(context)) return null
        val next = next(current(context))
        val raw = (next * 255f).roundToInt().coerceIn(1, 255)
        return try {
            val cr = context.contentResolver
            // 关掉自动亮度，否则写进去的亮度可能不生效
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, raw)
            next
        } catch (_: Throwable) { null }
    }

    fun openSettings(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                    .setData("package:${context.packageName}".toUri())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Throwable) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Throwable) {}
        }
    }
}
