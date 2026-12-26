package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderV158LogicTest {
    @Test
    fun majorSeniorApps_haveCustomSpecsByDefault() {
        // v0.15.24 起：常用应用全换 Lawnicons 统一线条图标（@lawn/），仅库里未收录的保留 @mark/ 或单字
        val official = mapOf(
            "com.tencent.mm" to "wechat",
            "com.ss.android.ugc.aweme" to "tiktok",
            "com.eg.android.AlipayGphone" to "alipay",
            "com.taobao.taobao" to "taobao",
        )
        for ((pkg, key) in official) {
            val spec = ElderAppTileIcons.specFor(pkg)
            assertNotNull(pkg, spec)
            assertEquals(ElderAppTileIcons.Kind.GLYPH, spec!!.kind)
            assertEquals("@lawn/$key", spec.mark)
        }
        val glyphs = mapOf(
            "com.autonavi.minimap" to "amap",
            "com.ximalaya.ting.android" to "wave",
            "com.moji.mjweather" to "huawei_weather",
            "com.android.gallery3d" to "gallery",
        )
        for ((pkg, glyph) in glyphs) {
            val spec = ElderAppTileIcons.specFor(pkg)
            assertNotNull(pkg, spec)
            assertEquals(ElderAppTileIcons.Kind.GLYPH, spec!!.kind)
            if (glyph == "wave") assertEquals("@mark/wave", spec.mark)
            else assertEquals("@lawn/$glyph", spec.mark)
        }
        val chars = mapOf(
            "com.jingyao.easybike" to "哈",
            "com.tencent.wework" to "企",
            "com.tmall.wireless" to "猫",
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
                assertTrue(s.mark.startsWith("@mark/") || s.mark.startsWith("@lawn/") || s.mark.startsWith("@logo/"))
            }
            assertEquals(0xFFL, (s.bgHex ushr 24) and 0xFFL)
            assertEquals(0xFFL, (s.contentHex ushr 24) and 0xFFL)
            assertTrue(s.bgHex in 0L..0xFFFFFFFFL)
            assertTrue(s.contentHex in 0L..0xFFFFFFFFL)
        }
        // v0.15.24 起统一白色图形
        assertEquals(0xFFFFFFFFL, ElderAppTileIcons.specFor("com.sankuai.meituan")!!.contentHex)
        // 抖音磁贴底为官方纯黑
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
