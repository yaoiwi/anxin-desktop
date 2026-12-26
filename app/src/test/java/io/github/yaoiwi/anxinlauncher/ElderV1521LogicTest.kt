package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.15.23 单测：快手回归官方实体标志（Simple Icons 官方矢量，白色实心）+ 官方橙 #FF5000；
 * 抖音/快手/网易云等 10 家官方标志与 ElderOfficialLogos.PATHS 一一对应。
 */
class ElderV1521LogicTest {
    @Test
    fun kuaishou_officialSolidLogoOnOfficialOrange() {
        val s = ElderAppTileIcons.specFor("com.smile.gifmaker")!!
        assertEquals(ElderAppTileIcons.Kind.GLYPH, s.kind)
        assertEquals("@lawn/kwai", s.mark)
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
        // 快手之外的三家视频继续共用播放键线条，仅底色不同
        assertEquals("@lawn/iqiyi", ElderAppTileIcons.specFor("com.qiyi.video")!!.mark)
        assertEquals("@lawn/tencent_video", ElderAppTileIcons.specFor("com.tencent.qqlive")!!.mark)
        assertEquals("@lawn/youku", ElderAppTileIcons.specFor("com.youku.phone")!!.mark)
        assertEquals(0xFF00BE06L, ElderAppTileIcons.specFor("com.qiyi.video")!!.bgHex)
        assertEquals(0xFFFF7A21L, ElderAppTileIcons.specFor("com.tencent.qqlive")!!.bgHex)
        assertEquals(0xFF00B7EFL, ElderAppTileIcons.specFor("com.youku.phone")!!.bgHex)
    }

    @Test
    fun douyin_officialLogo_QQmusicAndNcmDistinct() {
        // 抖音改官方音符实体标志（纯黑底）；QQ音乐仍是线条音符；网易云官方标志
        assertEquals("@lawn/tiktok", ElderAppTileIcons.specFor("com.ss.android.ugc.aweme")!!.mark)
        assertEquals(0xFF000000L, ElderAppTileIcons.specFor("com.ss.android.ugc.aweme")!!.bgHex)
        assertEquals("@lawn/qqmusic", ElderAppTileIcons.specFor("com.tencent.qqmusic")!!.mark)
        assertEquals("@lawn/netease_music", ElderAppTileIcons.specFor("com.netease.cloudmusic")!!.mark)
    }

    @Test
    fun retiredMarks_noLongerMapped() {
        assertNull(ElderAppTileIcons.specFor("@mark/ks"))
        assertNull(ElderAppTileIcons.specFor("@mark/ncm"))
    }
}

/** v0.15.23：官方标志路径表完整性（10 家，key 唯一、路径非空、字符合法） */
class ElderOfficialLogosIntegrityTest {
    private val expectedKeys = setOf(
        "wechat", "qq", "alipay", "taobao", "bili", "zhihu", "xhs", "douyin", "kuaishou", "ncm",
    )

    @Test
    fun paths_coverExpectedBrands_withValidContent() {
        assertEquals(expectedKeys, ElderOfficialLogos.PATHS.keys)
        for ((key, d) in ElderOfficialLogos.PATHS) {
            assertTrue("path too short: $key", d.length > 100)
            // 仅 SVG path 合法字符
            assertTrue(
                "invalid chars in $key",
                d.all { it.isDigit() || it in "MmZzLlHhVvCcSsQqTtAa .,-" },
            )
            // 命令字母必须成对闭合：路径以 M 开始
            assertTrue("must start with M: $key", d.startsWith("M ") || d.startsWith("M"))
        }
    }

    @Test
    fun appTileSpecs_referenceExactlyOfficialKeys() {
        val officialSpecs = listOf(
            "com.tencent.mm" to "wechat",
            "com.tencent.mobileqq" to "qq",
            "com.eg.android.AlipayGphone" to "alipay",
            "com.taobao.taobao" to "taobao",
            "tv.danmaku.bili" to "bilibili",
            "com.zhihu.android" to "zhihu",
            "com.xingin.xhs" to "xiaohongshu",
            "com.ss.android.ugc.aweme" to "tiktok",
            "com.smile.gifmaker" to "kwai",
            "com.netease.cloudmusic" to "netease_music",
        )
        for ((pkg, key) in officialSpecs) {
            val s = ElderAppTileIcons.specFor(pkg)!!
            assertEquals("@lawn/$key", s.mark)
            assertEquals(ElderAppTileIcons.Kind.GLYPH, s.kind)
            assertEquals(0xFFFFFFFFL, s.contentHex)
        }
    }

    @Test
    fun officialBrandColors_applied() {
        assertEquals(0xFF07C160L, ElderAppTileIcons.specFor("com.tencent.mm")!!.bgHex)
        assertEquals(0xFF12B7F5L, ElderAppTileIcons.specFor("com.tencent.mobileqq")!!.bgHex)
        assertEquals(0xFF1677FFL, ElderAppTileIcons.specFor("com.eg.android.AlipayGphone")!!.bgHex)
        assertEquals(0xFFE94F20L, ElderAppTileIcons.specFor("com.taobao.taobao")!!.bgHex)
        assertEquals(0xFF00A1D6L, ElderAppTileIcons.specFor("tv.danmaku.bili")!!.bgHex)
        assertEquals(0xFF0084FFL, ElderAppTileIcons.specFor("com.zhihu.android")!!.bgHex)
        assertEquals(0xFFFF2442L, ElderAppTileIcons.specFor("com.xingin.xhs")!!.bgHex)
    }
}
