package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.17 单测：双开应用「选一次就记住」的修复 + 新增常见应用磁贴映射 */
class ElderV1517LogicTest {
    private fun specOf(pkg: String) = ElderAppTileIcons.specFor(pkg)!!

    // —— 双开选择记忆（v0.15.9 回归修复） ——

    @Test
    fun serialMinusOne_choiceIsKeptNotDropped() {
        // MIUI 双开（user 999/XSpace）等拿不到 serialNumber 时 serial = -1，
        // 旧版 encodeMap 会把 serial<0 的选择静默丢弃，导致每次点击都重新弹窗。
        val raw = ElderDualAppLogic.encodeMap(
            linkedMapOf("com.tencent.mm" to ElderDualAppLogic.SavedChoice(-1L, "com.tencent.mm.ui.LauncherUI")),
        )
        assertTrue(raw.isNotBlank())
        val decoded = ElderDualAppLogic.decodeMap(raw)
        assertEquals(-1L, decoded["com.tencent.mm"]!!.userSerial)
        assertEquals("com.tencent.mm.ui.LauncherUI", decoded["com.tencent.mm"]!!.className)
        // 往返再存一次仍保留
        val again = ElderDualAppLogic.encodeMap(decoded)
        assertEquals(raw, again)
    }

    @Test
    fun serialBelowMinusOne_stillRejected() {
        val raw = ElderDualAppLogic.encodeMap(
            linkedMapOf("x" to ElderDualAppLogic.SavedChoice(-5L, "A")),
        )
        assertTrue(ElderDualAppLogic.decodeMap(raw).isEmpty())
        assertNull(ElderDualAppLogic.parseChoiceValue("-2\tA"))
    }

    @Test
    fun pickTargetIndex_exactMatchWins() {
        val serials = listOf(0L, -1L)
        val classes = listOf("com.a.Launcher", "com.a.Launcher")
        val saved = "0\tcom.a.Launcher"
        assertEquals(0, ElderDualAppLogic.pickTargetIndex(saved, serials, classes))
        assertEquals(1, ElderDualAppLogic.pickTargetIndex("-1\tcom.a.Launcher", serials, classes))
    }

    @Test
    fun pickTargetIndex_fallsBackToUniqueClassName() {
        // 旧数据/换 ROM 后 serial 对不上，但类名唯一命中 → 仍直达，不再反复弹窗
        val serials = listOf(0L, 999L)
        val classes = listOf("com.a.Launcher", "com.a.Launcher")
        // 类名撞车（双开场景常态）→ 无法区分，宁可再问也不开错账号
        assertEquals(-1, ElderDualAppLogic.pickTargetIndex("123\tcom.a.Launcher", serials, classes))
        // 类名不同且唯一 → 直达
        assertEquals(1, ElderDualAppLogic.pickTargetIndex("123\tcom.b.Launcher", serials, listOf("com.a.Launcher", "com.b.Launcher")))
    }

    @Test
    fun pickTargetIndex_noSavedOrInvalid_returnsAskAgain() {
        assertEquals(-1, ElderDualAppLogic.pickTargetIndex(null, listOf(0L, 1L), listOf("A", "A")))
        assertEquals(-1, ElderDualAppLogic.pickTargetIndex("", listOf(0L, 1L), listOf("A", "A")))
        assertEquals(-1, ElderDualAppLogic.pickTargetIndex("bad", listOf(0L, 1L), listOf("A", "A")))
    }

    // —— 新增常见应用磁贴映射 ——

    @Test
    fun socialAndContentApps_mapped() {
        assertEquals("@lawn/weibo" to 0xFFE6162DL, specOf("com.sina.weibo").let { it.mark to it.bgHex })
        assertEquals("@lawn/xiaohongshu" to 0xFFFF2442L, specOf("com.xingin.xhs").let { it.mark to it.bgHex })
        assertEquals("@lawn/bilibili" to 0xFF00A1D6L, specOf("tv.danmaku.bili").let { it.mark to it.bgHex })
        assertEquals("@lawn/zhihu" to 0xFF0084FFL, specOf("com.zhihu.android").let { it.mark to it.bgHex })
        assertEquals("@lawn/news" to 0xFFC20C0CL, specOf("com.netease.newsreader.activity").let { it.mark to it.bgHex })
        assertEquals("@lawn/mango" to 0xFFEF7D00L, specOf("com.hunantv.imgo.activity").let { it.mark to it.bgHex })
    }

    @Test
    fun workAndShoppingApps_mapped() {
        assertEquals("@lawn/dingtalk" to 0xFF1677FFL, specOf("com.alibaba.android.rimet").let { it.mark to it.bgHex })
        assertEquals("企" to 0xFF1F7DEBL, specOf("com.tencent.wework").let { it.mark to it.bgHex })
        assertEquals("@lawn/wps_office" to 0xFFC8102EL, specOf("cn.wps.moffice_eng").let { it.mark to it.bgHex })
        assertEquals(specOf("cn.wps.moffice_eng"), specOf("cn.wps.moffice"))
        assertEquals("猫" to 0xFFFF0036L, specOf("com.tmall.wireless").let { it.mark to it.bgHex })
        val fish = specOf("com.taobao.idlefish")
        assertEquals("@lawn/idle_fish" to 0xFFFFE60FL, fish.mark to fish.bgHex)
        assertEquals(0xFFFFFFFFL, fish.contentHex)
        val takeout = specOf("com.sankuai.meituan.takeoutnew")
        assertEquals("@lawn/meituan_takeaway", takeout.mark)
        assertEquals(0xFFFFFFFFL, takeout.contentHex)
    }

    @Test
    fun carriersAndStoreAndSystemApps_mapped() {
        assertEquals("@lawn/china_mobile" to 0xFF0085D0L, specOf("com.greenpoint.android.mc10086.shell").let { it.mark to it.bgHex })
        assertEquals("@lawn/china_unicom" to 0xFFE60027L, specOf("com.sinovatech.unicom.ui").let { it.mark to it.bgHex })
        assertEquals("@lawn/china_telecom" to 0xFF0079C1L, specOf("com.ct.client").let { it.mark to it.bgHex })
        // 各家应用市场共用地球图形绿色
        assertEquals("@lawn/huawei_appgallery" to 0xFF00A862L, specOf("com.huawei.appmarket").let { it.mark to it.bgHex })
        assertEquals(specOf("com.huawei.appmarket"), specOf("com.xiaomi.market"))
        assertEquals(specOf("com.huawei.appmarket"), specOf("com.bbk.appstore"))
        assertEquals("@lawn/miui_calculator", specOf("com.miui.calculator").mark)
        assertEquals(specOf("com.miui.calculator"), specOf("com.huawei.calculator"))
        // 时钟组用新时钟图形；设置单字
        assertEquals("@lawn/aosp_clock" to 0xFF3949ABL, specOf("com.android.deskclock").let { it.mark to it.bgHex })
        assertEquals(specOf("com.android.deskclock"), specOf("com.sec.android.app.clockpackage"))
        assertEquals("@lawn/generic_settings" to 0xFF5E6D77L, specOf("com.android.settings").let { it.mark to it.bgHex })
    }

    @Test
    fun liteVariantsShareSpecsWithMainApps() {
        assertEquals(specOf("com.ss.android.ugc.aweme"), specOf("com.ss.android.ugc.aweme.lite"))
        assertEquals(specOf("com.ss.android.article.news"), specOf("com.ss.android.article.lite"))
    }

    @Test
    fun internalMarksNeverMatchAppSpecs() {
        assertNull(ElderAppTileIcons.specFor("@mark/clock"))
        assertFalse(ElderAppTileIcons.specFor("com.android.deskclock")!!.mark.startsWith("@action"))
        assertTrue(ElderAppTileIcons.mappedPackageCount >= 60)
    }
}
