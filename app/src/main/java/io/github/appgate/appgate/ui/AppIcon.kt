package io.github.appgate.appgate.ui

import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 应用图标：从 PackageManager 读取并按包名缓存。
 * 冻结/解冻只改 enabled 状态，图标仍在，所以这里能稳定取到。
 * 取不到时给一个占位块，不显示成空白。
 */
@Composable
fun AppIcon(
    packageName: String,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
) {
    val context = LocalContext.current
    val icon = remember(packageName) { appIcon(context, packageName) }
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            modifier = modifier.size(size).clip(RoundedCornerShape(7.dp)),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFFE0E0E0)),
        )
    }
}

/** 进程内缓存，避免每次重组都去 binder 取图标 */
private val iconCache = mutableMapOf<String, ImageBitmap?>()

private fun appIcon(
    context: android.content.Context,
    packageName: String,
): ImageBitmap? {
    if (iconCache.containsKey(packageName)) return iconCache[packageName]
    val bitmap = try {
        val drawable = context.packageManager.getApplicationIcon(packageName)
        when (drawable) {
            is BitmapDrawable -> drawable.bitmap?.asImageBitmap()
            else -> {
                val w = drawable.intrinsicWidth.coerceAtLeast(1)
                val h = drawable.intrinsicHeight.coerceAtLeast(1)
                val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, w, h)
                drawable.draw(canvas)
                bmp.asImageBitmap()
            }
        }
    } catch (_: Exception) { null }
    iconCache[packageName] = bitmap
    return bitmap
}
