package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** v0.5.0 纯逻辑单测：语音匹配 / 通用提醒 / 未接来电聚合 / 收款码步骤 / SOS 短信 / 微信文案容错 */
class ElderV05LogicTest {

    private val family = listOf(
        FamilyContact(id = "f1", name = "大女儿", phone = "13800138000", wechatName = "女儿"),
        FamilyContact(id = "f2", name = "儿子", phone = "13900139000", wechatName = "儿子"),
    )

    @Test
    fun `语音匹配_家人姓名长名优先与微信视频`() {
        val m1 = ElderVoiceFind.match("给大女儿打电话", family)
        assertEquals(VoiceOutcomeKind.CALL_PERSON, m1?.kind)
        assertEquals("13800138000", m1?.key)

        val m2 = ElderVoiceFind.match("给大女儿打微信视频", family)
        assertEquals(VoiceOutcomeKind.WX_CALL, m2?.kind)
        assertEquals(ElderGuard.wxPersonKey(false, "f1"), m2?.key)

        assertEquals(VoiceOutcomeKind.CALL_PERSON, ElderVoiceFind.match("13900139000", family)?.kind)
        assertEquals(
            ElderGuard.ACTION_WX_RECEIVE_QR,
            ElderVoiceFind.match("打开微信收款码", family)?.key,
        )
        assertEquals(
            ElderGuard.ACTION_ALIPAY_SCAN,
            ElderVoiceFind.match("支付宝扫一扫", family)?.key,
        )
        assertEquals(VoiceOutcomeKind.SPEAK_TIME, ElderVoiceFind.match("报时", family)?.kind)
        assertEquals(VoiceOutcomeKind.OPEN_SOS, ElderVoiceFind.match("紧急求助", family)?.kind)
        assertNull(ElderVoiceFind.match("随便说点什么", family))
    }

    @Test
    fun `通用提醒_清洗与下一次触发_每天与仅一次与每月`() {
        val zone = ZoneId.of("Asia/Shanghai")
        val now = ZonedDateTime.of(2026, 12, 25, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val daily = ElderReminder("r1", "吃药", "", "09:00", repeat = ReminderRepeat.DAILY)
        assertEquals("2026-12-26T09:00", ZonedDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(ElderReminders.nextFireAt(daily, now, zone)!!), zone
        ).toLocalDateTime().toString().take(16))

        val oncePast = ElderReminder("r2", "复诊", "2026-12-20", "09:00")
        assertNull(ElderReminders.nextFireAt(oncePast, now, zone))
        val onceFuture = ElderReminder("r3", "复诊", "2026-12-26", "09:00")
        assertNotNull(ElderReminders.nextFireAt(onceFuture, now, zone))

        val monthly = ElderReminder("r4", "交电费", "12-26", "18:30", repeat = ReminderRepeat.MONTHLY)
        assertTrue(ElderReminders.nextFireAt(monthly, now, zone)!! > now)

        val clean = ElderReminders.sanitize(listOf(
            ElderReminder("", "  复诊  ", "2026-12-26", "09:00"),
            ElderReminder("", "复诊", "2026-12-26", "09:00"), // 去重
            ElderReminder("", "坏时间", "", "99:99"),           // 丢弃
            ElderReminder("", "坏日期", "2026-02-30", "09:00"), // 丢弃
        ))
        assertEquals(1, clean.size)
        assertEquals("复诊", clean[0].title)
    }

    @Test
    fun `未接来电_按号码聚合按最近时间倒序`() {
        val grouped = ElderMissedCalls.group(listOf(
            "13800138000" to 1000L,
            "13800138000" to 2000L,
            "13900139000" to 3000L,
        ))
        assertEquals(2, grouped.size)
        assertEquals("13900139000", grouped[0].number)
        assertEquals("13800138000", grouped[1].number)
        assertEquals(2, grouped[1].count)
        assertEquals(2000L, grouped[1].lastAtMs)
    }

    @Test
    fun `收款码扫码_步骤与scheme映射`() {
        assertEquals(4, ElderQrUiLogic.stepCount(ElderGuard.ACTION_WX_RECEIVE_QR))
        assertTrue("我" in ElderQrUiLogic.stepCandidates(ElderGuard.ACTION_WX_RECEIVE_QR, 0))
        assertTrue("收付款" in ElderQrUiLogic.stepCandidates(ElderGuard.ACTION_WX_RECEIVE_QR, 2))
        assertTrue("二维码收款" in ElderQrUiLogic.stepCandidates(ElderGuard.ACTION_WX_RECEIVE_QR, 3))
        assertTrue("扫一扫" in ElderQrUiLogic.stepCandidates(ElderGuard.ACTION_WX_SCAN, 0))
        assertEquals("扫一扫", ElderQrUiLogic.chooseStep(ElderGuard.ACTION_ALIPAY_SCAN, 0, setOf("首页", "扫一扫")))
        assertEquals(ElderQrUiLogic.WECHAT_PKG, ElderQrUiLogic.packageOf(ElderGuard.ACTION_WX_SCAN))
        assertEquals(ElderQrUiLogic.ALIPAY_PKG, ElderQrUiLogic.packageOf(ElderGuard.ACTION_ALIPAY_SCAN))
        assertTrue(ElderQrUiLogic.directUri(ElderGuard.ACTION_ALIPAY_SCAN)!!.startsWith("alipayqr://"))
        assertNull(ElderQrUiLogic.directUri(ElderGuard.ACTION_WX_RECEIVE_QR))
        assertFalse(ElderQrUiLogic.isAtTarget(ElderGuard.ACTION_ALIPAY_SCAN, listOf("扫一扫")))
        assertTrue(ElderQrUiLogic.isAtTarget(ElderGuard.ACTION_ALIPAY_SCAN, listOf("将二维码放入框内")))
    }

    @Test
    fun `SOS短信_正文与收件人清洗`() {
        val body = ElderSosSms.composeBody("北京市朝阳区幸福小区")
        assertTrue(body.contains("紧急求助"))
        assertTrue(body.contains("北京市朝阳区幸福小区"))
        assertEquals(
            listOf("13800138000", "13900139000"),
            ElderSosSms.recipients(family + FamilyContact("f3", "无效", "abc")),
        )
    }

    @Test
    fun `微信接听文案_归一化容错与拨出页排除`() {
        assertTrue(WeChatUiLogic.isIncomingCall(listOf("接听", "挂断", "大女儿")))
        assertTrue(WeChatUiLogic.isIncomingCall(listOf(" 视频 接听 ", "挂断", "儿子")))
        assertFalse(WeChatUiLogic.isIncomingCall(listOf("接听", "挂断", "正在呼叫", "儿子")))
        assertTrue(WeChatUiLogic.matchesExact("接听·电话", null, WeChatUiLogic.ANSWER_LABELS))
    }

    @Test
    fun `备份v3_主题2与通用提醒与自定义颜色往返`() {
        val data = ElderBackup.BackupData(
            tiles = listOf(ElderGuard.ACTION_DIAL),
            labels = emptyMap(),
            infoCard = ElderInfoCard(),
            family = emptyList(),
            prefs = ElderBackup.PrefsSnapshot(homeStyle = 2, sosAutoSms = true),
            reminders = listOf(ElderReminder("r1", "生日", "12-30", "10:00", repeat = ReminderRepeat.YEARLY)),
            tileColors = mapOf(ElderGuard.ACTION_DIAL to 4),
        )
        val parsed = ElderBackup.parse(ElderBackup.build(data, "2026-12-25").toString())
        assertNotNull(parsed)
        assertEquals(2, parsed!!.prefs.homeStyle)
        assertTrue(parsed.prefs.sosAutoSms)
        assertEquals(1, parsed.reminders.size)
        assertEquals("生日", parsed.reminders[0].title)
        assertEquals(4, parsed.tileColors[ElderGuard.ACTION_DIAL])
        // 老备份缺字段回落
        val legacy = ElderBackup.parse(JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE).put("version", 1).toString())
        assertEquals(1, legacy!!.prefs.homeStyle)
        assertFalse(legacy.prefs.sosAutoSms)
        assertTrue(legacy.reminders.isEmpty())
    }

    @Test
    fun `内置离线语音_匹配Vosk带空格识别结果`() {
        val spaced = ElderVoiceFind.match("给 大女儿 打 电话", family)
        assertEquals(VoiceOutcomeKind.CALL_PERSON, spaced?.kind)
        assertEquals("13800138000", spaced?.key)
        assertEquals(
            ElderGuard.ACTION_TORCH,
            ElderVoiceFind.match("打开 手 电 筒", family)?.key,
        )
        assertEquals(VoiceOutcomeKind.OPEN_SOS, ElderVoiceFind.match("紧 急 求 助", family)?.kind)
    }

    @Test
    fun `内置离线语音_解析Vosk结果JSON`() {
        assertEquals("给大女儿打电话", ElderVoskParse.text("{\"text\": \"给大女儿打电话\"}", "text"))
        assertEquals("打开手电筒", ElderVoskParse.text("{\"partial\": \" 打开手电筒 \"}", "partial"))
        assertEquals("", ElderVoskParse.text("{\"text\": \"\"}", "text"))
        assertEquals("", ElderVoskParse.text("not-json", "text"))
        assertEquals("", ElderVoskParse.text(null, "text"))
    }
}
