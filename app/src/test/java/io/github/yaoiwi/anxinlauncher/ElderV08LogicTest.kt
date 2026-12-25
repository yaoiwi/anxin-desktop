package io.github.yaoiwi.anxinlauncher

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** v0.8.0 纯逻辑单测：家人排序、头像备份、错过提醒、整点报时、微信自检结果 */
class ElderV08LogicTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int, s: Int = 0): Long =
        ZonedDateTime.of(y, m, d, h, min, s, 0, zone).toInstant().toEpochMilli()

    // ===== 家人排序 =====

    @Test
    fun `v0_8_0_家人上移下移_边界与未知id保持原顺序`() {
        val list = listOf(
            FamilyContact("a", "妈妈", "13800138001"),
            FamilyContact("b", "爸爸", "13800138002"),
            FamilyContact("c", "女儿", "13800138003"),
        )
        assertEquals(listOf("b", "a", "c"), ElderFamily.moveContact(list, "a", +1).map { it.id })
        assertEquals(listOf("b", "a", "c"), ElderFamily.moveContact(list, "b", -1).map { it.id })
        assertEquals(listOf("a", "c", "b"), ElderFamily.moveContact(list, "c", -1).map { it.id })
        assertEquals(listOf("a", "b", "c"), ElderFamily.moveContact(list, "a", -1).map { it.id }) // 首个上移不动
        assertEquals(listOf("a", "b", "c"), ElderFamily.moveContact(list, "c", +1).map { it.id }) // 末尾下移不动
        assertEquals(listOf("a", "b", "c"), ElderFamily.moveContact(list, "不存在", 1).map { it.id })
        // 排序保存后再清洗不丢顺序
        assertEquals(
            listOf("a", "c", "b"),
            ElderFamily.sanitizeContacts(ElderFamily.moveContact(list, "c", -1)).map { it.id },
        )
    }

    // ===== 头像随备份 =====

    @Test
    fun `v0_8_0_备份带家人头像往返_越界与非法数据被过滤`() {
        assertEquals(6, ElderBackup.BACKUP_VERSION)
        val b64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg=="
        val data = ElderBackup.BackupData(
            tiles = listOf(ElderGuard.ACTION_DIAL, ElderGuard.ACTION_FAMILY),
            labels = emptyMap(),
            infoCard = ElderInfoCard(name = "王秀兰"),
            family = listOf(
                FamilyContact("f1", "大女儿", "13800138000", "avatar_f1_1.png"),
                FamilyContact("f2", "儿子", "13900139000", ""),
            ),
            prefs = ElderBackup.PrefsSnapshot(),
            avatars = mapOf(
                "f1" to b64,
                "f2" to "not base64 !!",   // 非 base64 字符 -> 丢弃
                "f404" to b64,              // 不在家人里 -> 丢弃
                "f2b" to b64,               // 不在家人里 -> 丢弃
            ),
        )
        val parsed = ElderBackup.parse(ElderBackup.build(data, "2026-12-25 21:00").toString())!!
        assertEquals(setOf("f1"), parsed.avatars.keys)
        assertEquals(b64, parsed.avatars["f1"])
        assertEquals(2, parsed.family.size)
        assertEquals("avatar_f1_1.png", parsed.family[0].avatarFile)

        // 旧备份没有 avatars 字段：解析为空，其余字段不受影响
        val legacy = JSONObject()
            .put("type", ElderBackup.BACKUP_TYPE)
            .put("version", 3)
            .put("family", org.json.JSONArray(ElderFamily.toJson(data.family)))
        val parsedLegacy = ElderBackup.parse(legacy.toString())!!
        assertTrue(parsedLegacy.avatars.isEmpty())
        assertEquals(2, parsedLegacy.family.size)
    }

    @Test
    fun `v0_8_0_备份头像超长值被丢弃`() {
        val huge = "A".repeat(ElderBackup.MAX_AVATAR_B64_CHARS + 4)
        val data = ElderBackup.BackupData(
            tiles = ElderGuard.DEFAULT_TILES,
            labels = emptyMap(),
            infoCard = ElderInfoCard(),
            family = listOf(FamilyContact("f1", "妈妈", "13800138000")),
            prefs = ElderBackup.PrefsSnapshot(),
            avatars = mapOf("f1" to huge),
        )
        val parsed = ElderBackup.parse(ElderBackup.build(data, "2026-12-25").toString())!!
        assertTrue(parsed.avatars.isEmpty())
    }

    // ===== 错过提醒 =====

    @Test
    fun `v0_8_0_吃药错过_过宽限未确认才提示_已服用与未到时间不提示`() {
        val now = at(2026, 12, 25, 10, 30)
        val meds = listOf(
            ElderMed("m1", "降压药", "08:00"),
            ElderMed("m2", "钙片", "10:00"),   // 已过 30 分钟，未到 1 小时宽限
            ElderMed("m3", "维生素", "11:00"), // 还没到
        )
        val missed = ElderMissedReminders.missedMeds(meds, emptySet(), now, zone)
        assertEquals(listOf("m1"), missed.map { it.id })
        assertEquals(MissedReminderItem.KIND_MED, missed[0].kind)
        assertEquals("08:00", missed[0].time)
        // 已服用：不再提示
        assertTrue(ElderMissedReminders.missedMeds(meds, setOf("m1"), now, zone).isEmpty())
        // 第二天同一时间不会再把昨天 08:00 当今天的
        val nextMorning = at(2026, 12, 26, 7, 30)
        assertTrue(ElderMissedReminders.missedMeds(meds, emptySet(), nextMorning, zone).isEmpty())
    }

    @Test
    fun `v0_8_0_通用提醒错过_按重复方式判定当天_确认后消失`() {
        val now = at(2026, 12, 25, 10, 30)
        val reminders = listOf(
            ElderReminder("r1", "每天早上量血压", "", "08:00", repeat = ReminderRepeat.DAILY),
            ElderReminder("r2", "复诊", "2026-12-25", "07:30", repeat = ReminderRepeat.ONCE),
            ElderReminder("r3", "昨天的复诊", "2026-12-24", "07:30", repeat = ReminderRepeat.ONCE),
            ElderReminder("r4", "明天的复诊", "2026-12-26", "07:30", repeat = ReminderRepeat.ONCE),
            ElderReminder("r5", "交电费", "12-25", "08:10", repeat = ReminderRepeat.MONTHLY),
            ElderReminder("r6", "生日", "12-25", "08:15", repeat = ReminderRepeat.YEARLY),
            ElderReminder("r7", "今天还没到点", "2026-12-25", "14:00", repeat = ReminderRepeat.ONCE),
        )
        val missed = ElderMissedReminders.missedReminders(reminders, emptySet(), now, zone)
        assertEquals(listOf("r2", "r1", "r5", "r6"), missed.map { it.id }) // 按时间先后
        assertEquals(MissedReminderItem.KIND_REMINDER, missed[0].kind)
        // 确认一条后只剩其他
        val ack = ElderMissedReminders.ackKey("2026-12-25", "r1")
        assertEquals(
            listOf("r2", "r5", "r6"),
            ElderMissedReminders.missedReminders(reminders, setOf(ack), now, zone).map { it.id }.sorted(),
        )
        // 第二天：r1（每天）继续，r4（12-26 仅一次）到期；昨天的一次性/按月/按年不再算
        val nextDay = at(2026, 12, 26, 9, 0)
        assertEquals(
            listOf("r4", "r1"),
            ElderMissedReminders.missedReminders(reminders, setOf(ack), nextDay, zone).map { it.id },
        )
    }

    @Test
    fun `v0_8_0_错过提醒汇总_先药后日程各按时间`() {
        val now = at(2026, 12, 25, 12, 0)
        val items = ElderMissedReminders.collect(
            meds = listOf(ElderMed("m1", "降压药", "08:00")),
            takenTodayIds = emptySet(),
            reminders = listOf(ElderReminder("r1", "复诊", "2026-12-25", "09:00")),
            ackedKeys = emptySet(),
            nowMillis = now,
            zone = zone,
        )
        assertEquals(listOf("m1", "r1"), items.map { it.id })
        assertEquals("2026-12-25", ElderMissedReminders.todayKey(now, zone))
    }

    // ===== 整点自动报时 =====

    @Test
    fun `v0_8_0_整点报时只排7点到21点_其余落到次日7点`() {
        fun next(h: Int, min: Int, s: Int = 0): Long =
            ElderHourlyChime.nextChimeAt(at(2026, 12, 25, h, min, s), zone)

        assertEquals(at(2026, 12, 25, 7, 0), next(6, 30))
        assertEquals(at(2026, 12, 25, 8, 0), next(7, 0))     // 7:00 整点过后排 8:00，不原地重响
        assertEquals(at(2026, 12, 25, 13, 0), next(12, 15, 30))
        assertEquals(at(2026, 12, 25, 21, 0), next(20, 0))
        assertEquals(at(2026, 12, 26, 7, 0), next(21, 0))    // 21:00 之后到次日 7:00
        assertEquals(at(2026, 12, 26, 7, 0), next(21, 30))
        assertEquals(at(2026, 12, 26, 7, 0), next(23, 59))
        // 报时文案由 ElderSpeech.timeAnnouncement 生成（依赖 Android Handler，JVM 单测不直接调）
    }

    // ===== 微信通话助手自检结果 =====

    @Test
    fun `v0_8_0_自检结果_识别主界面或搜索入口才算通过`() {
        val okTabs = WxProbeOutcome.fromTexts(listOf("微信", "通讯录", "发现", "我"), timedOut = false)
        assertTrue(okTabs.ok)
        assertEquals(4, okTabs.textCount)
        assertTrue(okTabs.hasMainTabs)
        assertFalse(okTabs.hasSearch)

        val okSearch = WxProbeOutcome.fromTexts(listOf("搜索"), timedOut = false)
        assertTrue(okSearch.ok)
        assertTrue(okSearch.hasSearch)

        // 只有加载页一类零散文字：不算通过
        val loading = WxProbeOutcome.fromTexts(listOf("微信", "正在加载"), timedOut = false)
        assertFalse(loading.ok)
        // 超时无文字：失败
        val empty = WxProbeOutcome.fromTexts(emptyList(), timedOut = true)
        assertFalse(empty.ok)
        assertTrue(empty.timedOut)
        assertEquals(0, empty.textCount)
    }

    @Test
    fun `v0_8_0_自检结果_JSON往返与给子女的说明`() {
        val o = WxProbeOutcome(ok = true, textCount = 18, hasSearch = true, hasMainTabs = true, timedOut = false)
        val parsed = WxProbeOutcome.parse(o.toJson())
        assertEquals(o, parsed)
        assertNull(WxProbeOutcome.parse(""))
        assertNull(WxProbeOutcome.parse("不是JSON"))

        val okText = o.describe("8.0.52")
        assertTrue(okText.contains("8.0.52"))
        assertTrue(okText.contains("18"))
        assertTrue(okText.contains("不会拨出"))

        val failText = WxProbeOutcome(ok = false, textCount = 0, hasSearch = false, hasMainTabs = false, timedOut = true)
            .describe("8.0.52")
        assertTrue(failText.contains("关闭后重新打开"))
        val partial = WxProbeOutcome(ok = false, textCount = 3, hasSearch = false, hasMainTabs = false, timedOut = false)
            .describe("8.0.52")
        assertTrue(partial.contains("没认出"))
    }
}
