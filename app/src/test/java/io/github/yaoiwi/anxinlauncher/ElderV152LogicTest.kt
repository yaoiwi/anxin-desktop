package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderV152LogicTest {

    // ===== Bug 3：系统电话挂断回桌面标记持久化（进程在通话中被杀后仍能恢复） =====

    @Test
    fun persistedCall_restoredAfterProcessDeathAndClearedNormally() {
        val offhookAt = 1_800_000_000_000L
        val idleAt = offhookAt + 45 * 60_000L // 45 分钟长通话后挂断（内存实例早已可能被回收）
        assertTrue(ElderCallReturn.shouldReturnForPersistedCall(offhookAt, idleAt, enabled = true))
        assertFalse(ElderCallReturn.shouldReturnForPersistedCall(offhookAt, idleAt, enabled = false))
    }

    @Test
    fun persistedCall_rejectsMissingClockSkewOrUnreasonableDuration() {
        val offhookAt = 1_800_000_000_000L
        assertFalse(ElderCallReturn.shouldReturnForPersistedCall(0L, offhookAt + 10_000L, true))
        assertFalse(ElderCallReturn.shouldReturnForPersistedCall(-1L, offhookAt + 10_000L, true))
        // 系统时间回拨导致挂断时间早于接通时间：不触发
        assertFalse(ElderCallReturn.shouldReturnForPersistedCall(offhookAt, offhookAt - 1L, true))
        assertFalse(
            ElderCallReturn.shouldReturnForPersistedCall(
                offhookAt, offhookAt + ElderCallReturn.PERSISTED_CALL_MAX_MS + 1L, true,
            ),
        )
        assertTrue(
            ElderCallReturn.shouldReturnForPersistedCall(
                offhookAt, offhookAt + ElderCallReturn.PERSISTED_CALL_MAX_MS, true,
            ),
        )
    }

    @Test
    fun isLauncherCall_stillRequiresDialWithinTenMinutes() {
        val dialAt = 1_000_000L
        assertTrue(ElderCallReturn.isLauncherCall(dialAt, dialAt + 5_000L, true))
        assertFalse(ElderCallReturn.isLauncherCall(dialAt, dialAt + ElderCallReturn.DIAL_LINK_MS + 1L, true))
        assertFalse(ElderCallReturn.isLauncherCall(0L, dialAt, true))
        assertFalse(ElderCallReturn.isLauncherCall(dialAt, dialAt + 5_000L, false))
    }

    // ===== Bug 4：配置清单 headline 建议项缺项数不把必要缺项算进去 =====

    private fun baseInput() = ElderHealthCheck.Input(
        permissionGranted = 6, permissionTotal = 6,
        keepAlive = ElderKeepAlive.Status(
            isDefaultHome = true, batteryIgnored = true,
            backgroundRestricted = false, notificationsOn = true,
        ),
        accessibilityOn = true,
        wechatInstalled = true, wechatVersion = "8.0.50",
        lastBackupAtMs = 1_800_000_000_000L, hasBackupData = true,
        pinEnabled = true, wizardDone = true, nowMs = 1_800_000_000_000L,
    )

    @Test
    fun checklist_headlineSeparatesEssentialAndRecommendedCounts() {
        // 缺「常用联系人」1 项必要项，建议项全齐：建议项还差应为 0 而不是 1
        val cl1 = buildFamilyChecklist(baseInput(), contactCount = 0, canOpenDialer = true)
        assertEquals(1, cl1.essentialTotal - cl1.essentialDone)
        assertEquals(0, cl1.recPendingCount)
        assertEquals("必要设置 1/2 已完成 · 建议项还差 0 项", cl1.headline)

        // 缺必要「常用联系人」+ 关掉 PIN 让建议项缺 1 项：建议项还差必须是 1 而不是 pendingCount(2)
        val inputPinOff = baseInput().copy(pinEnabled = false)
        val cl2 = buildFamilyChecklist(inputPinOff, contactCount = 0, canOpenDialer = true)
        assertTrue(cl2.essentialDone < cl2.essentialTotal)
        assertTrue(cl2.recPendingCount > 0)
        assertEquals(
            "必要设置 ${cl2.essentialDone}/${cl2.essentialTotal} 已完成 · 建议项还差 ${cl2.recPendingCount} 项",
            cl2.headline,
        )
        assertTrue(cl2.recPendingCount < cl2.pendingCount)
        assertEquals("必要 ${cl2.essentialDone}/${cl2.essentialTotal} · 建议还差 ${cl2.recPendingCount} 项", cl2.summaryText)
    }

    @Test
    fun checklist_summaryTextAndLineConsistent() {
        val inputPinOff = baseInput().copy(pinEnabled = false)
        val cl = buildFamilyChecklist(inputPinOff, contactCount = 0, canOpenDialer = true)
        assertTrue(cl.summaryText.contains("建议还差 ${cl.recPendingCount} 项"))
        assertTrue(cl.summaryLine.contains("建议项还差 ${cl.recPendingCount} 项"))
    }

    // ===== Bug 2：前台包名为 null（锁屏/过渡帧）在状态机层绝不累计挂断 =====

    @Test
    fun wxReturn_nullForegroundResetsMissingCountAndKeepsWatching() {
        val t = ElderCallReturn.WxCallReturnTracker(confirmMissingTicks = 3)
        t.markEnteredCall()
        t.step(100, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true)
        t.step(200, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true)
        // 第 3 帧前台包名变成 null（不能伪造为微信）-> 清零计数、不触发挂断
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
            t.step(300, null, "own", inCall = false, isNeutralWindow = false, enabled = true, uiReadable = false),
        )
        repeat(2) { i ->
            assertEquals(
                ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
                t.step(400L + i * 100L, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
            )
        }
        assertTrue(t.active)
    }
}
