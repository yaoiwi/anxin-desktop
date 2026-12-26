package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderV157LogicTest {

    @Test
    fun followRequestCode_isStableNonNegativeAndSeparatesBatches() {
        val a = ElderFollowUp.followRequestCode(40_000, "M|2026-12-26|08:00")
        val a2 = ElderFollowUp.followRequestCode(40_000, "M|2026-12-26|08:00")
        val b = ElderFollowUp.followRequestCode(40_000, "M|2026-12-26|12:00")
        assertEquals(a, a2)
        assertNotEquals(a, b)
        assertTrue(a in 40_000 until 60_000)
        assertTrue(b in 40_000 until 60_000)
        // 日程 base 与吃药不重叠
        val r = ElderFollowUp.followRequestCode(60_000, "R|2026-12-26|08:00")
        assertTrue(r in 60_000 until 80_000)
        assertNotEquals(a, r)
        // 极端 Int 最小值 hashCode 也不会溢出成负 requestCode（String.hashCode 不会直接产出特定值，用多组极端字符串验证范围）
        for (s in listOf("", " ", "|||", "x".repeat(500), "\u0000")) {
            assertTrue(ElderFollowUp.followRequestCode(40_000, s) in 40_000 until 60_000)
        }
    }

    @Test
    fun activeKeysAfterCancel_onlyRemovesTargetBatchUnlessGlobal() {
        val keys = setOf("k1", "k2", "k3")
        assertEquals(setOf("k2", "k3"), ElderFollowUp.activeKeysAfterCancel(keys, "k1"))
        assertEquals(keys, ElderFollowUp.activeKeysAfterCancel(keys, "missing"))
        assertEquals(emptySet<String>(), ElderFollowUp.activeKeysAfterCancel(keys, null))
        assertEquals(emptySet<String>(), ElderFollowUp.activeKeysAfterCancel(keys, ""))
    }

    @Test
    fun effectiveKey_generatesStableFallbackForBlankKey() {
        assertEquals("batch1", ElderFollowUp.effectiveKey(" batch1 ", listOf("a", "b")))
        assertEquals(ElderFollowUp.effectiveKey("", listOf("b", "a")), ElderFollowUp.effectiveKey("  ", listOf("a", "b")))
        assertTrue(ElderFollowUp.effectiveKey("", listOf("b", "a")).isNotEmpty())
    }

    @Test
    fun remoteSms_parseCommand_acceptsWhitelistButRejectsChatPrefixTraps() {
        assertEquals(ElderRemoteSms.Command.STATUS, ElderRemoteSms.parseCommand("报平安"))
        assertEquals(ElderRemoteSms.Command.STATUS, ElderRemoteSms.parseCommand(" 报个平安！ "))
        assertEquals(ElderRemoteSms.Command.STATUS, ElderRemoteSms.parseCommand("#查状态。"))
        assertEquals(ElderRemoteSms.Command.FIND, ElderRemoteSms.parseCommand("＃找手机！"))
        assertEquals(ElderRemoteSms.Command.FIND, ElderRemoteSms.parseCommand("帮我找手机"))

        // 原先 startsWith 会把这些日常聊天误判成指令并自动回短信 / 全屏响铃
        assertNull(ElderRemoteSms.parseCommand("找手机的时候别挂电话"))
        assertNull(ElderRemoteSms.parseCommand("找手机功能在哪个设置里"))
        assertNull(ElderRemoteSms.parseCommand("报平安短信怎么收费的"))
        assertNull(ElderRemoteSms.parseCommand("查状态栏时间在哪里"))
    }

    @Test
    fun remoteSms_resolveReplyPhone_prefersRealSenderOverOtherSavedPhone() {
        assertEquals("13912345678", ElderRemoteSms.resolveReplyPhone("13912345678", "13800000000"))
        assertEquals("+8613912345678", ElderRemoteSms.resolveReplyPhone("+86 139-1234-5678", "13800000000"))
        // 标题只有联系人姓名时回落档案手机号
        assertEquals("13800000000", ElderRemoteSms.resolveReplyPhone("大儿子", "13800000000"))
        assertEquals("13800000000", ElderRemoteSms.resolveReplyPhone("", "13800000000"))
    }

    @Test
    fun alertLogic_volumeRestore_onlyWhenUserDidNotChangeVolume() {
        assertTrue(ElderAlertLogic.shouldRestore(current = 15, boostedTo = 15))
        assertFalse(ElderAlertLogic.shouldRestore(current = 8, boostedTo = 15))
        assertFalse(ElderAlertLogic.shouldRestore(current = 15, boostedTo = -1))
    }
}
