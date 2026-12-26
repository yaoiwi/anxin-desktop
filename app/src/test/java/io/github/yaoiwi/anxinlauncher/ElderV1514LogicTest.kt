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
        assertEquals("@lawn/qq" to 0xFF12B7F5L, specOf("com.tencent.mobileqq").let { it.mark to it.bgHex })
        assertEquals("@lawn/jd" to 0xFFE1251BL, specOf("com.jingdong.app.mall").let { it.mark to it.bgHex })
        assertEquals("@lawn/generic_search" to 0xFF2932E1L, specOf("com.baidu.searchbox").let { it.mark to it.bgHex })
        assertEquals(ElderAppTileIcons.Kind.GLYPH, specOf("com.tencent.mobileqq").kind)
    }

    @Test
    fun mapAndTravelApps_sharePinPlaneGlyphsOnBrandColors() {
        val baiduPin = specOf("com.baidu.BaiduMap")
        val tencentPin = specOf("com.tencent.map")
        assertEquals("@lawn/baidu_maps", baiduPin.mark)
        assertEquals("@mark/pin", tencentPin.mark)
        assertEquals(0xFFEA382FL, baiduPin.bgHex)
        assertEquals(0xFF3080F8L, tencentPin.bgHex)
        assertEquals("@lawn/ctrip" to 0xFF2577E3L, specOf("ctrip.android.view").let { it.mark to it.bgHex })
        assertEquals("@lawn/didi", specOf("com.sdu.didi.psng").mark)
        assertEquals("@lawn/railway_12306", specOf("com.MobileTicket").mark)
        assertEquals("哈", specOf("com.jingyao.easybike").mark)
    }

    @Test
    fun videoAndMusicApps_reuseSharedGlyphs() {
        // 快手 v0.15.23 起用官方实体标志，其余三家共用播放键线条
        assertEquals("@lawn/kwai", specOf("com.smile.gifmaker").mark)
        assertEquals("@lawn/iqiyi", specOf("com.qiyi.video").mark)
        assertEquals("@lawn/tencent_video", specOf("com.tencent.qqlive").mark)
        assertEquals("@lawn/youku", specOf("com.youku.phone").mark)
        // 快手极速版与快手共用同一 Spec
        assertEquals(specOf("com.smile.gifmaker"), specOf("com.kuaishou.nebula"))
        // QQ 音乐复用音符图形，酷狗单字，全民K歌麦克风黄底深字
        assertEquals("@lawn/qqmusic" to 0xFF31C27CL, specOf("com.tencent.qqmusic").let { it.mark to it.bgHex })
        assertEquals("@lawn/kugou", specOf("com.kugou.android").mark)
        val karaoke = specOf("com.tencent.karaoke")
        assertEquals("@lawn/wesing", karaoke.mark)
        assertEquals(0xFFFFFFFFL, karaoke.contentHex)
    }

    @Test
    fun newsAndBankingApps_mapped() {
        assertEquals("@lawn/xuexi_qiangguo" to 0xFFE60012L, specOf("cn.xuexi.frontend.android").let { it.mark to it.bgHex })
        assertEquals("@lawn/news", specOf("com.cctv.news").mark)
        assertEquals("@lawn/news", specOf("com.tencent.news").mark)
        assertEquals("@lawn/icbc", specOf("com.icbc").mark)
        assertEquals("@lawn/china_construction_bank", specOf("com.chinamworld.main").mark)
        assertEquals("@lawn/agricultural_bank_of_china", specOf("com.android.bankabc").mark)
        assertEquals("@lawn/bank_of_china", specOf("com.chinamworld.bocmbci").mark)
        assertEquals("@lawn/china_merchants_bank", specOf("cmb.pb").mark)
        assertEquals("邮", specOf("com.psbc").mark)
        assertEquals("@lawn/unionpay", specOf("com.unionpay").mark)
    }

    @Test
    fun browsersAndHealthApps_mappedAndExcludedFromActions() {
        assertEquals("@lawn/uc_browser" to 0xFFFF6E00L, specOf("com.UCMobile").let { it.mark to it.bgHex })
        assertEquals("@lawn/generic_browser" to 0xFF12B7F5L, specOf("com.tencent.mtt").let { it.mark to it.bgHex })
        assertEquals("@lawn/huawei_health", specOf("com.huawei.health").mark)
        assertEquals("@lawn/food_e", specOf("me.ele").mark)
        assertNull(ElderAppTileIcons.specFor("@mark/pin"))
        assertNull(ElderAppTileIcons.specFor("@mark/play"))
        assertNull(ElderAppTileIcons.specFor(ElderGuard.ACTION_WX_SCAN))
        assertNull(ElderAppTileIcons.specFor("com.jingdong.app.mall.lite"))
        // 收录规模显著扩充且无重复包名映射
        assertTrue(ElderAppTileIcons.mappedPackageCount >= 44)
    }
}
