package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderV158LogicTest {
    @Test
    fun majorSeniorApps_haveCustomSpecsByDefault() {
        // v0.15.23 起：微信/抖音/支付宝/淘宝改官方实体标志（@logo/），其余 @mark/ 线条不变
        val official = mapOf(
            "com.tencent.mm" to "wechat",
            "com.ss.android.ugc.aweme" to "douyin",
            "com.eg.android.AlipayGphone" to "alipay",
            "com.taobao.taobao" to "taobao",
        )
        for ((pkg, key) in official) {
            val spec = ElderAppTileIcons.specFor(pkg)
            assertNotNull(pkg, spec)
            assertEquals(ElderAppTileIcons.Kind.GLYPH, spec!!.kind)
            assertEquals("@logo/$key", spec.mark)
        }
        val glyphs = mapOf(
            "com.autonavi.minimap" to "nav",
            "com.ximalaya.ting.android" to "wave",
            "com.moji.mjweather" to "weather",
            "com.android.gallery3d" to "photo",
        )
        for ((pkg, glyph) in glyphs) {
            val spec = ElderAppTileIcons.specFor(pkg)
            assertNotNull(pkg, spec)
            assertEquals(ElderAppTileIcons.Kind.GLYPH, spec!!.kind)
            assertEquals("@mark/$glyph", spec.mark)
        }
        val chars = mapOf(
            "com.ss.android.article.news" to "头",
            "com.sankuai.meituan" to "团",
            "com.xunmeng.pinduoduo" to "拼",
        )
        for ((pkg, ch) in chars) {
            val spec = ElderAppTileIcons.specFor(pkg)
            assertNotNull(pkg, spec)
            assertEquals(ElderAppTileIcons.Kind.CHAR, spec!!.kind)
            assertEquals(ch, spec.mark)
        }
    }

    @Test
    fun weatherAndGalleryAliases_shareSameSpec() {
        val weatherSpec = ElderAppTileIcons.specFor("com.moji.mjweather")
        assertEquals(weatherSpec, ElderAppTileIcons.specFor("com.miui.weather2"))
        assertEquals(weatherSpec, ElderAppTileIcons.specFor("com.huawei.android.totemweather"))
        val gallerySpec = ElderAppTileIcons.specFor("com.android.gallery3d")
        assertEquals(gallerySpec, ElderAppTileIcons.specFor("com.miui.gallery"))
    }

    @Test
    fun actionKeysPersonKeysAndUnknownPackages_keepOriginalBehavior() {
        assertNull(ElderAppTileIcons.specFor(""))
        assertNull(ElderAppTileIcons.specFor("@action/camera"))
        assertNull(ElderAppTileIcons.specFor("@action/wx_call"))
        assertNull(ElderAppTileIcons.specFor("@mark/note"))
        assertNull(ElderAppTileIcons.specFor(ElderGuard.callPersonKey("13800138000").orEmpty()))
        assertNull(ElderAppTileIcons.specFor("com.example.notmapped"))
    }

    @Test
    fun allSpecs_haveValidMarksAndOpaqueColors() {
        val knownPackages = listOf(
            "com.tencent.mm", "com.eg.android.AlipayGphone", "com.ss.android.ugc.aweme",
            "com.taobao.taobao", "com.autonavi.minimap", "com.ss.android.article.news",
            "com.sankuai.meituan", "com.xunmeng.pinduoduo", "com.ximalaya.ting.android",
            "com.moji.mjweather", "com.android.gallery3d",
        )
        for (pkg in knownPackages) {
            val s = ElderAppTileIcons.specFor(pkg)!!
            if (s.kind == ElderAppTileIcons.Kind.CHAR) {
                assertEquals(1, s.mark.length)
            } else {
                assertTrue(s.mark.startsWith("@mark/") || s.mark.startsWith("@logo/"))
            }
            assertEquals(0xFFL, (s.bgHex ushr 24) and 0xFFL)
            assertEquals(0xFFL, (s.contentHex ushr 24) and 0xFFL)
            assertTrue(s.bgHex in 0L..0xFFFFFFFFL)
            assertTrue(s.contentHex in 0L..0xFFFFFFFFL)
        }
        // 美团琥珀黄底用深字保证对比度
        assertEquals(0xFF3E2C00L, ElderAppTileIcons.specFor("com.sankuai.meituan")!!.contentHex)
        // 抖音 v0.15.23 起用官方实体标志，磁贴底为官方纯黑
        assertEquals(0xFF000000L, ElderAppTileIcons.specFor("com.ss.android.ugc.aweme")!!.bgHex)
    }

    @Test
    fun nonWindowsThemes_stillUseOriginalSkinFunction() {
        // 普通应用未手动改色时，原 elderTileSkin 逻辑仍是石板灰（大字单列不受影响）；
        // startTileSkin 是 Windows 专用入口，纯数据表只供它读取。
        assertNull(ElderAppTileIcons.specFor(ElderGuard.ACTION_CAMERA))
        assertNull(ElderAppTileIcons.specFor(ElderGuard.ACTION_FAMILY))
    }
}
