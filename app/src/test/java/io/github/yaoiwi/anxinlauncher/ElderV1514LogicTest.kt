package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.14 单测：扩充常见应用磁贴映射（社交/购物/地图出行/视频/音乐/新闻/银行/浏览器） */
class ElderV1514LogicTest {
    private fun specOf(pkg: String) = ElderAppTileIcons.specFor(pkg)!!

    @Test
    fun socialAndShoppingApps_mapped() {
        assertEquals("@logo/qq" to 0xFF12B7F5L, specOf("com.tencent.mobileqq").let { it.mark to it.bgHex })
        assertEquals("京" to 0xFFE1251BL, specOf("com.jingdong.app.mall").let { it.mark to it.bgHex })
        assertEquals("百" to 0xFF2932E1L, specOf("com.baidu.searchbox").let { it.mark to it.bgHex })
        assertEquals(ElderAppTileIcons.Kind.GLYPH, specOf("com.tencent.mobileqq").kind)
    }

    @Test
    fun mapAndTravelApps_sharePinPlaneGlyphsOnBrandColors() {
        val baiduPin = specOf("com.baidu.BaiduMap")
        val tencentPin = specOf("com.tencent.map")
        assertEquals("@mark/pin", baiduPin.mark)
        assertEquals("@mark/pin", tencentPin.mark)
        assertEquals(0xFFEA382FL, baiduPin.bgHex)
        assertEquals(0xFF3080F8L, tencentPin.bgHex)
        assertEquals("@mark/plane" to 0xFF2577E3L, specOf("ctrip.android.view").let { it.mark to it.bgHex })
        assertEquals("滴", specOf("com.sdu.didi.psng").mark)
        assertEquals("票", specOf("com.MobileTicket").mark)
        assertEquals("哈", specOf("com.jingyao.easybike").mark)
    }

    @Test
    fun videoAndMusicApps_reuseSharedGlyphs() {
        // 快手 v0.15.23 起用官方实体标志，其余三家共用播放键线条
        assertEquals("@logo/kuaishou", specOf("com.smile.gifmaker").mark)
        assertEquals("@mark/play", specOf("com.qiyi.video").mark)
        assertEquals("@mark/play", specOf("com.tencent.qqlive").mark)
        assertEquals("@mark/play", specOf("com.youku.phone").mark)
        // 快手极速版与快手共用同一 Spec
        assertEquals(specOf("com.smile.gifmaker"), specOf("com.kuaishou.nebula"))
        // QQ 音乐复用音符图形，酷狗单字，全民K歌麦克风黄底深字
        assertEquals("@mark/note" to 0xFF31C27CL, specOf("com.tencent.qqmusic").let { it.mark to it.bgHex })
        assertEquals("酷", specOf("com.kugou.android").mark)
        val karaoke = specOf("com.tencent.karaoke")
        assertEquals("@mark/mic", karaoke.mark)
        assertEquals(0xFF4A3200L, karaoke.contentHex)
    }

    @Test
    fun newsAndBankingApps_mapped() {
        assertEquals("学" to 0xFFE60012L, specOf("cn.xuexi.frontend.android").let { it.mark to it.bgHex })
        assertEquals("视", specOf("com.cctv.news").mark)
        assertEquals("讯", specOf("com.tencent.news").mark)
        assertEquals("工", specOf("com.icbc").mark)
        assertEquals("建", specOf("com.chinamworld.main").mark)
        assertEquals("农", specOf("com.android.bankabc").mark)
        assertEquals("中", specOf("com.chinamworld.bocmbci").mark)
        assertEquals("招", specOf("cmb.pb").mark)
        assertEquals("邮", specOf("com.psbc").mark)
        assertEquals("云", specOf("com.unionpay").mark)
    }

    @Test
    fun browsersAndHealthApps_mappedAndExcludedFromActions() {
        assertEquals("@mark/globe" to 0xFFFF6E00L, specOf("com.UCMobile").let { it.mark to it.bgHex })
        assertEquals("@mark/globe" to 0xFF12B7F5L, specOf("com.tencent.mtt").let { it.mark to it.bgHex })
        assertEquals("@mark/heart", specOf("com.huawei.health").mark)
        assertEquals("e", specOf("me.ele").mark)
        assertNull(ElderAppTileIcons.specFor("@mark/pin"))
        assertNull(ElderAppTileIcons.specFor("@mark/play"))
        assertNull(ElderAppTileIcons.specFor(ElderGuard.ACTION_WX_SCAN))
        assertNull(ElderAppTileIcons.specFor("com.jingdong.app.mall.lite"))
        // 收录规模显著扩充且无重复包名映射
        assertTrue(ElderAppTileIcons.mappedPackageCount >= 44)
    }
}
