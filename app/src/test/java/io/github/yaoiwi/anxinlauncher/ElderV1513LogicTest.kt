package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * v0.15.23 单测：网易云音乐回归官方实体标志（Simple Icons 官方矢量，白色实心），
 * 经典正红 #C20C0C 磁贴底保留；微信改官方双气泡实体标志 + 官方绿 #07C160。
 */
class ElderV1513LogicTest {
    @Test
    fun neteaseCloudMusic_officialSolidLogoOnClassicRed() {
        val s = ElderAppTileIcons.specFor("com.netease.cloudmusic")!!
        assertEquals(ElderAppTileIcons.Kind.GLYPH, s.kind)
        assertEquals("@lawn/netease_music", s.mark)
        // 最经典正红 #C20C0C 保留，不透明白标
        assertEquals(0xFFC20C0CL, s.bgHex)
        assertEquals(0xFFFFFFFFL, s.contentHex)
    }

    @Test
    fun weChat_officialSolidLogoOnWeChatGreen() {
        val wx = ElderAppTileIcons.specFor("com.tencent.mm")!!
        assertEquals(ElderAppTileIcons.Kind.GLYPH, wx.kind)
        assertEquals("@lawn/wechat", wx.mark)
        assertEquals(0xFF07C160L, wx.bgHex)
        assertEquals(0xFFFFFFFFL, wx.contentHex)
    }

    @Test
    fun otherThemesAndOtherApps_untouched() {
        assertNull(ElderAppTileIcons.specFor("@lawn/netease_music"))
        assertNull(ElderAppTileIcons.specFor(ElderGuard.ACTION_WX_CALL))
        // 内置开始屏幕磁贴（@mark/wx）不受应用磁贴映射影响
        assertNull(ElderAppTileIcons.specFor("@mark/wx"))
    }
}
