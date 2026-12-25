package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.9.0 纯逻辑单测：重复响铃计数、备份超期提醒、PIN 提示上限、来电号码匹配与播报文案 */
class ElderV09LogicTest {

    // ===== 提醒未确认重复响铃（ElderFollowUp） =====

    @Test
    fun `首次到第3次之间继续重复_到达上限停止`() {
        // 第 1、2 次响完还有下一次；第 3 次是最后一次
        assertTrue(ElderFollowUp.shouldRepeat(1))
        assertTrue(ElderFollowUp.shouldRepeat(2))
        assertFalse(ElderFollowUp.shouldRepeat(3))
        // 非法或已结束时都不再重复
        assertFalse(ElderFollowUp.shouldRepeat(0))
        assertFalse(ElderFollowUp.shouldRepeat(4))
        assertFalse(ElderFollowUp.shouldRepeat(-1))
    }

    @Test
    fun `重复次数递增且不超过上限`() {
        assertEquals(2, ElderFollowUp.nextAttempts(1))
        assertEquals(3, ElderFollowUp.nextAttempts(2))
        assertEquals(3, ElderFollowUp.nextAttempts(3))
        assertEquals(3, ElderFollowUp.nextAttempts(99))
    }

    @Test
    fun `重复间隔固定为10分钟`() {
        assertEquals(600_000L, ElderFollowUp.INTERVAL_MS)
        assertEquals(3, ElderFollowUp.MAX_ATTEMPTS)
        val now = 1_700_000_000_000L
        assertEquals(now + 600_000L, ElderFollowUp.nextFireAt(now))
    }

    @Test
    fun `批次键区分吃药与日程并带日期_按键取日期`() {
        val medKey = ElderFollowUp.medKey("2026-12-25", "08:00")
        val remKey = ElderFollowUp.reminderKey("2026-12-25", "08:00")
        assertEquals("M|2026-12-25|08:00", medKey)
        assertEquals("R|2026-12-25|08:00", remKey)
        assertTrue(medKey != remKey)
        assertEquals("2026-12-25", ElderFollowUp.dateOf(medKey))
        assertEquals("2026-12-25", ElderFollowUp.dateOf(remKey))
        assertEquals("", ElderFollowUp.dateOf("坏键"))
        assertEquals("", ElderFollowUp.dateOf(""))
        assertEquals("", ElderFollowUp.dateOf("M|2026-12-25"))
    }

    @Test
    fun `待确认列表会剔除已完成项并保持原顺序`() {
        val all = listOf("med1", "med2", "med3")
        assertEquals(listOf("med1", "med3"), ElderFollowUp.pendingIds(all, setOf("med2")))
        assertEquals(emptyList<String>(), ElderFollowUp.pendingIds(all, all.toSet()))
        assertEquals(all, ElderFollowUp.pendingIds(all, emptySet()))
        // 已完成里多出来的 id 不影响结果
        assertEquals(all, ElderFollowUp.pendingIds(all, setOf("无关")))
    }

    // ===== 备份超期提醒（ElderBackupHint） =====

    @Test
    fun `距上次备份天数_从未导出或时钟倒退返回负一`() {
        val day = 24 * 60 * 60 * 1000L
        val now = 1_800_000_000_000L
        assertEquals(-1, ElderBackupHint.daysSince(0L, now))
        assertEquals(-1, ElderBackupHint.daysSince(now + day, now))
        assertEquals(0, ElderBackupHint.daysSince(now, now))
        assertEquals(0, ElderBackupHint.daysSince(now - 1L, now)) // 刚导出不久仍算今天
        assertEquals(1, ElderBackupHint.daysSince(now - day, now))
        assertEquals(7, ElderBackupHint.daysSince(now - 7 * day, now))
        assertEquals(10, ElderBackupHint.daysSince(now - 10 * day, now))
    }

    @Test
    fun `备份提醒_没数据不提醒_有数据且从未导出或超过7天才提醒`() {
        val day = 24 * 60 * 60 * 1000L
        val now = 1_800_000_000_000L
        assertFalse(ElderBackupHint.shouldRemind(0L, now, hasData = false))
        assertFalse(ElderBackupHint.shouldRemind(now - 30 * day, now, hasData = false))
        // 有数据但从没导出
        assertTrue(ElderBackupHint.shouldRemind(0L, now, hasData = true))
        // 刚导出不提醒
        assertFalse(ElderBackupHint.shouldRemind(now, now, hasData = true))
        assertFalse(ElderBackupHint.shouldRemind(now - 6 * day, now, hasData = true))
        // 满 7 天提醒
        assertTrue(ElderBackupHint.shouldRemind(now - 7 * day, now, hasData = true))
        assertTrue(ElderBackupHint.shouldRemind(now - 8 * day - 1, now, hasData = true))
    }

    @Test
    fun `备份文案区分从未导出_今天_若干天前`() {
        val day = 24 * 60 * 60 * 1000L
        val now = 1_800_000_000_000L
        assertTrue(ElderBackupHint.exportSummary(0L, now).contains("还没有导出过备份"))
        assertTrue(ElderBackupHint.exportSummary(now - 1000L, now).contains("上次导出：今天"))
        assertTrue(ElderBackupHint.exportSummary(now - 3 * day, now).contains("上次导出：3 天前"))
        assertTrue(ElderBackupHint.bannerText(0L, now).contains("还没有导出过备份"))
        assertTrue(ElderBackupHint.bannerText(now - 7 * day, now).contains("已经 7 天没备份了"))
    }

    // ===== PIN 提示上限 =====

    @Test
    fun `PIN提示长度上限为20字`() {
        assertEquals(20, ElderGuard.PIN_HINT_MAX)
    }

    // ===== 家人来电语音播报（ElderCallerAnnouncer） =====

    @Test
    fun `号码规整_只留数字并去掉中国区号前缀`() {
        assertEquals("13800138000", ElderCallerAnnouncer.normalize("138 0013-8000"))
        assertEquals("13800138000", ElderCallerAnnouncer.normalize("+8613800138000"))
        assertEquals("13800138000", ElderCallerAnnouncer.normalize("0086 13800138000"))
        assertEquals("01088886666", ElderCallerAnnouncer.normalize("010-8888 6666"))
        // 太短视为无效
        assertEquals("", ElderCallerAnnouncer.normalize("123"))
        assertEquals("", ElderCallerAnnouncer.normalize(""))
        assertEquals("", ElderCallerAnnouncer.normalize(null))
    }

    @Test
    fun `来电号码匹配_手机带区号与横线也能对上_不同号不匹配`() {
        // 手机：+86 / 0086 / 空格横线
        assertTrue(ElderCallerAnnouncer.matches("+8613800138000", "13800138000"))
        assertTrue(ElderCallerAnnouncer.matches("008613800138000", "138-0013-8000"))
        assertTrue(ElderCallerAnnouncer.matches("13800138000", "13800138000"))
        // 不同手机号（仅末位不同）不能误判
        assertFalse(ElderCallerAnnouncer.matches("13800138000", "13800138001"))
        // 座机：带不带区号，末 8 位一致即算同号
        assertTrue(ElderCallerAnnouncer.matches("01088886666", "88886666"))
        // 空值 / 短号：短号必须完全一致
        assertFalse(ElderCallerAnnouncer.matches(null, "13800138000"))
        assertFalse(ElderCallerAnnouncer.matches("", "13800138000"))
        // 4 位短号（<7 位）必须完全一致；3 位及以下视为无效号码
        assertFalse(ElderCallerAnnouncer.matches("6666", "7777"))
        assertTrue(ElderCallerAnnouncer.matches("6666", "6666"))
        assertEquals("", ElderCallerAnnouncer.normalize("110"))
    }

    @Test
    fun `来电匹配家人名单_命中返回对应家人_未命中返回空`() {
        val family = listOf(
            FamilyContact("1", "大儿子", "13800138000"),
            FamilyContact("2", "女儿", "13900139000"),
            FamilyContact("3", "空号码", ""),
        )
        val hit = ElderCallerAnnouncer.matchFamily("+8613800138000", family)
        assertNotNull(hit)
        assertEquals("大儿子", hit!!.name)
        assertNull(ElderCallerAnnouncer.matchFamily("13700000000", family))
        assertNull(ElderCallerAnnouncer.matchFamily("", family))
        assertNull(ElderCallerAnnouncer.matchFamily(null, family))
        // 空号码的家人不会被匹配
        assertNull(ElderCallerAnnouncer.matchFamily("", family.filter { it.phone.isBlank() }))
    }

    @Test
    fun `播报文案带家人名字_非家人或空名不播`() {
        assertEquals("大儿子来电话了，快接电话", ElderCallerAnnouncer.announcement(FamilyContact("1", "大儿子", "1")))
        assertEquals("", ElderCallerAnnouncer.announcement(null))
        assertEquals("", ElderCallerAnnouncer.announcement(FamilyContact("1", "  ", "1")))
        // 超长名字截断到 12 字，避免播报过长
        val longName = "一二三四五六七八九十甲乙丙丁"
        assertEquals(longName.take(12) + "来电话了，快接电话", ElderCallerAnnouncer.announcement(FamilyContact("1", longName, "1")))
    }
}
