package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.13 单测：网易云音乐换回官方经典标志 + 最经典正红 #C20C0C，Windows 专用边界不破 */
class ElderV1513LogicTest {
    @Test
    fun neteaseCloudMusic_usesOfficialClassicLogoOnClassicRed() {
        val s = ElderAppTileIcons.specFor("com.netease.cloudmusic")!!
        assertEquals("com.netease.cloudmusic", s.packageName)
        assertEquals(ElderAppTileIcons.Kind.GLYPH, s.kind)
        assertEquals("@mark/ncm", s.mark)
        // 最经典正红 #C20C0C，不透明白标
        assertEquals(0xFFC20C0CL, s.bgHex)
        assertEquals(0xFFFFFFFFL, s.contentHex)
    }

    @Test
    fun officialLogoPath_isCompleteInnerMarkWithoutOuterBadgeCircle() {
        val d = ElderAppTileIcons.NCM_LOGO_PATH
        assertTrue(d.startsWith("M13.046 9.388"))
        assertTrue(d.endsWith("3.177z"))
        // 只含内部标志轮廓，不含外圆徽章 M0 12c0... 段（否则红底上会多一圈白圆饼）
        assertFalse(d.contains("M0 12c0"))
        assertFalse(d.contains("NaN"))
        // 必须是合法闭合路径段，纯数字与指令字符合法
        assertTrue(d.all { it.isDigit() || it in "MmcalzCAhvHVlLsSqQtT .-z" })
    }

    @Test
    fun otherThemesAndOtherApps_untouched() {
        assertNull(ElderAppTileIcons.specFor("@mark/ncm"))
        assertNull(ElderAppTileIcons.specFor(ElderGuard.ACTION_WX_CALL))
        // 微信美化图标与品牌绿保持不变
        val wx = ElderAppTileIcons.specFor("com.tencent.mm")!!
        assertEquals("@mark/wx", wx.mark)
        assertEquals(0xFF107C10L, wx.bgHex)
    }
}
