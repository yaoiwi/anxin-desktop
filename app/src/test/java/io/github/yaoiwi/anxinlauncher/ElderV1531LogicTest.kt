package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.15.31：Android 14+ 全屏提醒（USE_FULL_SCREEN_INTENT）权限检查与保活清单 */
class ElderV1531LogicTest {

    @Test
    fun needsFullScreenPrompt_onlyAndroid14PlusAndDenied() {
        // Android 13 及以下没有独立开关，不误报
        assertFalse(ElderKeepAlive.needsFullScreenPrompt(33, fullScreenAllowed = false))
        assertFalse(ElderKeepAlive.needsFullScreenPrompt(26, fullScreenAllowed = false))
        // Android 14+：已允许不提示，未允许才提示
        assertFalse(ElderKeepAlive.needsFullScreenPrompt(34, fullScreenAllowed = true))
        assertTrue(ElderKeepAlive.needsFullScreenPrompt(34, fullScreenAllowed = false))
        assertTrue(ElderKeepAlive.needsFullScreenPrompt(36, fullScreenAllowed = false))
    }

    @Test
    fun android14Checklist_includesFullScreenItemAndBlocksReadyWhenDenied() {
        val denied = ElderKeepAlive.Status(
            isDefaultHome = true,
            batteryIgnored = true,
            backgroundRestricted = false,
            notificationsOn = true,
            fullScreenIntentOn = false,
            fullScreenSettingAvailable = true,
        )
        val items = ElderKeepAlive.checklist(denied).associateBy { it.key }
        assertEquals(7, items.size)
        assertFalse(items.getValue("fullscreen").done)
        assertFalse(ElderKeepAlive.allReady(denied))
        assertTrue(ElderKeepAlive.summary(denied).contains("未开全屏提醒"))
        assertEquals(listOf("全屏提醒"), ElderHomeWarnings.issues(denied))

        val granted = denied.copy(fullScreenIntentOn = true)
        assertTrue(ElderKeepAlive.checklist(granted).first { it.key == "fullscreen" }.done)
        assertTrue(ElderKeepAlive.allReady(granted))
        assertFalse(ElderKeepAlive.summary(granted).contains("未开全屏提醒"))
        assertTrue(ElderHomeWarnings.issues(granted).isEmpty())
    }

    @Test
    fun android13AndBelow_hasNoFullScreenItemOrReminder() {
        val status = ElderKeepAlive.Status(
            isDefaultHome = true,
            batteryIgnored = true,
            backgroundRestricted = false,
            notificationsOn = true,
            fullScreenIntentOn = true,
            fullScreenSettingAvailable = false,
        )
        assertEquals(6, ElderKeepAlive.checklist(status).size)
        assertTrue(ElderKeepAlive.allReady(status))
        assertFalse(ElderHomeWarnings.issues(status).contains("全屏提醒"))
    }
}
