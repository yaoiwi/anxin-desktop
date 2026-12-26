package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.15.30：双开默认选择改用稳定 userId（0 / 10 / 999）为主键，
 * 解决部分 ROM（MIUI/HyperOS 双开）getSerialNumberForUser 返回 -1 或变动导致「选了默认仍反复弹窗」。
 */
class ElderV1530LogicTest {
    private val wxCls = "com.tencent.mm.ui.LauncherUI"

    @Test
    fun userIdDistinguishesTargetsEvenWhenSerialIsMinusOne() {
        // 主空间 userId=0、双开 userId=999，但两者 serial 都拿不到（-1），类名完全一致
        val userIds = listOf(0, 999)
        val serials = listOf(-1L, -1L)
        val classes = listOf(wxCls, wxCls)
        val savedDual = ElderDualAppLogic.SavedChoice(999L, wxCls)
        val savedMain = ElderDualAppLogic.SavedChoice(0L, wxCls)
        assertEquals(1, ElderDualAppLogic.pickTargetIndex(savedDual.choiceValue(), userIds, serials, classes))
        assertEquals(0, ElderDualAppLogic.pickTargetIndex(savedMain.choiceValue(), userIds, serials, classes))
    }

    @Test
    fun userIdWinsOverSerialWhenBothCouldMatch() {
        // 主空间 userId=0 但 serial 恰为 999，双开 userId=999 但 serial=-1；
        // 以 userId(999) 保存时，必须命中双开(index=1)，不能被主空间的旧 serial 巧合带偏
        assertEquals(1, ElderDualAppLogic.pickTargetIndex(
            ElderDualAppLogic.SavedChoice(999L, wxCls).choiceValue(),
            listOf(0, 999), listOf(999L, -1L), listOf(wxCls, wxCls),
        ))
    }

    @Test
    fun legacySerialDataStillWorks() {
        // 升级前保存的是 userSerial=999；升级后 userId 也是 999（MIUI 双开固定），两者一致
        val raw = ElderDualAppLogic.withChoice(null, "com.tencent.mm", ElderDualAppLogic.SavedChoice(999L, wxCls))
        assertEquals(1, ElderDualAppLogic.pickTargetIndex(
            ElderDualAppLogic.choiceValueFor(raw, "com.tencent.mm"),
            listOf(0, 999), listOf(0L, -1L), listOf(wxCls, wxCls),
        ))
        // 即使 userId 对不上（换 ROM / 重建分身），旧 serial 命中仍能直达
        assertEquals(1, ElderDualAppLogic.pickTargetIndex(
            ElderDualAppLogic.choiceValueFor(raw, "com.tencent.mm"),
            listOf(0, 10), listOf(0L, 999L), listOf(wxCls, wxCls),
        ))
    }

    @Test
    fun matchesChoiceUsesUserIdFirstAndFallsBackToSerial() {
        val saved = ElderDualAppLogic.SavedChoice(999L, wxCls).choiceValue()
        assertTrue(ElderDualAppLogic.matchesChoice(saved, 999, -1L, wxCls))
        assertFalse(ElderDualAppLogic.matchesChoice(saved, 0, -1L, wxCls))
        assertFalse(ElderDualAppLogic.matchesChoice(saved, 999, -1L, "com.tencent.mm.ui.Other"))
        // 旧调用（仅 serial）仍按 serial 判断
        assertTrue(ElderDualAppLogic.matchesChoice(saved, 999L, wxCls))
        assertFalse(ElderDualAppLogic.matchesChoice(saved, 0L, wxCls))
    }

    @Test
    fun encodeDecodeRoundTripPreservesUserId() {
        val map = linkedMapOf(
            "com.tencent.mm" to ElderDualAppLogic.SavedChoice(999L, wxCls),
            "com.eg.android.AlipayGphone" to ElderDualAppLogic.SavedChoice(0L, "com.eg.android.AlipayGphone.AlipayLogin"),
        )
        val raw = ElderDualAppLogic.encodeMap(map)
        assertEquals(map, ElderDualAppLogic.decodeMap(raw))
        assertEquals("999\t$wxCls", ElderDualAppLogic.choiceValueFor(raw, "com.tencent.mm"))
        assertEquals("0\tcom.eg.android.AlipayGphone.AlipayLogin",
            ElderDualAppLogic.choiceValueFor(raw, "com.eg.android.AlipayGphone"))
        assertEquals(raw, ElderDualAppLogic.encodeMap(ElderDualAppLogic.decodeMap(raw)))
    }

    private fun ElderDualAppLogic.SavedChoice.choiceValue(): String =
        "${userSerial}\t$className"
}
