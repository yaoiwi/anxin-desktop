package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import io.github.yaoiwi.anxinlauncher.ElderGuard

/**
 * v0.14.0：Windows 开始屏幕风格的细线条单色图标（白色描边、无底色圆框）。
 * 纯 Canvas 绘制，不引入新依赖；所有图形画在 24×24 虚拟坐标系内。
 */
@Composable
internal fun StartTileGlyph(tileKey: String, size: Dp, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / 24f
        val stroke = Stroke(width = 1.9f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        withTransform({
            scale(unit, unit, pivot = Offset.Zero)
        }) {
            drawGlyph(tileKey, tint, stroke, unit)
        }
    }
}

private fun DrawScope.drawGlyph(key: String, tint: Color, stroke: Stroke, unit: Float) {
    val s = stroke.width
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(tint, Offset(x1, y1), Offset(x2, y2), strokeWidth = s, cap = StrokeCap.Round)

    fun circle(cx: Float, cy: Float, r: Float) =
        drawCircle(tint, radius = r, center = Offset(cx, cy), style = stroke)

    fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float) =
        drawRoundRect(
            color = tint,
            topLeft = Offset(x, y),
            size = Size(w, h),
            cornerRadius = CornerRadius(r, r),
            style = stroke,
        )

    when {
        // 微信 / 微信通话：两个对话气泡
        key == "com.tencent.mm" || ElderGuard.isWeChatKey(key) || ElderGuard.wxPersonTarget(key) != null -> {
            rrect(2.5f, 3.5f, 14f, 11f, 3f)
            drawLine(tint, Offset(6f, 14.5f), Offset(5f, 18.5f), s, cap = StrokeCap.Round)
            drawLine(tint, Offset(5f, 18.5f), Offset(10f, 14.5f), s, cap = StrokeCap.Round)
            rrect(11f, 10.5f, 10.5f, 9f, 2.5f)
            drawCircle(tint, radius = 0.9f, center = Offset(7f, 9f))
            drawCircle(tint, radius = 0.9f, center = Offset(12f, 9f))
        }

        key == ElderGuard.ACTION_DIAL ||
            key == ElderGuard.ACTION_MISSED ||
            ElderGuard.callPersonPhone(key) != null -> {
            val p = phonePath()
            drawPath(p, tint, style = stroke)
        }

        key == ElderGuard.ACTION_DIALPAD -> {
            for (row in 0..2) for (col in 0..2) {
                drawCircle(tint, radius = 1.65f, center = Offset(5.5f + col * 6.5f, 5.5f + row * 6.5f))
            }
        }

        key == ElderGuard.ACTION_SMS -> {
            rrect(3f, 5f, 18f, 14f, 2.5f)
            drawPath(Path().apply {
                moveTo(3.5f, 6f); lineTo(12f, 13f); lineTo(20.5f, 6f)
            }, tint, style = stroke)
        }

        key == ElderGuard.ACTION_CONTACT_PICK -> {
            circle(10f, 7.5f, 3.5f)
            drawPath(Path().apply {
                moveTo(3.5f, 20f); cubicTo(3.5f, 14.5f, 16.5f, 14.5f, 16.5f, 20f)
            }, tint, style = stroke)
            line(19.5f, 13.5f, 19.5f, 19.5f)
            line(16.5f, 16.5f, 22.5f, 16.5f)
        }

        key == ElderGuard.ACTION_FAMILY -> {
            circle(9f, 7.5f, 3.4f)
            drawPath(Path().apply {
                moveTo(2.8f, 19.8f); cubicTo(2.8f, 14.2f, 15.2f, 14.2f, 15.2f, 19.8f)
            }, tint, style = stroke)
            circle(17.2f, 8.8f, 2.4f)
            drawPath(Path().apply {
                moveTo(15.8f, 14.8f); cubicTo(19.5f, 14.4f, 21.5f, 16.6f, 21.5f, 19.5f)
            }, tint, style = stroke)
        }

        key == ElderGuard.ACTION_TODAY -> {
            drawPath(Path().apply {
                moveTo(18f, 8f)
                cubicTo(18f, 4.7f, 15.3f, 2f, 12f, 2f)
                cubicTo(8.7f, 2f, 6f, 4.7f, 6f, 8f)
                cubicTo(6f, 15f, 3f, 17f, 3f, 17f)
                lineTo(21f, 17f)
                cubicTo(21f, 17f, 18f, 15f, 18f, 8f)
            }, tint, style = stroke)
            drawPath(Path().apply {
                moveTo(13.7f, 20.5f)
                cubicTo(13f, 21.8f, 11f, 21.8f, 10.3f, 20.5f)
            }, tint, style = stroke)
        }

        key == ElderGuard.ACTION_TORCH -> {
            drawPath(Path().apply {
                moveTo(7f, 3f); lineTo(17f, 3f); lineTo(14.5f, 7.5f)
                lineTo(14.5f, 20f); lineTo(9.5f, 20f); lineTo(9.5f, 7.5f); close()
            }, tint, style = stroke)
            line(12f, 10f, 12f, 12f)
        }

        key == ElderGuard.ACTION_BRIGHTNESS -> {
            circle(12f, 12f, 4.2f)
            line(12f, 2f, 12f, 4.5f); line(12f, 19.5f, 12f, 22f)
            line(2f, 12f, 4.5f, 12f); line(19.5f, 12f, 22f, 12f)
            line(4.9f, 4.9f, 6.7f, 6.7f); line(17.3f, 17.3f, 19.1f, 19.1f)
            line(4.9f, 19.1f, 6.7f, 17.3f); line(17.3f, 6.7f, 19.1f, 4.9f)
        }

        key == ElderGuard.ACTION_NIGHT -> {
            drawPath(Path().apply {
                moveTo(20.5f, 13.2f)
                cubicTo(19.4f, 18.4f, 14.4f, 21.4f, 9.4f, 20f)
                cubicTo(4.3f, 18.6f, 1.8f, 13.4f, 3.4f, 8.5f)
                cubicTo(4.8f, 4.6f, 8.7f, 2.4f, 12.6f, 2.8f)
                cubicTo(10.2f, 5.2f, 9.8f, 8.9f, 11.9f, 11.5f)
                cubicTo(13.9f, 13.9f, 17.6f, 14.4f, 20.5f, 13.2f)
                close()
            }, tint, style = stroke)
        }

        key == ElderGuard.ACTION_INFO -> {
            rrect(3f, 4f, 18f, 16f, 2.5f)
            line(7f, 9f, 13f, 9f)
            line(12f, 12f, 12f, 17f)
            line(9.5f, 14.5f, 14.5f, 14.5f)
        }

        key == ElderGuard.ACTION_CAMERA -> {
            rrect(2.5f, 6.5f, 19f, 14f, 2.5f)
            drawPath(Path().apply {
                moveTo(8f, 6.5f); lineTo(9.2f, 4f); lineTo(14.8f, 4f); lineTo(16f, 6.5f)
            }, tint, style = stroke)
            circle(12f, 13.2f, 4f)
        }

        key == ElderGuard.ACTION_WX_RECEIVE_QR || key == ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> {
            rrect(3f, 3f, 18f, 18f, 2.5f)
            line(8f, 7.5f, 12f, 12f); line(16f, 7.5f, 12f, 12f)
            line(12f, 12f, 12f, 17.5f)
            line(8.5f, 12f, 15.5f, 12f); line(8.5f, 14.8f, 15.5f, 14.8f)
        }

        key == ElderGuard.ACTION_WX_SCAN || key == ElderGuard.ACTION_ALIPAY_SCAN -> {
            // 四角取景框 + 中间扫描线
            drawPath(Path().apply {
                moveTo(8f, 3f); lineTo(4f, 3f); lineTo(4f, 7f)
                moveTo(16f, 3f); lineTo(20f, 3f); lineTo(20f, 7f)
                moveTo(8f, 21f); lineTo(4f, 21f); lineTo(4f, 17f)
                moveTo(16f, 21f); lineTo(20f, 21f); lineTo(20f, 17f)
            }, tint, style = stroke)
            line(3f, 12f, 21f, 12f)
        }

        // 支付宝：圆角方框里的 ¥
        key == "com.eg.android.AlipayGphone" -> {
            rrect(3f, 3f, 18f, 18f, 3.5f)
            line(8f, 6.5f, 12f, 11f); line(16f, 6.5f, 12f, 11f)
            line(12f, 11f, 12f, 17.5f)
            line(8.5f, 11f, 15.5f, 11f); line(8.5f, 13.8f, 15.5f, 13.8f)
        }

        else -> {
            // 兜底：星形/圆角方框 + 中心点
            rrect(4f, 4f, 16f, 16f, 3f)
            drawCircle(tint, radius = 2.2f, center = Offset(12f, 12f))
        }
    }
}

private fun phonePath(): Path = Path().apply {
    moveTo(22f, 16.92f)
    lineTo(22f, 19.92f)
    cubicTo(22f, 21.03f, 21.1f, 21.95f, 20f, 21.92f)
    cubicTo(10.3f, 21.38f, 2.62f, 13.7f, 2.08f, 4.0f)
    cubicTo(2.05f, 2.9f, 2.97f, 2f, 4.08f, 2f)
    lineTo(7.08f, 2f)
    cubicTo(8.1f, 2f, 8.98f, 2.78f, 9.08f, 3.8f)
    cubicTo(9.2f, 4.7f, 9.38f, 5.58f, 9.63f, 6.45f)
    cubicTo(9.8f, 7.05f, 9.62f, 7.7f, 9.15f, 8.17f)
    lineTo(7.88f, 9.44f)
    cubicTo(9.35f, 12.3f, 11.7f, 14.65f, 14.56f, 16.12f)
    lineTo(15.83f, 14.85f)
    cubicTo(16.3f, 14.38f, 16.95f, 14.2f, 17.55f, 14.37f)
    cubicTo(18.42f, 14.62f, 19.3f, 14.8f, 20.2f, 14.92f)
    cubicTo(21.22f, 15.02f, 22f, 15.9f, 22f, 16.92f)
    close()
}
