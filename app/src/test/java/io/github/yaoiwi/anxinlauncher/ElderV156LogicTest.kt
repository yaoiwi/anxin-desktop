package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderV156LogicTest {

    @Test
    fun ensureFamilyTile_keepsExistingAndAppendsFallbackWhenRemoved() {
        val withFamily = listOf(ElderGuard.ACTION_DIAL, ElderGuard.ACTION_FAMILY, "com.tencent.mm")
        assertEquals(withFamily, ElderStartScreenLogic.ensureFamilyTile(withFamily))

        val withoutFamily = listOf(ElderGuard.ACTION_DIAL, "com.tencent.mm")
        val fixed = ElderStartScreenLogic.ensureFamilyTile(withoutFamily)
        assertEquals(withoutFamily.size + 1, fixed.size)
        assertEquals(ElderStartScreenLogic.FALLBACK_FAMILY_KEY, fixed.last())
        // 再次调用幂等，不会重复追加兜底卡
        assertEquals(fixed, ElderStartScreenLogic.ensureFamilyTile(fixed))
    }

    @Test
    fun sosCooldownStatus_preservesRealBatchOutcomeInsteadOfMaskingFailure() {
        val failed = ElderSosSms.afterResultsStatus(expected = 3, ok = 0, failed = 3)
        assertTrue(failed.isError)
        val shown = ElderSosSms.cooldownStatus(failed)
        assertTrue(shown.isError)
        assertEquals(failed.text, shown.text)

        val okStatus = ElderSosSms.afterResultsStatus(expected = 2, ok = 2, failed = 0)
        assertFalse(okStatus.isError)
        assertEquals(okStatus, ElderSosSms.cooldownStatus(okStatus))

        // 进程重启后没有内存批次，才退回通用冷却说明
        assertEquals(ElderSosSms.resendCooldownStatus(), ElderSosSms.cooldownStatus(null))
    }

    @Test
    fun sosResendCooldown_boundaryStillRespected() {
        val now = 1_000_000L
        assertTrue(ElderSosSms.isWithinResendCooldown(now - 1_000L, now))
        assertFalse(ElderSosSms.isWithinResendCooldown(now - ElderSosSms.RESEND_COOLDOWN_MS, now))
        assertFalse(ElderSosSms.isWithinResendCooldown(0L, now))
        assertFalse(ElderSosSms.isWithinResendCooldown(now + 10_000L, now))
    }

    @Test
    fun delayedCallReturn_skipsWhenNewCallOrRedialHappenedWithinOneSecond() {
        val idleAt = 10_000L
        // 正常空闲：允许拉回
        assertTrue(ElderCallReturn.shouldRunDelayedCallReturn("IDLE", 0L, idleAt, 0L))
        assertTrue(ElderCallReturn.shouldRunDelayedCallReturn(null, idleAt, idleAt, 0L))
        // 1 秒内新来电响铃 / 新通话接通：绝不拽回来电界面
        assertFalse(ElderCallReturn.shouldRunDelayedCallReturn("RINGING", 0L, idleAt, 0L))
        assertFalse(ElderCallReturn.shouldRunDelayedCallReturn("OFFHOOK", 0L, idleAt, 0L))
        // 挂断后又从桌面主动拨了新号
        assertFalse(ElderCallReturn.shouldRunDelayedCallReturn("IDLE", idleAt + 200L, idleAt, 0L))
        // 出现了新的已接通记录
        assertFalse(ElderCallReturn.shouldRunDelayedCallReturn("IDLE", 0L, idleAt, idleAt + 500L))
    }

    @Test
    fun pickForegroundWindowPkg_prefersActiveWindowOverBackgroundAppWindow() {
        // 场景：微信通话刚挂断，桌面前台活动窗口在后，后台高 layer 的微信窗口仍在列表里
        val picked = WeChatUiLogic.pickForegroundWindowPkg(
            activeWindowPkgs = listOf("io.github.yaoiwi.anxinlauncher"),
            appWindowPkgs = listOf("com.tencent.mm"),
            isImePkg = { false },
        )
        assertEquals("io.github.yaoiwi.anxinlauncher", picked)
    }

    @Test
    fun pickForegroundWindowPkg_skipsBlankAndImeAndFallsBackGracefully() {
        val imeSkip = WeChatUiLogic.pickForegroundWindowPkg(
            activeWindowPkgs = listOf("", null, "com.sohu.inputmethod.sogou"),
            appWindowPkgs = listOf("com.tencent.mm"),
            isImePkg = { it.startsWith("com.sohu.inputmethod") },
        )
        assertEquals("com.tencent.mm", imeSkip)

        assertNull(WeChatUiLogic.pickForegroundWindowPkg(emptyList(), listOf(null, "  "), isImePkg = { false }))
    }

    @Test
    fun spanOverrideReplaceSerialization_dropsOldEntriesAndNormalizes() {
        // 备份里只有 com.new.app，替换后原先本地的 com.old.app 覆盖必须被清掉
        val backupRaw = mapOf(" com.new.app " to 1, "zero.key" to 0, " " to 2)
        val clean = ElderStartScreenLogic.sanitizeSpans(backupRaw)
        val encoded = ElderStartScreenLogic.formatSpans(clean)
        val parsed = ElderStartScreenLogic.parseSpans(encoded)
        assertEquals(mapOf("com.new.app" to 1), parsed)
        assertFalse("com.old.app" in parsed)
    }
}
