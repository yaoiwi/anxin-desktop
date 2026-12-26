package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.21 单测：快手换官方标志 + 官方橙 #FF5000，替换通用播放键；极速版共用；其余图标不破 */
class ElderV1521LogicTest {
    @Test
    fun kuaishou_usesOfficialLogoOnOfficialOrange() {
        val s = ElderAppTileIcons.specFor("com.smile.gifmaker")!!
        assertEquals("com.smile.gifmaker", s.packageName)
        assertEquals(ElderAppTileIcons.Kind.GLYPH, s.kind)
        assertEquals("@mark/ks", s.mark)
        // 快手官方橙 #FF5000，不透明白标
        assertEquals(0xFFFF5000L, s.bgHex)
        assertEquals(0xFFFFFFFFL, s.contentHex)
    }

    @Test
    fun kuaishouLite_sharesSameIcon() {
        val main = ElderAppTileIcons.specFor("com.smile.gifmaker")!!
        val lite = ElderAppTileIcons.specFor("com.kuaishou.nebula")!!
        assertEquals(main, lite)
    }

    @Test
    fun officialLogoPath_isCompleteValidVector() {
        val d = ElderAppTileIcons.KS_LOGO_PATH
        assertTrue(d.startsWith("M18.315 12.264"))
        assertTrue(d.endsWith("3.4z"))
        assertFalse(d.contains("NaN"))
        // 纯数字与路径指令字符合法（Simple Icons 官方输出格式）
        assertTrue(d.all { it.isDigit() || it in "MmZcalzCAhvHVlLsSqQtT .-z" })
    }

    @Test
    fun otherApps_untouched() {
        assertNull(ElderAppTileIcons.specFor("@mark/ks"))
        // 网易云官方标志不变
        val ncm = ElderAppTileIcons.specFor("com.netease.cloudmusic")!!
        assertEquals("@mark/ncm", ncm.mark)
        assertEquals(0xFFC20C0CL, ncm.bgHex)
        // 爱奇艺 / 腾讯视频仍用通用播放键
        assertEquals("@mark/play", ElderAppTileIcons.specFor("com.qiyi.video")!!.mark)
        assertEquals("@mark/play", ElderAppTileIcons.specFor("com.tencent.qqlive")!!.mark)
    }
}
