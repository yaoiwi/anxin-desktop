package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v0.15.12 单测：网易云音乐磁贴图标映射、微信徽标保持 GLYPH，Windows 专用边界不破 */
class ElderV1512LogicTest {
    @Test
    fun neteaseCloudMusic_mapsToOfficialLogoOnBrandRed() {
        val s = ElderAppTileIcons.specFor("com.netease.cloudmusic")
        assertEquals("com.netease.cloudmusic", s!!.packageName)
        assertEquals(ElderAppTileIcons.Kind.GLYPH, s.kind)
        assertEquals("@lawn/netease_music", s.mark)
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
    fun actionKeysAndInternalMarks_stillExcluded() {
        assertNull(ElderAppTileIcons.specFor(ElderGuard.ACTION_WX_CALL))
        assertNull(ElderAppTileIcons.specFor(ElderGuard.ACTION_WX_SCAN))
        assertNull(ElderAppTileIcons.specFor("@mark/note"))
        assertNull(ElderAppTileIcons.specFor("com.netease.cloudmusic.lite.unknown"))
    }
}
