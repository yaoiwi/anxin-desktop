package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * v0.15.22 单测：磁贴图标统一回「白色线条图形 / 单字 + 品牌色底」风格（用户真机确认的样式）。
 * 撤销 v0.15.13 / v0.15.21 的实心官方标志，品牌底色保留。
 */
class ElderV1513LogicTest {
    @Test
    fun neteaseCloudMusic_lineStyleNoteOnClassicRed() {
        val s = ElderAppTileIcons.specFor("com.netease.cloudmusic")!!
        assertEquals(ElderAppTileIcons.Kind.GLYPH, s.kind)
        assertEquals("@mark/note", s.mark)
        // 最经典正红 #C20C0C 保留，不透明白标
        assertEquals(0xFFC20C0CL, s.bgHex)
        assertEquals(0xFFFFFFFFL, s.contentHex)
    }

    @Test
    fun otherThemesAndOtherApps_untouched() {
        assertNull(ElderAppTileIcons.specFor("@mark/note"))
        assertNull(ElderAppTileIcons.specFor(ElderGuard.ACTION_WX_CALL))
        // 微信美化线条图标与品牌绿保持不变
        val wx = ElderAppTileIcons.specFor("com.tencent.mm")!!
        assertEquals("@mark/wx", wx.mark)
        assertEquals(0xFF107C10L, wx.bgHex)
    }
}
