package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * v0.15.22 单测：快手回到通用播放键线条图形（官方橙 #FF5000 保留），与网易云等
 * 统一为「白色线条图形 + 品牌色底 + 磁贴下方文字」风格。
 */
class ElderV1521LogicTest {
    @Test
    fun kuaishou_playGlyphOnOfficialOrange() {
        val s = ElderAppTileIcons.specFor("com.smile.gifmaker")!!
        assertEquals(ElderAppTileIcons.Kind.GLYPH, s.kind)
        assertEquals("@mark/play", s.mark)
        assertEquals(0xFFFF5000L, s.bgHex)
        assertEquals(0xFFFFFFFFL, s.contentHex)
    }

    @Test
    fun kuaishouLite_sharesSameIcon() {
        assertEquals(
            ElderAppTileIcons.specFor("com.smile.gifmaker"),
            ElderAppTileIcons.specFor("com.kuaishou.nebula"),
        )
    }

    @Test
    fun videoApps_sharePlayGlyph_distinctBrandColors() {
        // 四家视频统一播放键线条，仅底色不同
        assertEquals("@mark/play", ElderAppTileIcons.specFor("com.qiyi.video")!!.mark)
        assertEquals("@mark/play", ElderAppTileIcons.specFor("com.tencent.qqlive")!!.mark)
        assertEquals("@mark/play", ElderAppTileIcons.specFor("com.youku.phone")!!.mark)
        assertEquals(0xFF00BE06L, ElderAppTileIcons.specFor("com.qiyi.video")!!.bgHex)
        assertEquals(0xFFFF7A21L, ElderAppTileIcons.specFor("com.tencent.qqlive")!!.bgHex)
        assertEquals(0xFF00B7EFL, ElderAppTileIcons.specFor("com.youku.phone")!!.bgHex)
    }

    @Test
    fun musicApps_shareNoteGlyph_lineStyle() {
        // 抖音 / QQ音乐 / 网易云统一音符线条，品牌色区分
        assertEquals("@mark/note", ElderAppTileIcons.specFor("com.ss.android.ugc.aweme")!!.mark)
        assertEquals("@mark/note", ElderAppTileIcons.specFor("com.tencent.qqmusic")!!.mark)
        assertEquals("@mark/note", ElderAppTileIcons.specFor("com.netease.cloudmusic")!!.mark)
    }

    @Test
    fun retiredOfficialMarks_noLongerMapped() {
        assertNull(ElderAppTileIcons.specFor("@mark/ks"))
        assertNull(ElderAppTileIcons.specFor("@mark/ncm"))
    }
}
