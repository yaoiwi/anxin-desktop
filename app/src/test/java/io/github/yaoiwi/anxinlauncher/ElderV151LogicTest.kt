package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ElderV151LogicTest {

    // ===== 1. 系统电话挂断防拽回：实时前台优先，旧缓存丢弃 =====

    @Test
    fun callEndForeground_liveWinsAndStaleCacheIgnored() {
        val own = "io.github.yaoiwi.anxinlauncher"
        // 实时读到用户已切到抖音：即使缓存里还是微信，也按抖音处理（不拽回）
        val liveDouyin = ElderCallReturn.resolveCallEndForeground("com.ss.android.ugc.aweme", "com.tencent.mm", 500L)
        assertEquals("com.ss.android.ugc.aweme", liveDouyin)
        assertFalse(ElderCallReturn.shouldPullHomeForCallEnd(liveDouyin, own))

        // 实时读取过渡帧为 null：3 秒内的缓存可以用
        assertEquals(
            "com.tencent.mm",
            ElderCallReturn.resolveCallEndForeground(null, "com.tencent.mm", 3_000L),
        )
        // 超过 3 秒的旧缓存（典型：几分钟前微信留下的包名）不再用于防拽回，按未知处理 -> 回桌面
        assertEquals(null, ElderCallReturn.resolveCallEndForeground(null, "com.tencent.mm", 3_001L))
        assertEquals(null, ElderCallReturn.resolveCallEndForeground(" ", "com.tencent.mm", -5L))
        val fallbackUnknown = ElderCallReturn.resolveCallEndForeground(null, "com.tencent.mm", 60_000L)
        assertTrue(ElderCallReturn.shouldPullHomeForCallEnd(fallbackUnknown, own))
        assertTrue(ElderCallReturn.shouldPullHomeForCallEnd(ElderCallReturn.resolveCallEndForeground("com.android.incallui", null, 0L), own))
    }

    // ===== 2. 微信通话挂断防误拉回 + 来电进入观察 =====

    @Test
    fun floatingWindowWidthBoundary() {
        assertTrue(ElderCallReturn.isFloatingWindowWidth(500, 1000))
        assertFalse(ElderCallReturn.isFloatingWindowWidth(600, 1000))
        assertFalse(ElderCallReturn.isFloatingWindowWidth(0, 1000))
        assertFalse(ElderCallReturn.isFloatingWindowWidth(300, 0))
    }

    @Test
    fun wxReturn_defaultSevenSecondsConfirmBeforePullHome() {
        val t = ElderCallReturn.WxCallReturnTracker() // 默认 7 次
        t.markEnteredCall()
        assertTrue(t.active)
        repeat(6) { i ->
            assertEquals(
                ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
                t.step(1_000L + i * 1_000L, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
            )
        }
        assertTrue(t.active)
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.RETURN_HOME,
            t.step(7_000L, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )
        assertFalse(t.active)
    }

    @Test
    fun wxReturn_unreadableOrFloatingWindowResetsMissingCountNeverFalsePull() {
        val t = ElderCallReturn.WxCallReturnTracker(confirmMissingTicks = 3)
        t.markEnteredCall()
        // 连续 2 帧非通话，第 3 帧读不到文字：不能触发，并且计数清零
        t.step(100, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true)
        t.step(200, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true)
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
            t.step(300, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true, uiReadable = false),
        )
        // 清零后重新计数：400->1、500->2 都还在观察（若未清零，400 就已到 3 触发），600->3 才确认挂断
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
            t.step(400, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
            t.step(500, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.RETURN_HOME,
            t.step(600, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )
        assertFalse(t.active)

        // 悬浮小窗即使没识别到挂断按钮文字也不算挂断
        val t2 = ElderCallReturn.WxCallReturnTracker(confirmMissingTicks = 2)
        t2.markEnteredCall()
        repeat(10) { i ->
            assertEquals(
                ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
                t2.step(1_000L + i * 1_000L, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true, uiReadable = true, isFloatingWindow = true),
            )
        }
        assertTrue(t2.active)
        // 切去第三方 App 依然立即结束不拽回
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.STOP_TRACKING,
            t2.step(20_000L, "com.ss.android.ugc.aweme", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )
        assertFalse(t2.active)
    }

    @Test
    fun activeWeChatCallDetection_requiresHangupControl() {
        // 通话中：可点击挂断 + 计时文本
        assertTrue(WeChatUiLogic.looksLikeActiveWeChatCall(listOf("儿子", "12:34"), hasHangupButton = true))
        assertTrue(WeChatUiLogic.looksLikeActiveWeChatCall(listOf("正在呼叫"), hasHangupButton = true))
        // 聊天消息提到“挂断”但没有可点击挂断按钮 -> 不识别为通话中
        assertFalse(WeChatUiLogic.looksLikeActiveWeChatCall(listOf("妈，刚才怎么挂断了呢", "12:34"), hasHangupButton = false))
        assertFalse(WeChatUiLogic.looksLikeActiveWeChatCall(listOf("别挂断"), hasHangupButton = false))
        // 来电响铃页（接听/拒绝，尚未接通）-> 不进入挂断观察
        assertFalse(WeChatUiLogic.looksLikeActiveWeChatCall(listOf("儿子来电", "接听", "拒绝"), hasHangupButton = false))
    }

    // ===== 3. 无障碍开关/连接分离与重连宽限期 =====

    @Test
    fun reconnectGrace_coversBootProcessStartAndPackageUpdate() {
        val grace = ElderHomeWarnings.RECONNECT_GRACE_MS
        assertTrue(ElderHomeWarnings.isWithinReconnectGrace(msSinceBoot = 30_000, msSinceProcessStart = 400_000, msSinceUpdate = 900_000))
        assertTrue(ElderHomeWarnings.isWithinReconnectGrace(msSinceBoot = 900_000, msSinceProcessStart = 10_000, msSinceUpdate = 900_000))
        assertTrue(ElderHomeWarnings.isWithinReconnectGrace(msSinceBoot = 900_000, msSinceProcessStart = 400_000, msSinceUpdate = 60_000))
        assertFalse(ElderHomeWarnings.isWithinReconnectGrace(msSinceBoot = grace, msSinceProcessStart = grace, msSinceUpdate = grace))
        assertFalse(ElderHomeWarnings.isWithinReconnectGrace(msSinceBoot = -1, msSinceProcessStart = grace + 1, msSinceUpdate = -1))
    }

    @Test
    fun serviceWarnings_silentInGraceAndNeverSaysClosedBySystemWhenSwitchOn() {
        // 宽限期内开关开着但没连上 -> 不提示
        val inGrace = ElderHomeWarnings.serviceWarnings(true, true, false, false, true, inReconnectGrace = true)
        assertTrue(inGrace.isEmpty())
        // 过了宽限期仍没连上 -> 文案如实说“暂未连上（开关仍开着）”，不再说“被系统关闭”
        val afterGrace = ElderHomeWarnings.serviceWarnings(true, true, false, false, true, inReconnectGrace = false)
        assertEquals(1, afterGrace.size)
        assertTrue(afterGrace[0].text.contains("暂未连上"))
        assertFalse(afterGrace[0].text.contains("被系统关闭"))
        // 开关已关（不在 enabledInSettings）-> 首页不啰嗦，配置清单负责
        assertTrue(ElderHomeWarnings.serviceWarnings(true, false, false, false, true, inReconnectGrace = false).isEmpty())
    }

    @Test
    fun checklist_switchOnReconnectingIsNotListedAsMissing() {
        val now = 1_800_000_000_000L
        val inputOnConnecting = ElderHealthCheck.Input(
            permissionGranted = 6, permissionTotal = 6,
            keepAlive = ElderKeepAlive.Status(true, true, false, true),
            accessibilityOn = true, accessibilityConnecting = true,
            wechatInstalled = true, wechatVersion = "8.0.50",
            lastBackupAtMs = now, hasBackupData = false,
            pinEnabled = true, wizardDone = true, nowMs = now,
        )
        val report = ElderHealthCheck.build(inputOnConnecting)
        val accItem = report.items.first { it.key == "accessibility" }
        assertTrue(accItem.ok)
        assertTrue(accItem.detail.contains("重连"))
        val cl = buildFamilyChecklist(inputOnConnecting, contactCount = 2, canOpenDialer = true)
        assertTrue(cl.recommended.none { it.key == "accessibility" && !it.ok })
        assertTrue(cl.doneItems.any { it.key == "accessibility" })

        val inputOff = inputOnConnecting.copy(accessibilityOn = false, accessibilityConnecting = false)
        assertTrue(buildFamilyChecklist(inputOff, 2, true).recommended.any { it.key == "accessibility" && !it.ok })
    }

    // ===== 4. 天气冷热雨雪分级与更新时间行 =====

    private fun reading(temp: Int, code: Int) = ElderWeatherLogic.WeatherReading(
        cityKey = "330100", cityName = "杭州市", lat = 30.27, lon = 120.15,
        tempC = temp, code = code, text = ElderWeatherLogic.weatherText(code),
        highC = temp + 5, lowC = temp - 5, fetchedAtMs = 1L,
    )

    @Test
    fun weatherTempEmphasis_hotColdPrecipRules() {
        assertEquals(ElderWeatherLogic.TempEmphasis.HOT, ElderWeatherLogic.tempEmphasis(reading(35, 0)))
        assertEquals(ElderWeatherLogic.TempEmphasis.HOT, ElderWeatherLogic.tempEmphasis(reading(38, 61)))
        assertEquals(ElderWeatherLogic.TempEmphasis.NONE, ElderWeatherLogic.tempEmphasis(reading(34, 0)))
        assertEquals(ElderWeatherLogic.TempEmphasis.COLD, ElderWeatherLogic.tempEmphasis(reading(0, 0)))
        assertEquals(ElderWeatherLogic.TempEmphasis.COLD, ElderWeatherLogic.tempEmphasis(reading(-3, 71)))
        assertEquals(ElderWeatherLogic.TempEmphasis.PRECIP, ElderWeatherLogic.tempEmphasis(reading(20, 61)))
        assertEquals(ElderWeatherLogic.TempEmphasis.PRECIP, ElderWeatherLogic.tempEmphasis(reading(20, 95)))
        assertEquals(ElderWeatherLogic.TempEmphasis.NONE, ElderWeatherLogic.tempEmphasis(reading(20, 45)))
        assertEquals(ElderWeatherLogic.TempEmphasis.NONE, ElderWeatherLogic.tempEmphasis(reading(20, 2)))
        assertEquals("2°晴", ElderWeatherLogic.compactPrimaryLine(reading(2, 0)))
    }

    @Test
    fun weatherUpdateStatusLine_successFailureAndEmpty() {
        val cal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 26, 12, 0, 0) }
        val now = cal.timeInMillis
        cal.add(Calendar.MINUTE, -30)
        val earlier = cal.timeInMillis

        val okLine = ElderWeatherLogic.updateStatusLine(earlier, lastAttemptFailed = false, nowMs = now)
        assertTrue(okLine.contains("上次更新：今天"))
        assertTrue(okLine.contains("来源 Open-Meteo"))

        val failLine = ElderWeatherLogic.updateStatusLine(earlier, lastAttemptFailed = true, nowMs = now)
        assertTrue(failLine.contains("最近刷新失败，显示缓存"))
        assertTrue(failLine.startsWith("上次更新："))

        val emptyLine = ElderWeatherLogic.updateStatusLine(0L, lastAttemptFailed = true, nowMs = now)
        assertTrue(emptyLine.contains("还没有成功更新过天气"))
    }

    // ===== 5. 顶部时间+天气防挤自适应规格 =====

    @Test
    fun startHeaderSpec_adaptsToWidthAndFontScaleWithoutOverflow() {
        val normal = ElderStartScreenLogic.startHeaderSpec(380, 1.0f, hasWeather = true)
        assertEquals(44f, normal.timeSp)
        assertFalse(normal.hideWeatherRange)
        assertFalse(normal.compactWeatherText)

        val narrow = ElderStartScreenLogic.startHeaderSpec(330, 1.0f, hasWeather = true)
        assertTrue(narrow.timeSp <= 40f)
        assertTrue(narrow.weatherMaxWidthDp <= 112)

        val largeFont = ElderStartScreenLogic.startHeaderSpec(400, 1.45f, hasWeather = true)
        assertTrue(largeFont.compactWeatherText && largeFont.hideWeatherRange)
        assertTrue(largeFont.timeSp <= 36f)

        val noWeather = ElderStartScreenLogic.startHeaderSpec(400, 1.0f, hasWeather = false)
        assertEquals(50f, noWeather.timeSp)

        // 矩阵不变量：时间估算宽度 + 天气最大宽 + 设置按钮(46dp) 不超过可用宽
        for (w in 280..480 step 10) {
            for (s in listOf(1.0f, 1.19f, 1.2f, 1.39f, 1.4f, 1.5f, 1.8f, 2.0f)) {
                val spec = ElderStartScreenLogic.startHeaderSpec(w, s, hasWeather = true)
                val estTimeDp = spec.timeSp * s * 2.7f
                assertTrue(
                    "w=$w scale=$s est=$estTimeDp weather=${spec.weatherMaxWidthDp} spec=$spec",
                    estTimeDp + spec.weatherMaxWidthDp + 46f <= w + 0.5f,
                )
            }
        }
    }
}
