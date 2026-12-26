package io.github.yaoiwi.anxinlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import io.github.yaoiwi.anxinlauncher.ElderAppTileIcons
import io.github.yaoiwi.anxinlauncher.ElderGuard
import io.github.yaoiwi.anxinlauncher.ElderLawnicons
import io.github.yaoiwi.anxinlauncher.ElderOfficialLogos
import top.yukonga.miuix.kmp.basic.Text

/**
 * v0.14.1：Windows 开始屏幕风格细线单色图标（无底色圆框，干净利落）。
 * 修复 v0.14.0 笔宽被乘两次（unit 先乘进 Stroke.width，又经 scale(unit) 再乘一次）导致糊成白色实心块的问题：
 * 这里所有图形与线宽统一使用 24×24 虚拟坐标，最后只做一次 scale(unit, unit) 缩放。
 * 重叠轮廓（双人、双气泡）先用底色 bg 填充再描边，交界处干净利落。
 */
@Composable
internal fun StartTileGlyph(
    tileKey: String,
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
    bg: Color = Color.Transparent,
) {
    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / 24f
        withTransform({
            scale(unit, unit, pivot = Offset.Zero)
        }) {
            drawGlyph(tileKey, tint, bg)
        }
    }
}

/**
 * v0.15.23：官方实体标志路径缓存（key 为 "@logo/<name>" 的 name 部分）。
 * 官方矢量占满 24×24 画布，统一缩放 0.80 居中绘制，视觉大小与线条图形一致；
 * 解析失败时返回 null（该磁贴降级为空白图形，绝不抛异常影响桌面）。
 */
private val officialLogoCache = java.util.concurrent.ConcurrentHashMap<String, Path?>()

private fun parseOfficialLogo(name: String): Path? = officialLogoCache.getOrPut(name) {
    runCatching {
        val raw = ElderOfficialLogos.PATHS[name] ?: return@runCatching null
        val p = PathParser().parsePathString(raw).toPath()
        val m = Matrix()
        val s = 0.80f
        m.values[0] = s
        m.values[5] = s
        m.values[12] = 12f - 12f * s
        m.values[13] = 12f - 12f * s
        p.transform(m)
        p
    }.getOrNull()
}

/**
 * v0.15.24：Lawnicons 白色线条图标缓存（key 为 "@lawn/<name>" 的 name 部分）。
 * 每条路径保留原 SVG 的描边宽度（24×24 虚拟坐标），解析失败返回 null 降级为空白图形。
 */
private val lawnIconCache = java.util.concurrent.ConcurrentHashMap<String, List<Pair<Path, Float>>?>()

private fun parseLawnIcon(name: String): List<Pair<Path, Float>>? = lawnIconCache.getOrPut(name) {
    runCatching {
        val specs = ElderLawnicons.ICONS[name] ?: return@runCatching null
        specs.map { sp ->
            PathParser().parsePathString(sp.d).toPath() to sp.width
        }
    }.getOrNull()
}

private fun DrawScope.drawGlyph(rawKey: String, tint: Color, bg: Color) {
    // v0.15.28：恢复原始线宽——Lawnicons 路径逐条保留原 SVG 描边宽度，
    // 手绘语义图形恢复主线 1.85 / 细线 1.6（仅打电话/发短信/联系人/拍照用图标包）
    val key = ElderLawnicons.forSystemAction(rawKey) ?: rawKey
    val stroke = Stroke(width = 1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val fine = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(tint, Offset(x1, y1), Offset(x2, y2), strokeWidth = stroke.width, cap = StrokeCap.Round)

    fun circle(cx: Float, cy: Float, r: Float) =
        drawCircle(tint, radius = r, center = Offset(cx, cy), style = stroke)

    fun dot(cx: Float, cy: Float, r: Float = 1.15f) =
        drawCircle(tint, radius = r, center = Offset(cx, cy))

    fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, style: androidx.compose.ui.graphics.drawscope.DrawStyle? = stroke, fill: Color? = null) {
        if (fill != null) {
            drawRoundRect(fill, topLeft = Offset(x, y), size = Size(w, h), cornerRadius = CornerRadius(r, r))
        }
        if (style != null) {
            drawRoundRect(tint, topLeft = Offset(x, y), size = Size(w, h), cornerRadius = CornerRadius(r, r), style = style)
        }
    }

    when {
        // v0.15.24：Lawnicons 统一白色线条图形（官方品牌色磁贴底 + 下方文字）
        key.startsWith("@lawn/") -> {
            parseLawnIcon(key.removePrefix("@lawn/"))?.forEach { (p, w) ->
                drawPath(p, tint, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        // v0.15.23：官方实体标志（保留兼容），微信/QQ/支付宝/淘宝/B站/知乎/小红书/抖音/快手/网易云
        key.startsWith("@logo/") -> {
            parseOfficialLogo(key.removePrefix("@logo/"))?.let { drawPath(it, tint) }
        }

        // 微信双气泡（v0.15.12 美化）：经典右上后泡 + 左下前泡自然叠压，闭合小尾巴 + 四个对称圆眼；
        // 后泡与前泡都用底色填充后再描边，交界处干净不穿插（仅 Windows 磁贴主题使用 StartTileGlyph）
        key == "@mark/wx" || key == ElderGuard.ACTION_WX_CALL || key == ElderGuard.ACTION_WX_VOICE ||
            key == ElderGuard.ACTION_WX_VIDEO || ElderGuard.wxPersonTarget(key) != null ||
            ElderGuard.isLegacyWxTile(key) -> {
            val backBubble = Path().apply {
                moveTo(10.4f, 7.8f)
                cubicTo(10.4f, 5.0f, 12.8f, 3.4f, 15.8f, 3.4f)
                cubicTo(18.8f, 3.4f, 21.2f, 5.0f, 21.2f, 7.8f)
                cubicTo(21.2f, 9.9f, 19.9f, 11.3f, 18.3f, 11.9f)
                lineTo(20.0f, 13.7f)
                lineTo(17.0f, 12.3f)
                cubicTo(16.6f, 12.3f, 16.2f, 12.3f, 15.8f, 12.3f)
                cubicTo(12.8f, 12.3f, 10.4f, 10.6f, 10.4f, 7.8f)
                close()
            }
            drawPath(backBubble, bg)
            drawPath(backBubble, tint, style = stroke)

            val frontBubble = Path().apply {
                moveTo(3.0f, 15.4f)
                cubicTo(3.0f, 12.0f, 5.9f, 9.8f, 9.4f, 9.8f)
                cubicTo(12.9f, 9.8f, 15.8f, 12.0f, 15.8f, 15.4f)
                cubicTo(15.8f, 18.8f, 12.9f, 20.8f, 9.4f, 20.8f)
                cubicTo(8.2f, 20.8f, 7.0f, 20.6f, 6.0f, 20.1f)
                lineTo(3.3f, 21.3f)
                lineTo(4.2f, 18.7f)
                cubicTo(3.4f, 17.7f, 3.0f, 16.6f, 3.0f, 15.4f)
                close()
            }
            drawPath(frontBubble, bg)
            drawPath(frontBubble, tint, style = stroke)

            // 后泡两眼、前泡两眼（中心对称分布）
            dot(13.7f, 7.2f, 1.0f)
            dot(17.9f, 7.2f, 1.0f)
            dot(7.3f, 14.8f, 1.1f)
            dot(11.5f, 14.8f, 1.1f)
        }

        key == ElderGuard.ACTION_DIAL || ElderGuard.callPersonPhone(key) != null -> {
            drawPath(phonePath(), tint, style = stroke)
        }

        key == ElderGuard.ACTION_MISSED -> {
            // 听筒 + 右上角回拨小箭头
            drawPath(phonePath(), tint, style = stroke)
            drawPath(Path().apply {
                moveTo(13.5f, 3.5f); lineTo(20.5f, 3.5f); lineTo(20.5f, 10.5f)
                moveTo(20f, 4f); lineTo(14.5f, 9.5f)
            }, tint, style = fine)
        }

        key == ElderGuard.ACTION_DIALPAD -> {
            for (row in 0..2) for (col in 0..2) {
                dot(5.5f + col * 6.5f, 5.2f + row * 6.8f, 1.65f)
            }
            // 底部拨号长条点
            drawRoundRect(tint, Offset(8.8f, 20.4f), Size(6.4f, 2.2f), CornerRadius(1.1f, 1.1f))
        }

        key == ElderGuard.ACTION_SMS -> {
            rrect(2.8f, 5f, 18.4f, 14f, 2.4f)
            drawPath(Path().apply {
                moveTo(4f, 6.6f); lineTo(12f, 12.8f); lineTo(20f, 6.6f)
            }, tint, style = stroke)
        }

        key == ElderGuard.ACTION_CONTACT_PICK -> {
            circle(9.2f, 7.6f, 3.3f)
            drawPath(Path().apply {
                moveTo(3.2f, 20.2f); cubicTo(3.2f, 14.8f, 15.2f, 14.8f, 15.2f, 20.2f)
            }, tint, style = stroke)
            line(19.4f, 12.8f, 19.4f, 19.6f)
            line(16f, 16.2f, 22.4f, 16.2f)
        }

        key == ElderGuard.ACTION_FAMILY -> {
            // 后面的人先画，前面的人用底色填充遮罩，轮廓清晰不打架
            circle(16.8f, 8.2f, 2.5f)
            drawPath(Path().apply {
                moveTo(15f, 13f); cubicTo(19.2f, 12.4f, 21.4f, 15.2f, 21.4f, 19.2f)
            }, tint, style = stroke)
            val head = Path().apply { addOval(androidx.compose.ui.geometry.Rect(5.2f, 3.4f, 13.2f, 11.4f)) }
            drawPath(head, bg)
            drawPath(head, tint, style = stroke)
            val body = Path().apply {
                moveTo(2.6f, 20.4f)
                cubicTo(2.6f, 14.6f, 15.8f, 14.6f, 15.8f, 20.4f)
                close()
            }
            drawPath(body, bg)
            drawPath(body, tint, style = stroke)
        }

        key == ElderGuard.ACTION_TODAY -> {
            drawPath(Path().apply {
                moveTo(18f, 8.5f)
                cubicTo(18f, 4.9f, 15.3f, 2.6f, 12f, 2.6f)
                cubicTo(8.7f, 2.6f, 6f, 4.9f, 6f, 8.5f)
                cubicTo(6f, 14.8f, 3.4f, 16.8f, 3.4f, 16.8f)
                lineTo(20.6f, 16.8f)
                cubicTo(20.6f, 16.8f, 18f, 14.8f, 18f, 8.5f)
                close()
            }, tint, style = stroke)
            drawPath(Path().apply {
                moveTo(13.8f, 19.8f); cubicTo(13.1f, 21.3f, 10.9f, 21.3f, 10.2f, 19.8f)
            }, tint, style = stroke)
        }

        key == ElderGuard.ACTION_TORCH -> {
            drawPath(Path().apply {
                moveTo(7.2f, 3.2f); lineTo(16.8f, 3.2f); lineTo(14.6f, 8f)
                lineTo(14.6f, 20.8f); lineTo(9.4f, 20.8f); lineTo(9.4f, 8f); close()
            }, tint, style = stroke)
            line(7.5f, 8f, 16.5f, 8f)
            line(12f, 11f, 12f, 13.2f)
        }

        key == ElderGuard.ACTION_BRIGHTNESS -> {
            circle(12f, 12f, 4.1f)
            line(12f, 2f, 12f, 4.5f); line(12f, 19.5f, 12f, 22f)
            line(2f, 12f, 4.5f, 12f); line(19.5f, 12f, 22f, 12f)
            line(4.9f, 4.9f, 6.7f, 6.7f); line(17.3f, 17.3f, 19.1f, 19.1f)
            line(4.9f, 19.1f, 6.7f, 17.3f); line(17.3f, 6.7f, 19.1f, 4.9f)
        }

        key == ElderGuard.ACTION_NIGHT -> {
            drawPath(Path().apply {
                moveTo(20.2f, 14f)
                cubicTo(18.9f, 19f, 14.2f, 21.7f, 9.3f, 20.3f)
                cubicTo(4.3f, 18.9f, 2f, 13.8f, 3.5f, 9f)
                cubicTo(4.8f, 5.1f, 8.3f, 3f, 12f, 3.2f)
                cubicTo(9.7f, 5.6f, 9.3f, 9.3f, 11.4f, 12f)
                cubicTo(13.5f, 14.6f, 17.3f, 15f, 20.2f, 14f)
                close()
            }, tint, style = stroke)
        }

        key == ElderGuard.ACTION_INFO -> {
            rrect(2.8f, 4.2f, 18.4f, 15.6f, 2.4f)
            circle(8f, 10f, 1.9f)
            drawPath(Path().apply {
                moveTo(5f, 16.4f); cubicTo(5f, 13.6f, 11f, 13.6f, 11f, 16.4f)
            }, tint, style = fine)
            line(13.5f, 9.4f, 18f, 9.4f)
            line(13.5f, 12.4f, 18f, 12.4f)
            line(13.5f, 15.4f, 16.4f, 15.4f)
        }

        key == ElderGuard.ACTION_CAMERA -> {
            rrect(2.6f, 6.6f, 18.8f, 13.4f, 2.6f)
            drawPath(Path().apply {
                moveTo(8f, 6.6f); lineTo(9.3f, 3.8f); lineTo(14.7f, 3.8f); lineTo(16f, 6.6f)
            }, tint, style = stroke)
            circle(12f, 13.1f, 3.9f)
        }

        // 收款码：标准二维码定位框（左上、右上、左下）+ 右下码点，一眼认出是收款二维码
        key == ElderGuard.ACTION_WX_RECEIVE_QR || key == ElderGuard.ACTION_ALIPAY_RECEIVE_QR -> {
            rrect(3f, 3f, 6.4f, 6.4f, 1.1f, style = fine)
            rrect(4.9f, 4.9f, 2.6f, 2.6f, 0.5f, style = null, fill = tint)
            rrect(14.6f, 3f, 6.4f, 6.4f, 1.1f, style = fine)
            rrect(16.5f, 4.9f, 2.6f, 2.6f, 0.5f, style = null, fill = tint)
            rrect(3f, 14.6f, 6.4f, 6.4f, 1.1f, style = fine)
            rrect(4.9f, 16.5f, 2.6f, 2.6f, 0.5f, style = null, fill = tint)
            rrect(14.6f, 14.6f, 2.6f, 2.6f, 0.4f, style = null, fill = tint)
            rrect(18.4f, 14.6f, 2.6f, 2.6f, 0.4f, style = null, fill = tint)
            rrect(14.6f, 18.4f, 2.6f, 2.6f, 0.4f, style = null, fill = tint)
            rrect(18.4f, 18.4f, 2.6f, 2.6f, 0.4f, style = null, fill = tint)
        }

        // 扫一扫：四角取景括号 + 中央扫描横线（干净细线，不和收款码混淆）
        key == ElderGuard.ACTION_WX_SCAN || key == ElderGuard.ACTION_ALIPAY_SCAN -> {
            drawPath(Path().apply {
                moveTo(8.2f, 3.4f); lineTo(4.6f, 3.4f); lineTo(4.6f, 7f)
                moveTo(15.8f, 3.4f); lineTo(19.4f, 3.4f); lineTo(19.4f, 7f)
                moveTo(8.2f, 20.6f); lineTo(4.6f, 20.6f); lineTo(4.6f, 17f)
                moveTo(15.8f, 20.6f); lineTo(19.4f, 20.6f); lineTo(19.4f, 17f)
            }, tint, style = stroke)
            line(3.2f, 12f, 20.8f, 12f)
        }

        // 付款码：圆角码牌内画条形码竖线，区别于收款码方块和扫一扫取景框
        key == ElderGuard.ACTION_WX_PAY || key == ElderGuard.ACTION_ALIPAY_PAY -> {
            rrect(3.2f, 5.2f, 17.6f, 13.6f, 2.4f, style = fine)
            line(7.2f, 8.4f, 7.2f, 15.6f)
            line(10.2f, 8.4f, 10.2f, 15.6f)
            line(13.4f, 8.4f, 13.4f, 15.6f)
            line(16.8f, 8.4f, 16.8f, 15.6f)
        }

        // v0.15.8：常见应用统一线条图标（与「拍照」同 24×24 网格、同线宽）
        key == "@mark/note" -> {
            drawOval(tint, Offset(5.3f, 15.4f), Size(5.4f, 4.3f), style = stroke)
            drawPath(Path().apply {
                moveTo(10.7f, 17.6f)
                lineTo(10.7f, 4.2f)
                cubicTo(12.4f, 7.6f, 15.2f, 8.6f, 18f, 7.8f)
                cubicTo(17.6f, 10.2f, 15.5f, 11.8f, 12.8f, 11.4f)
            }, tint, style = stroke)
        }

        // v0.15.14：新增通用图形（定位针 / 播放键 / 麦克风 / 心形 / 地球 / 纸飞机），
        // 供百度地图、腾讯地图、快手爱奇艺优酷腾讯视频、全民K歌、华为运动健康、UC/QQ 浏览器、携程等共用
        key == "@mark/pin" -> {
            drawPath(Path().apply {
                moveTo(12f, 21f)
                cubicTo(12f, 21f, 6.9f, 14.6f, 6.9f, 9.6f)
                // 圆头用两段贝塞尔近似上半圆弧（左上 + 右上）
                cubicTo(6.9f, 6.0f, 9.4f, 4.5f, 12f, 4.5f)
                cubicTo(14.6f, 4.5f, 17.1f, 6.0f, 17.1f, 9.6f)
                cubicTo(17.1f, 14.6f, 12f, 21f, 12f, 21f)
            }, tint, style = stroke)
            circle(12f, 9.6f, 1.8f)
        }

        key == "@mark/play" -> {
            rrect(4.5f, 5.5f, 15f, 13f, 4.2f)
            drawPath(Path().apply {
                moveTo(10.4f, 9f); lineTo(15.2f, 12f); lineTo(10.4f, 15f); close()
            }, tint, style = stroke)
        }

        key == "@mark/mic" -> {
            rrect(9.3f, 3.8f, 5.4f, 9.6f, 2.7f)
            drawPath(Path().apply {
                moveTo(6.3f, 12.2f)
                cubicTo(6.3f, 15.8f, 8.8f, 17.8f, 12f, 17.8f)
                cubicTo(15.2f, 17.8f, 17.7f, 15.8f, 17.7f, 12.2f)
            }, tint, style = stroke)
            line(12f, 17.8f, 12f, 20.4f)
            line(8.8f, 20.4f, 15.2f, 20.4f)
        }

        key == "@mark/heart" -> {
            drawPath(Path().apply {
                moveTo(12f, 20f)
                cubicTo(12f, 20f, 4.5f, 14.8f, 4.5f, 9.8f)
                cubicTo(4.5f, 6.8f, 6.9f, 5f, 9.2f, 5f)
                cubicTo(10.5f, 5f, 11.4f, 5.6f, 12f, 6.6f)
                cubicTo(12.6f, 5.6f, 13.5f, 5f, 14.8f, 5f)
                cubicTo(17.1f, 5f, 19.5f, 6.8f, 19.5f, 9.8f)
                cubicTo(19.5f, 14.8f, 12f, 20f, 12f, 20f)
                close()
            }, tint, style = stroke)
        }

        key == "@mark/globe" -> {
            circle(12f, 12f, 8.3f)
            drawOval(tint, Offset(8.7f, 3.7f), Size(6.6f, 16.6f), style = fine)
            line(3.7f, 12f, 20.3f, 12f)
        }

        key == "@mark/plane" -> {
            drawPath(Path().apply {
                moveTo(3.6f, 11.6f); lineTo(20.4f, 4.2f); lineTo(14.2f, 20.2f); lineTo(11.2f, 13.6f); close()
            }, tint, style = stroke)
            line(20.4f, 4.2f, 11.2f, 13.6f)
        }

        key == "@mark/nav" -> {
            drawPath(Path().apply {
                moveTo(20.5f, 3.5f); lineTo(3.5f, 10.8f); lineTo(10.4f, 13.6f); lineTo(13.2f, 20.5f)
                close()
            }, tint, style = stroke)
            drawLine(tint, Offset(10.4f, 13.6f), Offset(20.5f, 3.5f), strokeWidth = fine.width, cap = StrokeCap.Round)
        }

        key == "@mark/wave" -> {
            line(4f, 9.5f, 4f, 14.5f)
            line(8f, 6.5f, 8f, 17.5f)
            line(12f, 3.5f, 12f, 20.5f)
            line(16f, 6.5f, 16f, 17.5f)
            line(20f, 9.5f, 20f, 14.5f)
        }

        key == "@mark/weather" -> {
            circle(8.2f, 8.2f, 3.1f)
            line(8.2f, 2.2f, 8.2f, 3.4f)
            line(2.2f, 8.2f, 3.4f, 8.2f)
            line(4f, 4f, 4.9f, 4.9f)
            line(12.4f, 4f, 11.5f, 4.9f)
            val cloud = Path().apply {
                moveTo(8.2f, 20.2f)
                lineTo(18.2f, 20.2f)
                cubicTo(20.4f, 20.2f, 21.8f, 18.6f, 21.6f, 16.8f)
                cubicTo(21.4f, 14.6f, 19.4f, 13.4f, 17.6f, 14.1f)
                cubicTo(16.6f, 11.2f, 11.8f, 10.4f, 10.2f, 13.1f)
                cubicTo(7.6f, 12.9f, 5.8f, 14.7f, 6f, 17.2f)
                cubicTo(6.1f, 19.2f, 7f, 20.2f, 8.2f, 20.2f)
                close()
            }
            drawPath(cloud, bg)
            drawPath(cloud, tint, style = stroke)
        }

        key == "@mark/photo" -> {
            rrect(2.8f, 4.2f, 18.4f, 15.6f, 2.2f)
            circle(8.2f, 9f, 1.7f)
            drawPath(Path().apply {
                moveTo(4.2f, 18f); lineTo(9.6f, 12.4f); lineTo(13.2f, 15.8f)
                lineTo(15.8f, 13.4f); lineTo(20f, 17.4f)
            }, tint, style = stroke)
        }

        // v0.15.17：时钟盘面 + 时针分针（时钟 / 闹钟类应用共用）
        key == "@mark/clock" -> {
            circle(12f, 12f, 8.3f)
            line(12f, 12f, 12f, 6.9f)
            line(12f, 12f, 15.7f, 14.3f)
        }

        else -> {
            rrect(4.2f, 4.2f, 15.6f, 15.6f, 3f)
            dot(12f, 12f, 2.1f)
        }
    }
}

/** 按包名查到的常用应用统一磁贴徽标：CHAR 画粗体大字，GLYPH 画细线矢量图（颜色随磁贴前景/底色走） */
@Composable
internal fun CommonAppTileMark(
    spec: ElderAppTileIcons.Spec,
    size: Dp,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    if (spec.kind == ElderAppTileIcons.Kind.CHAR) {
        Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
            Text(
                text = spec.mark,
                fontSize = (size.value * 0.72f).sp,
                lineHeight = (size.value * 0.78f).sp,
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1,
                softWrap = false,
            )
        }
    } else {
        StartTileGlyph(tileKey = spec.mark, size = size, tint = tint, modifier = modifier, bg = bg)
    }
}

/** Material 风格干净听筒轮廓（占 4.5~19.5 区间，居中饱满） */
private fun phonePath(): Path = Path().apply {
    moveTo(19.6f, 15.9f)
    lineTo(19.6f, 18.9f)
    cubicTo(19.6f, 20f, 18.7f, 20.9f, 17.6f, 20.8f)
    cubicTo(8.6f, 20.2f, 3.8f, 15.4f, 3.2f, 6.4f)
    cubicTo(3.1f, 5.3f, 4f, 4.4f, 5.1f, 4.4f)
    lineTo(8.1f, 4.4f)
    cubicTo(9.1f, 4.4f, 9.9f, 5.2f, 10f, 6.2f)
    cubicTo(10.1f, 7f, 10.3f, 7.8f, 10.5f, 8.5f)
    cubicTo(10.7f, 9.1f, 10.5f, 9.7f, 10f, 10.2f)
    lineTo(8.8f, 11.4f)
    cubicTo(9.9f, 13.4f, 10.6f, 14.1f, 12.6f, 15.2f)
    lineTo(13.8f, 14f)
    cubicTo(14.3f, 13.5f, 14.9f, 13.3f, 15.5f, 13.5f)
    cubicTo(16.2f, 13.7f, 17f, 13.9f, 17.8f, 14f)
    cubicTo(18.8f, 14.1f, 19.6f, 14.9f, 19.6f, 15.9f)
    close()
}
