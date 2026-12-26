package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderV159LogicTest {
    private val wxCls = "com.tencent.mm.ui.LauncherUI"
    private val choice0 = ElderDualAppLogic.SavedChoice(0L, wxCls)
    private val choice999 = ElderDualAppLogic.SavedChoice(999L, wxCls)

    @Test
    fun encodeDecodeMap_roundTripsMultiplePackages() {
        val map = linkedMapOf("com.tencent.mm" to choice999, "com.eg.android.AlipayGphone" to choice0)
        val encoded = ElderDualAppLogic.encodeMap(map)
        assertEquals(map, ElderDualAppLogic.decodeMap(encoded))
        assertEquals("999\t$wxCls", ElderDualAppLogic.choiceValueFor(encoded, "com.tencent.mm"))
        assertNull(ElderDualAppLogic.choiceValueFor(encoded, "com.taobao.taobao"))
    }

    @Test
    fun decodeMap_skipsMalformedLinesWithoutCrashing() {
        val good = "com.tencent.mm\t999\t$wxCls"
        val raw = "badline\ncom.bad\t-3\tFoo\ncom.bad2\tabc\tFoo\ncom.empty\t10\t\n$good\r\n"
        val parsed = ElderDualAppLogic.decodeMap(raw)
        assertEquals(1, parsed.size)
        assertEquals(choice999, parsed["com.tencent.mm"])
        assertTrue(ElderDualAppLogic.decodeMap(null).isEmpty())
        assertTrue(ElderDualAppLogic.decodeMap("").isEmpty())
    }

    @Test
    fun matchesChoice_distinguishesMainAndDualByUserSerialEvenWhenClassSame() {
        val saved = ElderDualAppLogic.choiceValueFor(
            ElderDualAppLogic.encodeMap(mapOf("com.tencent.mm" to choice999)),
            "com.tencent.mm",
        )
        assertTrue(ElderDualAppLogic.matchesChoice(saved, 999L, wxCls))
        // 同一个类名但属于主空间（userSerial=0），绝不能误命中
        assertFalse(ElderDualAppLogic.matchesChoice(saved, 0L, wxCls))
        assertFalse(ElderDualAppLogic.matchesChoice(saved, 999L, "com.tencent.mm.ui.Other"))
        assertFalse(ElderDualAppLogic.matchesChoice(null, 999L, wxCls))
        assertFalse(ElderDualAppLogic.matchesChoice("garbage", 999L, wxCls))
    }

    @Test
    fun withChoiceAndWithoutPackage_onlyTouchTargetPackage() {
        val raw1 = ElderDualAppLogic.withChoice(null, "com.tencent.mm", choice0)
        val raw2 = ElderDualAppLogic.withChoice(raw1, "com.tencent.mm", choice999)
        assertEquals(choice999, ElderDualAppLogic.parseChoiceValue(ElderDualAppLogic.choiceValueFor(raw2, "com.tencent.mm")))
        assertEquals(1, ElderDualAppLogic.decodeMap(raw2).size)

        val withOther = ElderDualAppLogic.withChoice(raw2, "com.taobao.taobao", choice0)
        assertEquals(2, ElderDualAppLogic.decodeMap(withOther).size)
        val cleared = ElderDualAppLogic.withoutPackage(withOther, "com.tencent.mm")
        assertEquals(1, ElderDualAppLogic.decodeMap(cleared).size)
        assertNull(ElderDualAppLogic.choiceValueFor(cleared, "com.tencent.mm"))
        assertNotNull(ElderDualAppLogic.choiceValueFor(cleared, "com.taobao.taobao"))
    }

    @Test
    fun shouldAskFirstTime_onlyWhenMultipleTargetsAndNoValidSavedDefault() {
        assertFalse(ElderDualAppLogic.shouldAskFirstTime(1, false))
        assertFalse(ElderDualAppLogic.shouldAskFirstTime(1, true))
        assertTrue(ElderDualAppLogic.shouldAskFirstTime(2, false))
        assertFalse(ElderDualAppLogic.shouldAskFirstTime(2, true))
    }

    @Test
    fun optionTitle_labelsMainAndDualClearly() {
        assertEquals("微信（主应用）", ElderDualAppLogic.optionTitle("微信", true, 0))
        assertEquals("微信（双开应用）", ElderDualAppLogic.optionTitle("微信", false, 0))
        assertEquals("微信（双开应用 2）", ElderDualAppLogic.optionTitle("微信", false, 1))
    }
}
