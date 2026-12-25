package io.github.yaoiwi.anxinlauncher

import androidx.compose.ui.graphics.Color
import io.github.yaoiwi.anxinlauncher.ui.DarkElderPalette
import io.github.yaoiwi.anxinlauncher.ui.ElderPalette
import io.github.yaoiwi.anxinlauncher.ui.LightElderPalette
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * 深色模式不是简单反色：适老界面必须保证大字号、弱视力下仍能读清。
 * 这里用 WCAG 对比度公式锁住两套主题的关键配色，改色时不会悄悄跌破可读线。
 */
class ElderThemeTest {

    private fun linear(c: Float): Double =
        if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

    private fun luminance(color: Color): Double =
        0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertReadable(palette: ElderPalette, name: String) {
        // 正文/次要文字在页面底色与卡片上都达到 AA（正文更高）
        assertTrue("$name 正文/底色对比不足", contrast(palette.ink, palette.bg) >= 7.0)
        assertTrue("$name 正文/卡片对比不足", contrast(palette.ink, palette.card) >= 7.0)
        assertTrue("$name 次要文字/底色对比不足", contrast(palette.subInk, palette.bg) >= 4.5)
        assertTrue("$name 次要文字/卡片对比不足", contrast(palette.subInk, palette.card) >= 4.5)
        assertTrue("$name 强调色文字/底色对比不足", contrast(palette.accent, palette.bg) >= 4.5)
        assertTrue("$name 强调色文字/卡片对比不足", contrast(palette.accent, palette.card) >= 4.5)
        assertTrue("$name 按钮文字/强调填充对比不足", contrast(palette.onAccent, palette.accentFill) >= 4.5)
        assertTrue("$name 求助文字/危险填充对比不足", contrast(palette.onDanger, palette.dangerFill) >= 4.5)
        assertTrue("$name 危险色文字/底色对比不足", contrast(palette.danger, palette.bg) >= 4.5)
        assertTrue("$name 危险色文字/卡片对比不足", contrast(palette.danger, palette.card) >= 4.5)
        assertTrue("$name 提示卡文字对比不足", contrast(palette.subInk, palette.hintBg) >= 4.5)
    }

    @Test
    fun `浅色与深色主题_关键配色满足可读对比度`() {
        assertReadable(LightElderPalette, "浅色")
        assertReadable(DarkElderPalette, "深色")
    }

    @Test
    fun `深色主题_底色与卡片确实变暗且不等同浅色`() {
        assertNotEquals(LightElderPalette, DarkElderPalette)
        assertTrue(luminance(DarkElderPalette.bg) < luminance(LightElderPalette.bg))
        assertTrue(luminance(DarkElderPalette.card) > luminance(DarkElderPalette.bg))
        assertTrue(luminance(DarkElderPalette.ink) > luminance(DarkElderPalette.bg))
    }
}
