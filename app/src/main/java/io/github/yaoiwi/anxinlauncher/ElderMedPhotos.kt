package io.github.yaoiwi.anxinlauncher

import androidx.core.graphics.scale

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

/**
 * 药盒照片（v0.4.1）：每种药可选配一张照片，提醒页上直接显示
 * 「照着这个药盒拿药」（参考 Senioren Launcher 的带照片吃药提醒）。
 * 存应用私有目录 files/med_photos 下，最大 256px，不联网、不外传。
 */
object ElderMedPhotos {
    private const val DIR = "med_photos"
    private const val MAX_PX = 256

    fun file(context: Context, name: String): File? {
        if (name.isBlank()) return null
        val f = File(File(context.filesDir, DIR), name)
        return f.takeIf { it.isFile && it.length() > 0L }
    }

    /** 把选择器返回的照片 URI 复制成本地 PNG；失败返回 null（界面用「药」字占位） */
    fun importFromUri(context: Context, medId: String, uri: Uri): String? {
        return try {
            val src = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: return null
            if (src.width <= 0 || src.height <= 0) {
                src.recycle()
                return null
            }
            val scaled = scaleDown(src, MAX_PX)
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val name = "pill_$medId.png"
            File(dir, name).outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (scaled !== src) scaled.recycle()
            src.recycle()
            name
        } catch (_: Throwable) { null }
    }

    fun delete(context: Context, name: String) {
        if (name.isNotBlank()) File(File(context.filesDir, DIR), name).delete()
    }

    private fun scaleDown(src: Bitmap, max: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= max && h <= max) return src
        val ratio = max.toFloat() / maxOf(w, h)
        return src.scale(
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }
}
