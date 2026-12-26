package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ElderV154LogicTest {

    @Test
    fun defaultHomeStyle_isWindowsTilesForFreshInstallAndLegacyBackup() {
        assertEquals(1, ElderGuard.DEFAULT_HOME_STYLE)
        assertEquals(ElderGuard.DEFAULT_HOME_STYLE, ElderBackup.PrefsSnapshot().homeStyle)

        val legacy = ElderBackup.parse(
            JSONObject()
                .put("type", ElderBackup.BACKUP_TYPE)
                .put("version", 8)
                .put("prefs", JSONObject())
                .toString(),
        )!!
        assertEquals(ElderGuard.DEFAULT_HOME_STYLE, legacy.prefs.homeStyle)
    }

    @Test
    fun overlapBands_mergesNestedMasonryIntervalsIntoDisjointBands() {
        // 2×2 大方块 (0..206) 与同顶宽条 (0..100)、右侧回填小方 (106..206)：旧的按 y 分组会得到重叠的 (0,200)/(106,206)
        val bands = ElderStartScreenLogic.overlapBands(
            listOf(0f to 200f, 0f to 100f, 106f to 206f, 212f to 312f),
        )
        assertEquals(listOf(0f to 206f, 212f to 312f), bands)
        assertEquals(emptyList<Pair<Float, Float>>(), ElderStartScreenLogic.overlapBands(emptyList()))
        // 非法/反向区间安全丢弃
        assertEquals(listOf(10f to 20f), ElderStartScreenLogic.overlapBands(listOf(10f to 20f, 30f to 20f)))
    }

    @Test
    fun verticalBands_realMixedMosaicLayoutProducesNonOverlappingBands() {
        val keys = listOf(
            ElderGuard.ACTION_DIAL,
            ElderGuard.ACTION_FAMILY,
            ElderGuard.ACTION_TODAY,
            "com.tencent.mm",
            ElderGuard.ACTION_CAMERA,
            ElderGuard.ACTION_TORCH,
        )
        val (boxes, _) = ElderStartScreenLogic.layoutBoxes(
            keys = keys,
            sizeMode = ElderStartScreenLogic.SIZE_MIXED,
            containerWidthDp = 328f,
        )
        val bands = ElderStartScreenLogic.verticalBands(boxes)
        assertTrue(bands.isNotEmpty())
        for (i in 1 until bands.size) {
            assertTrue("相邻行带不应重叠: ${bands[i - 1]} vs ${bands[i]}", bands[i].first >= bands[i - 1].second - 0.5f)
        }
        // 对真实拼图做 peek 微调，结果高度为正且不超过原视口
        val peek = ElderStartScreenLogic.peekViewportHeightDp(240f, bands)
        assertTrue(peek > 0f && peek <= 240f)
    }

    @Test
    fun nonWindowsClockSp_keepsBaseOnWideScreensAndShrinksWhenTight() {
        assertEquals(58f, ElderStartScreenLogic.nonWindowsClockSp(58, 340, 1.0f, true), 0.01f)
        val tight = ElderStartScreenLogic.nonWindowsClockSp(58, 260, 1.6f, true)
        assertTrue(tight < 58f && tight >= 28f)
        val noWeather = ElderStartScreenLogic.nonWindowsClockSp(58, 260, 1.6f, false)
        assertTrue(noWeather >= tight)
    }

    @Test
    fun sosCooldown_blocksOnlyShortWindowAndDoesNotCancelOtherStates() {
        val last = 1_800_000_000_000L
        assertFalse(ElderSosSms.isWithinResendCooldown(0L, last))
        assertTrue(ElderSosSms.isWithinResendCooldown(last, last + 5_000L))
        assertFalse(ElderSosSms.isWithinResendCooldown(last, last + ElderSosSms.RESEND_COOLDOWN_MS))
        // 系统时间回拨时不进入冷却
        assertFalse(ElderSosSms.isWithinResendCooldown(last, last - 1_000L))
        val st = ElderSosSms.resendCooldownStatus()
        assertFalse(st.isError)
        assertTrue(st.text.contains("不重复"))
    }

    @Test
    fun sosLocationFreshness_marksStaleCoordinatesWithUpdateTime() {
        val fix = 1_800_000_000_000L
        val fresh = ElderSosSms.formatLocationWithFreshness(31.2, 121.5, fix, fix + 10 * 60_000L)
        assertEquals(ElderSosSms.formatLocation(31.2, 121.5), fresh)

        val stale = ElderSosSms.formatLocationWithFreshness(31.2, 121.5, fix, fix + 2 * 60 * 60_000L)
        assertTrue(stale.startsWith(ElderSosSms.formatLocation(31.2, 121.5)))
        assertTrue(stale.contains("更新于") && stale.contains("可能不是最新位置"))
    }

    @Test
    fun callWaitingRinging_doesNotClearActiveCallTracking() {
        // 通话中（OFFHOOK）或已有持久化接通记录时的响铃属于呼叫等待，不能清标记
        assertFalse(ElderCallReturn.shouldClearTrackingOnRinging("OFFHOOK", 0L))
        assertFalse(ElderCallReturn.shouldClearTrackingOnRinging("RINGING", 1_800_000_000_000L))
        // 普通空闲态新来电才清理残留拨号标记
        assertTrue(ElderCallReturn.shouldClearTrackingOnRinging("RINGING", 0L))
        assertTrue(ElderCallReturn.shouldClearTrackingOnRinging(null, 0L))
    }

    @Test
    fun wxReturnTrackerCallDetection_ignoresChatHistoryBubbles() {
        // 挂断后聊天页残留的系统提示/聊天文字不再让追踪器以为还在通话
        assertFalse(
            WeChatUiLogic.isInCallForReturnTracker(
                listOf("对方已拒绝", "妈妈", "怎么挂断了", "14:25"),
                hasHangupButton = false,
            )
        )
        // 呼叫中的短状态文案与精确挂断按钮仍能识别
        assertTrue(WeChatUiLogic.isInCallForReturnTracker(listOf("正在呼叫…"), hasHangupButton = false))
        assertTrue(WeChatUiLogic.isInCallForReturnTracker(listOf("等待对方接听"), hasHangupButton = false))
        assertTrue(WeChatUiLogic.isInCallForReturnTracker(listOf("01:23"), hasHangupButton = true))
    }
}
