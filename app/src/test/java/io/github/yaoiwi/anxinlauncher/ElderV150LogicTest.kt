package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ElderV150LogicTest {

    private val sampleCitiesJson = """
        {"v":1,"rows":[
          [110000,1,39.90,116.40,0,"北京市"],
          [110100,2,39.90,116.40,110000,"北京市"],
          [110105,3,39.92,116.44,110100,"朝阳区"],
          [220000,1,43.88,125.32,0,"吉林省"],
          [220100,2,43.88,125.32,220000,"长春市"],
          [220104,3,43.85,125.30,220100,"朝阳区"],
          [330000,1,30.27,120.15,0,"浙江省"],
          [330100,2,30.27,120.15,330000,"杭州市"],
          [330106,3,30.26,120.13,330100,"西湖区"],
          [230100,2,45.80,126.53,230000,"哈尔滨市"],
          [810000,1,22.32,114.17,0,"中国香港"]
        ]}
    """.trimIndent()

    private fun idx(): ElderCityIndex = ElderCityIndex.parse(sampleCitiesJson)

    @Test
    fun cityIndex_shortSuffixAliasAndTypo() {
        val c = idx()
        assertEquals("朝阳区", c.search("朝阳", 5).firstOrNull { it.adcode == 110105 }?.name)
        assertEquals("朝阳", c.search("朝阳", 5).firstOrNull { it.adcode == 110105 }?.shortName)
        assertEquals("北京市", c.search("北京", 5).firstOrNull { it.level == 1 }?.name)
        // 地级市同名时排在前（level 2 优先）
        val bjList = c.search("北京", 5)
        assertTrue(bjList.isNotEmpty())
        // 别名：哈市 → 哈尔滨
        assertEquals(230100, c.search("哈市", 5).firstOrNull()?.adcode)
        // 错别字容错：杭洲 → 杭州
        assertEquals(330100, c.search("杭洲", 5).firstOrNull()?.adcode)
        // 港澳台规范名
        assertTrue(c.search("中国香港", 5).any { it.adcode == 810000 })
    }

    @Test
    fun cityIndex_contextDisambiguationPrefersMatchingParent() {
        // 北京朝阳 应把北京朝阳区排在长春朝阳区前面
        val res = idx().search("北京朝阳", 10)
        assertTrue(res.isNotEmpty())
        assertEquals(110105, res.first().adcode)
        // 加了「北京」消歧后，长春同名朝阳区不应混入前列干扰（即使保留也必须排在北京之后）
        val bjIdx = res.indexOfFirst { it.adcode == 110105 }
        val ccIdx = res.indexOfFirst { it.adcode == 220104 }
        assertTrue(ccIdx == -1 || bjIdx < ccIdx)
        // 单独搜「朝阳」时两地都能搜到
        val both = idx().search("朝阳", 10)
        assertTrue(both.any { it.adcode == 110105 } && both.any { it.adcode == 220104 })

        val hz = idx().search("杭州西湖", 10)
        assertEquals(330106, hz.firstOrNull()?.adcode)

        // 空格分词「浙江 杭州」
        val sp = idx().search("浙江 杭州", 10)
        assertTrue(sp.any { it.adcode == 330100 })
    }

    @Test
    fun realAssetsCityIndex_loadsAndFindsCommonCities() {
        val f = File("src/main/assets/elder_cities.json")
        assertTrue("城市字典资产存在", f.exists())
        val real = ElderCityIndex.parse(f.readText())
        assertTrue(real.size >= 3000)
        assertTrue(real.search("北京", 5).isNotEmpty())
        assertEquals("杭州市", real.search("杭州", 5).firstOrNull { it.adcode == 330100 }?.name)
        assertTrue(real.search("深圳", 5).isNotEmpty())
        assertEquals(330100, real.byAdcode(330100)?.adcode)
    }

    @Test
    fun wmoWeatherText_coversCommonCodes() {
        assertEquals("晴", ElderWeatherLogic.weatherText(0))
        assertEquals("多云", ElderWeatherLogic.weatherText(2))
        assertEquals("阴", ElderWeatherLogic.weatherText(3))
        assertEquals("小雨", ElderWeatherLogic.weatherText(61))
        assertEquals("中雪", ElderWeatherLogic.weatherText(73))
        assertEquals("雷阵雨", ElderWeatherLogic.weatherText(95))
        assertEquals("雾", ElderWeatherLogic.weatherText(45))
    }

    @Test
    fun openMeteoParser_parsesCurrentAndDailyAndCacheRoundTrip() {
        val json = """
            {"latitude":39.9,"longitude":116.4,
             "current":{"time":"2026-12-26T07:30","temperature_2m":-1.6,"weather_code":1},
             "daily":{"time":["2026-12-26"],"temperature_2m_max":[3.2],"temperature_2m_min":[-8.4]}}
        """.trimIndent()
        val r = ElderWeatherLogic.parseOpenMeteo(json, "110000", "北京市", 39.9, 116.4, 1_000_000L)
        assertNotNull(r)
        assertEquals(-2, r!!.tempC)
        assertEquals("少云", r.text)
        assertEquals(3, r.highC)
        assertEquals(-8, r.lowC)
        assertEquals("-2° 少云", ElderWeatherLogic.primaryLine(r))
        assertEquals("-8° ~ 3°", ElderWeatherLogic.rangeLine(r))

        val restored = ElderWeatherLogic.fromCacheJson(ElderWeatherLogic.toCacheJson(r))
        assertNotNull(restored)
        assertEquals(r.cityKey, restored!!.cityKey)
        assertEquals(r.tempC, restored.tempC)
        assertEquals(r.highC, restored.highC)
        assertTrue(restored.fromCache)

        assertNull(ElderWeatherLogic.parseOpenMeteo("""{"current":{}}""", "1", "x", 1.0, 1.0, 1L))
        assertNull(ElderWeatherLogic.fromCacheJson("not json"))
        assertTrue(ElderWeatherLogic.buildUrl(39.9, 116.4).contains("api.open-meteo.com/v1/forecast"))
        assertTrue(ElderWeatherLogic.buildUrl(39.9, 116.4).contains("Asia%2FShanghai"))
    }

    @Test
    fun refreshPolicy_respectsTtlAndBackoff() {
        val now = 100_000_000L
        assertTrue(ElderWeatherLogic.shouldRefresh(now, 0L, 0L, force = false))
        assertFalse(ElderWeatherLogic.shouldRefresh(now, now - 10 * 60_000L, 0L, force = false))
        assertTrue(ElderWeatherLogic.shouldRefresh(now, now - 31 * 60_000L, 0L, force = false))
        assertTrue(ElderWeatherLogic.shouldRefresh(now, now, now + 60_000L, force = true))

        assertEquals(1 * 60_000L, ElderWeatherLogic.backoffDelayMs(1))
        assertEquals(5 * 60_000L, ElderWeatherLogic.backoffDelayMs(2))
        assertEquals(15 * 60_000L, ElderWeatherLogic.backoffDelayMs(3))
        assertEquals(15 * 60_000L, ElderWeatherLogic.backoffDelayMs(10))
    }

    @Test
    fun backupV9_roundTripsWeatherAndLegacyDefaults() {
        val base = ElderBackup.BackupData(
            tiles = listOf(ElderGuard.ACTION_DIAL),
            labels = emptyMap(),
            infoCard = ElderInfoCard(),
            family = emptyList(),
            prefs = ElderBackup.PrefsSnapshot(
                weatherEnabled = true,
                weatherCityCode = 330100,
                weatherCityName = "杭州市",
                weatherCityLat = 30.27,
                weatherCityLon = 120.15,
            ),
        )
        val json = ElderBackup.build(base, "2026-12-26 07:40").toString()
        assertEquals(9, ElderBackup.BACKUP_VERSION)
        val parsed = ElderBackup.parse(json)!!
        assertTrue(parsed.prefs.weatherEnabled)
        assertEquals(330100, parsed.prefs.weatherCityCode)
        assertEquals("杭州市", parsed.prefs.weatherCityName)
        assertEquals(30.27, parsed.prefs.weatherCityLat, 0.0001)

        // 模拟 v8 老备份：去掉 weather 字段后仍能解析且天气默认关闭
        val root = org.json.JSONObject(json)
        val prefsObj = root.getJSONObject("prefs")
        prefsObj.remove("weatherEnabled")
        prefsObj.remove("weatherCityCode")
        prefsObj.remove("weatherCityName")
        prefsObj.remove("weatherCityLat")
        prefsObj.remove("weatherCityLon")
        root.put("version", 8)
        val legacy = ElderBackup.parse(root.toString())!!
        assertFalse(legacy.prefs.weatherEnabled)
        assertEquals(0, legacy.prefs.weatherCityCode)
    }

    @Test
    fun wxCallReturn_hangUpAfterLauncherCallReturnsHomeOnce() {
        val t = ElderCallReturn.WxCallReturnTracker(confirmMissingTicks = 3)
        // 未进入过呼叫页，即使微信不在呼叫页也不动作
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.STOP_TRACKING,
            t.step(1000, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )
        t.markEnteredCall()
        // 通话中持续观察
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
            t.step(2000, "com.tencent.mm", "own", inCall = true, isNeutralWindow = false, enabled = true),
        )
        // 挂断回到聊天页：前 2 次观察不拉，第 3 次拉回
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
            t.step(5000, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
            t.step(6000, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.RETURN_HOME,
            t.step(7000, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )
        assertFalse(t.active)
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.STOP_TRACKING,
            t.step(8000, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )
    }

    @Test
    fun wxCallReturn_transientMissingAndNeutralWindowsDoNotFalseTrigger() {
        val t = ElderCallReturn.WxCallReturnTracker(confirmMissingTicks = 3)
        t.markEnteredCall()
        // 消失 2 次后通话特征恢复，计数清零
        t.step(1000, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true)
        t.step(2000, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true)
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
            t.step(3000, "com.tencent.mm", "own", inCall = true, isNeutralWindow = false, enabled = true),
        )
        // 权限弹窗/输入法遮挡不累计
        repeat(5) {
            assertEquals(
                ElderCallReturn.WxCallReturnTracker.Action.KEEP_WATCHING,
                t.step(4000L + it, "com.miui.securitycenter", "own", inCall = false, isNeutralWindow = true, enabled = true),
            )
        }
        assertTrue(t.active)
    }

    @Test
    fun wxCallReturn_neverDragsBackWhenUserSwitchesAppOrPressesHomeOrDisables() {
        // 1) 用户挂断前切到别的第三方 App：立即结束追踪，后续回到微信聊天页也不拉
        val t1 = ElderCallReturn.WxCallReturnTracker()
        t1.markEnteredCall()
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.STOP_TRACKING,
            t1.step(1000, "com.example.game", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.STOP_TRACKING,
            t1.step(10_000, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )

        // 2) 老人自己按 Home 回桌面：已经在桌面，不再拉也不继续观察
        val t2 = ElderCallReturn.WxCallReturnTracker()
        t2.markEnteredCall()
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.STOP_TRACKING,
            t2.step(1000, "own", "own", inCall = false, isNeutralWindow = false, enabled = true),
        )

        // 3) 开关关闭：停止
        val t3 = ElderCallReturn.WxCallReturnTracker()
        t3.markEnteredCall()
        assertEquals(
            ElderCallReturn.WxCallReturnTracker.Action.STOP_TRACKING,
            t3.step(1000, "com.tencent.mm", "own", inCall = false, isNeutralWindow = false, enabled = false),
        )
        assertFalse(t3.active)
    }

    @Test
    fun systemCallEndForegroundGuard() {
        val own = "io.github.yaoiwi.anxinlauncher"
        assertTrue(ElderCallReturn.shouldPullHomeForCallEnd(null, own))
        assertTrue(ElderCallReturn.shouldPullHomeForCallEnd(own, own))
        assertTrue(ElderCallReturn.shouldPullHomeForCallEnd("com.android.incallui", own))
        assertTrue(ElderCallReturn.shouldPullHomeForCallEnd("com.miui.dialer", own))
        assertFalse(ElderCallReturn.shouldPullHomeForCallEnd("com.ss.android.ugc.aweme", own))
        assertFalse(ElderCallReturn.shouldPullHomeForCallEnd("com.tencent.mobileqq", own))
    }

    private fun hcInput(now: Long, wxInstalled: Boolean, wxOk: Boolean) = ElderHealthCheck.Input(
        permissionGranted = 6,
        permissionTotal = 6,
        keepAlive = ElderKeepAlive.Status(
            isDefaultHome = false,
            batteryIgnored = false,
            backgroundRestricted = false,
            notificationsOn = true,
        ),
        accessibilityOn = wxOk,
        wechatInstalled = wxInstalled,
        wechatVersion = if (wxInstalled) "8.0.50" else "",
        lastBackupAtMs = now,
        hasBackupData = true,
        pinEnabled = true,
        wizardDone = true,
        nowMs = now,
    )

    @Test
    fun familyChecklist_essentialAndRecommendedAndHideUnusedWechat() {
        val now = 1_800_000_000_000L
        // 没有联系人、无默认桌面、无微信
        val c1 = buildFamilyChecklist(hcInput(now, wxInstalled = false, wxOk = false), contactCount = 0, canOpenDialer = true)
        assertEquals(2, c1.essentialTotal)
        assertFalse(c1.essentialReady)
        assertEquals("contacts", c1.essential.first { !it.ok }.key)
        assertTrue(c1.essential.any { it.key == "contacts" && it.actionLabel == "去添加" })
        assertTrue(c1.recommended.any { it.key == "defaultHome" && !it.ok })
        // 未安装微信：不出现在建议项里
        assertTrue(c1.recommended.none { it.key == "accessibility" || it.key == "wechat" })
        assertTrue(c1.summaryLine.contains("必要设置还差"))

        // 有联系人、可拨号、无微信：必要项全部就绪
        val c2 = buildFamilyChecklist(hcInput(now, wxInstalled = false, wxOk = false), contactCount = 2, canOpenDialer = true)
        assertTrue(c2.essentialReady)
        assertTrue(c2.summaryLine.contains("必要设置已齐"))

        // 装了微信但无障碍没开：建议项里出现 accessibility 缺项
        val c3 = buildFamilyChecklist(hcInput(now, wxInstalled = true, wxOk = false), contactCount = 2, canOpenDialer = true)
        assertTrue(c3.recommended.any { it.key == "accessibility" && !it.ok })
        assertEquals(c3.essential.count { it.ok } + c3.recommended.count { it.ok }, c3.doneItems.size)
        assertEquals(c3.essential.count { !it.ok } + c3.recommended.count { !it.ok }, c3.pendingCount)
    }

    @Test
    fun settingsSearch_findsWeatherAndChecklist() {
        assertTrue(ElderSettingsKeywords.WEATHER in ElderSettingsKeywords.LOOK_ROWS)
        val s = ElderSettingsSearch("天气")
        assertTrue(s.rowVisible(ElderSettingsKeywords.WEATHER, false))
        assertTrue(s.sectionVisible(ElderSettingsKeywords.TITLE_LOOK, ElderSettingsKeywords.LOOK_ROWS))

        val s2 = ElderSettingsSearch("家属配置清单")
        assertTrue(s2.rowVisible(ElderSettingsKeywords.HEALTH, false))
    }
}
