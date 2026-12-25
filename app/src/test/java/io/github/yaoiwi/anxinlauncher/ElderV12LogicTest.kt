package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** v0.12.0 纯逻辑单测：夜间勿扰 / 提醒语音 / 低电量 / 异常提示 / 短信报平安 / 亮度 / 挂断回桌面 / 备份 v6 */
class ElderV12LogicTest {
    private val shanghai = ZoneId.of("Asia/Shanghai")
    private val family = listOf(
        FamilyContact(id = "f1", name = "大女儿", phone = "13800138000", wechatName = "女儿"),
        FamilyContact(id = "f2", name = "儿子", phone = "13900139000", wechatName = "儿子"),
    )

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, shanghai).toInstant().toEpochMilli()

    @Test
    fun `夜间勿扰_时间边界与推迟到早上7点`() {
        assertFalse(ElderQuietHours.isQuietHour(21, true))
        assertTrue(ElderQuietHours.isQuietHour(22, true))
        assertTrue(ElderQuietHours.isQuietHour(0, true))
        assertTrue(ElderQuietHours.isQuietHour(6, true))
        assertFalse(ElderQuietHours.isQuietHour(7, true))
        assertFalse(ElderQuietHours.isQuietHour(23, false))

        val late = at(2026, 12, 25, 23, 30)
        assertEquals(at(2026, 12, 26, 7, 0), ElderQuietHours.deferToMorning(late, true, shanghai))
        val early = at(2026, 12, 26, 3, 15)
        assertEquals(at(2026, 12, 26, 7, 0), ElderQuietHours.deferToMorning(early, true, shanghai))
        val daytime = at(2026, 12, 25, 15, 0)
        assertEquals(daytime, ElderQuietHours.deferToMorning(daytime, true, shanghai))
        // 关闭夜间勿扰后不推迟
        assertEquals(late, ElderQuietHours.deferToMorning(late, false, shanghai))
    }

    @Test
    fun `提醒语音播报_药名与日程文案`() {
        assertEquals("该吃药了，请服用：降压药", ElderReminderSpeech.medText(listOf("降压药")))
        assertEquals("该吃药了，请服用：降压药、降糖药", ElderReminderSpeech.medText(listOf("降压药", "降糖药", "降压药")))
        assertEquals("还没确认吃药，请服用：降压药", ElderReminderSpeech.medText(listOf("降压药"), followUp = true))
        assertTrue(ElderReminderSpeech.medText(emptyList()).contains("该吃药了"))
        assertTrue(ElderReminderSpeech.medText(emptyList(), followUp = true).contains("还没确认"))

        assertEquals("日程提醒：复诊", ElderReminderSpeech.generalText(listOf("复诊")))
        assertEquals("日程提醒：复诊、缴费", ElderReminderSpeech.generalText(listOf("复诊", "缴费")))
        assertEquals("还有日程提醒没确认：复诊", ElderReminderSpeech.generalText(listOf("复诊"), followUp = true))
        assertTrue(ElderReminderSpeech.generalText(emptyList()).contains("日程提醒"))
    }

    @Test
    fun `低电量_分级与只升级时播报`() {
        assertEquals(0, ElderBattery.tier(50, false))
        assertEquals(1, ElderBattery.tier(20, false))
        assertEquals(1, ElderBattery.tier(11, false))
        assertEquals(2, ElderBattery.tier(10, false))
        assertEquals(0, ElderBattery.tier(5, true)) // 充电中不提醒
        assertEquals(0, ElderBattery.tier(-1, false))

        assertEquals(1 to true, ElderBattery.update(0, 20, false))
        assertEquals(1 to false, ElderBattery.update(1, 18, false))
        assertEquals(2 to true, ElderBattery.update(1, 10, false))
        assertEquals(2 to false, ElderBattery.update(2, 8, false))
        // 插电后重置，拔电再低会重新提醒
        assertEquals(0 to false, ElderBattery.update(2, 8, true))
        assertEquals(1 to true, ElderBattery.update(0, 19, false))
        assertEquals("电量不足，剩 18%，请充电", ElderBattery.bannerText(18, false))
        assertEquals("电量很低，只剩 9%，请马上充电", ElderBattery.bannerText(9, false))
        assertEquals("", ElderBattery.bannerText(18, true))
        assertTrue(ElderBattery.speechText(9, 2).contains("马上充电"))
    }

    @Test
    fun `异常提示条_仅保活缺项时出现`() {
        val ok = ElderKeepAlive.Status(true, true, false, true)
        assertTrue(ElderHomeWarnings.issues(ok).isEmpty())
        assertEquals("", ElderHomeWarnings.banner(emptyList()))
        val bad = ElderKeepAlive.Status(false, false, true, false)
        assertEquals(listOf("通知", "默认桌面", "电池优化", "后台限制"), ElderHomeWarnings.issues(bad))
        assertEquals(
            "还有 4 项没设置好（通知、默认桌面、电池优化、后台限制），点这里处理 ›",
            ElderHomeWarnings.banner(ElderHomeWarnings.issues(bad)),
        )
    }

    @Test
    fun `短信指令_只认短指令不误触`() {
        assertEquals(ElderRemoteSms.Command.STATUS, ElderRemoteSms.parseCommand("报平安"))
        assertEquals(ElderRemoteSms.Command.STATUS, ElderRemoteSms.parseCommand(" 报平安 "))
        assertEquals(ElderRemoteSms.Command.STATUS, ElderRemoteSms.parseCommand("#报平安！"))
        assertEquals(ElderRemoteSms.Command.STATUS, ElderRemoteSms.parseCommand("查状态"))
        assertEquals(ElderRemoteSms.Command.FIND, ElderRemoteSms.parseCommand("找手机"))
        assertEquals(ElderRemoteSms.Command.FIND, ElderRemoteSms.parseCommand("＃找手机！"))
        // 普通聊天 / 长短信 / 本应用自己的回复不触发
        assertNull(ElderRemoteSms.parseCommand("我今天下午去公园散步，顺便报平安"))
        assertNull(ElderRemoteSms.parseCommand("好的"))
        assertNull(ElderRemoteSms.parseCommand("【安心桌面】报平安\n电量：80%"))
        assertNull(ElderRemoteSms.parseCommand(""))
        assertNull(ElderRemoteSms.parseCommand(null))
    }

    @Test
    fun `短信报平安_拆分发送人与正文并匹配家人`() {
        val a = ElderRemoteSms.splitSenderAndBody("13800138000", "报平安")
        assertEquals(ElderRemoteSms.ParsedMessage("13800138000", "报平安"), a)
        val b = ElderRemoteSms.splitSenderAndBody("短信", "大女儿：找手机")
        assertEquals(ElderRemoteSms.ParsedMessage("大女儿", "找手机"), b)
        val c = ElderRemoteSms.splitSenderAndBody("大女儿", "今天天气不错")
        assertEquals(ElderRemoteSms.ParsedMessage("大女儿", "今天天气不错"), c)
        assertNull(ElderRemoteSms.splitSenderAndBody("大女儿", ""))

        assertEquals("f1", ElderRemoteSms.matchSender("13800138000", family)?.id)
        assertEquals("f1", ElderRemoteSms.matchSender("+86 138-0013-8000", family)?.id)
        assertEquals("f1", ElderRemoteSms.matchSender("大女儿", family)?.id)
        assertEquals("f2", ElderRemoteSms.matchSender("儿子", family)?.id)
        assertNull(ElderRemoteSms.matchSender("陌生人", family))
        assertNull(ElderRemoteSms.matchSender("13800000000", family))
        assertNull(ElderRemoteSms.matchSender("", family))
    }

    @Test
    fun `短信报平安_回复内容`() {
        val meds = listOf(
            ElderMed(id = "m1", name = "降压药", time = "08:00"),
            ElderMed(id = "m2", name = "降糖药", time = "18:00"),
        )
        val now = at(2026, 12, 25, 20, 30)
        val text = ElderRemoteSms.composeStatus(now, 78, false, meds, setOf("m1"), "幸福路 1 号")
        assertTrue(text.contains("电量：78%"))
        assertTrue(text.contains("已服 1 种"))
        assertTrue(text.contains("降糖药 18:00"))
        assertTrue(text.contains("家庭住址：幸福路 1 号"))
        // 充电中 / 没有药 / 全吃完了
        val charge = ElderRemoteSms.composeStatus(now, 66, true, emptyList(), emptySet(), "")
        assertTrue(charge.contains("正在充电"))
        assertTrue(charge.contains("今天没有吃药安排"))
        assertFalse(charge.contains("家庭住址"))
        val allTaken = ElderRemoteSms.composeStatus(now, 50, false, meds, setOf("m1", "m2"), "")
        assertTrue(allTaken.contains("已全部服用"))
    }

    @Test
    fun `屏幕亮度_按档循环`() {
        assertEquals(0.25f, ElderBrightness.next(null), 0.001f)
        assertEquals(0.50f, ElderBrightness.next(0.25f), 0.001f)
        assertEquals(0.75f, ElderBrightness.next(0.50f), 0.001f)
        assertEquals(1.0f, ElderBrightness.next(0.75f), 0.001f)
        assertEquals(0.25f, ElderBrightness.next(1.0f), 0.001f)
        assertEquals(0.50f, ElderBrightness.next(0.25f), 0.001f)
        assertEquals(1.0f, ElderBrightness.normalize(255), 0.001f)
        assertEquals(0.0f, ElderBrightness.normalize(0), 0.001f)
        assertEquals("50%", ElderBrightness.label(0.50f))
        assertEquals("100%", ElderBrightness.label(1.0f))
    }

    @Test
    fun `挂断回桌面_只在桌面拨号后接通才生效`() {
        val t0 = 1_000_000L
        assertTrue(ElderCallReturn.isLauncherCall(t0, t0 + 5_000L, true))
        assertTrue(ElderCallReturn.isLauncherCall(t0, t0 + 9_000L, true))
        assertTrue(ElderCallReturn.isLauncherCall(t0, t0 + ElderCallReturn.DIAL_LINK_MS, true))
        assertFalse(ElderCallReturn.isLauncherCall(t0, t0 + ElderCallReturn.DIAL_LINK_MS + 1, true))
        assertFalse(ElderCallReturn.isLauncherCall(t0, t0 + 5_000L, false))
        assertFalse(ElderCallReturn.isLauncherCall(0L, t0, true))
        assertFalse(ElderCallReturn.isLauncherCall(t0 + 10, t0, true))
    }

    @Test
    fun `拨号盘按键语音`() {
        assertEquals("1", ElderDialSpeech.keyText("1"))
        assertEquals("星号", ElderDialSpeech.keyText("*"))
        assertEquals("井号", ElderDialSpeech.keyText("#"))
    }

    @Test
    fun `亮度磁贴被加入可添加列表`() {
        assertTrue(ElderGuard.ACTION_KEYS.contains(ElderGuard.ACTION_BRIGHTNESS))
        assertEquals("屏幕亮度", ElderGuard.tileLabel(ElderGuard.ACTION_BRIGHTNESS) { "" })
        assertEquals("亮", ElderGuard.tileBadge(ElderGuard.ACTION_BRIGHTNESS))
        assertTrue(ElderGuard.isActionKey(ElderGuard.ACTION_BRIGHTNESS))
    }

    @Test
    fun `备份v6_带新偏好且旧备份回落默认值`() {
        assertEquals(8, ElderBackup.BACKUP_VERSION)
        val data = ElderBackup.BackupData(
            tiles = listOf(ElderGuard.ACTION_DIAL),
            labels = emptyMap(),
            infoCard = ElderInfoCard(),
            family = family,
            prefs = ElderBackup.PrefsSnapshot(
                speakReminders = false,
                quietHours = false,
                returnHomeAfterCall = false,
            ),
        )
        val json = ElderBackup.build(data, "2026-12-25 20:00")
        val parsed = ElderBackup.parse(json.toString())!!
        assertFalse(parsed.prefs.speakReminders)
        assertFalse(parsed.prefs.quietHours)
        assertFalse(parsed.prefs.returnHomeAfterCall)

        // v5 旧备份没有这三个字段：默认都开启
        val old = org.json.JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE)
            .put("version", 5)
            .put("prefs", org.json.JSONObject().put("fontTier", 1))
            .put("tiles", org.json.JSONArray(listOf(ElderGuard.ACTION_DIAL)))
        val oldParsed = ElderBackup.parse(old.toString())!!
        assertTrue(oldParsed.prefs.speakReminders)
        assertTrue(oldParsed.prefs.quietHours)
        assertTrue(oldParsed.prefs.returnHomeAfterCall)
    }
}
