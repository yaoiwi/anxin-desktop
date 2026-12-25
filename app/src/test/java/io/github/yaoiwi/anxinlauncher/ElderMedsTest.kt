package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** 吃药提醒纯逻辑：时间校验、清洗、下一次触发、已服用记录 */
class ElderMedsTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    /** 2026-12-25 10:00 上海时间 */
    private val now = ZonedDateTime.of(2026, 12, 25, 10, 0, 0, 0, zone).toInstant().toEpochMilli()

    private fun at(h: Int, m: Int, day: Int = 25): Long =
        ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `时间格式校验`() {
        assertTrue(ElderMeds.isValidTime("08:30"))
        assertTrue(ElderMeds.isValidTime("23:59"))
        assertTrue(ElderMeds.isValidTime("00:00"))
        assertFalse(ElderMeds.isValidTime("24:00"))
        assertFalse(ElderMeds.isValidTime("8:30"))
        assertFalse(ElderMeds.isValidTime("08:60"))
        assertFalse(ElderMeds.isValidTime("0830"))
        assertEquals("08:30", ElderMeds.normalizeTime(" 08:30 "))
        assertNull(ElderMeds.normalizeTime("25:00"))
    }

    @Test
    fun `清洗丢弃非法项并去重封顶`() {
        val list = (1..10).map {
            ElderMed(id = "m$it", name = "药$it", time = String.format("%02d:00", it))
        } + ElderMed(id = "m1b", name = "药1", time = "01:00") // 与 m1 同名同时间 -> 去重
        val out = ElderMeds.sanitize(list)
        assertEquals(ElderMeds.MAX_MEDS, out.size)
        assertEquals("药1", out[0].name)
        // 非法时间 / 空名被丢弃
        assertTrue(ElderMeds.sanitize(listOf(ElderMed("x", "药", "25:00"))).isEmpty())
        assertTrue(ElderMeds.sanitize(listOf(ElderMed("x", "  ", "08:00"))).isEmpty())
    }

    @Test
    fun `下一次触发_今天未过取今天`() {
        assertEquals(at(20, 0), ElderMeds.nextFireAt("20:00", now, zone))
        assertEquals(at(10, 30), ElderMeds.nextFireAt("10:30", now, zone))
    }

    @Test
    fun `下一次触发_今天已过顺延明天`() {
        assertEquals(at(8, 0, day = 26), ElderMeds.nextFireAt("08:00", now, zone))
    }

    @Test
    fun `下一次触发_整点相等时顺延避免立刻重复响`() {
        val exactly = at(10, 0)
        assertEquals(at(10, 0, day = 26), ElderMeds.nextFireAt("10:00", exactly, zone))
    }

    @Test
    fun `最近触发时间取最小值`() {
        val soonest = ElderMeds.soonestFireAt(listOf("20:00", "10:30", "08:00"), now, zone)
        assertEquals(at(10, 30), soonest)
        assertNull(ElderMeds.soonestFireAt(listOf("25:00", "abc"), now, zone))
        assertNull(ElderMeds.soonestFireAt(emptyList(), now, zone))
    }

    @Test
    fun `已服用记录与裁剪`() {
        var log = ElderMeds.markTaken(emptyMap(), "2026-12-25", "m1")
        log = ElderMeds.markTaken(log, "2026-12-25", "m1") // 重复记录幂等
        log = ElderMeds.markTaken(log, "2026-12-25", "m2")
        log = ElderMeds.markTaken(log, "2026-12-01", "m1")
        assertTrue(ElderMeds.isTaken(log, "2026-12-25", "m1"))
        assertTrue(ElderMeds.isTaken(log, "2026-12-25", "m2"))
        assertFalse(ElderMeds.isTaken(log, "2026-12-25", "m3"))
        val pruned = ElderMeds.pruneTaken(log, "2026-12-10")
        assertFalse(ElderMeds.isTaken(pruned, "2026-12-01", "m1"))
        assertTrue(ElderMeds.isTaken(pruned, "2026-12-25", "m1"))
    }

    @Test
    fun `JSON往返不丢字段`() {
        val list = listOf(
            ElderMed("m1", "降压药", "08:00", "饭后", "pill_m1.png"),
            ElderMed("m2", "钙片", "20:30"),
        )
        val back = ElderMeds.fromJson(ElderMeds.toJson(list))
        assertEquals(2, back.size)
        assertEquals("降压药", back[0].name)
        assertEquals("08:00", back[0].time)
        assertEquals("饭后", back[0].note)
        assertEquals("pill_m1.png", back[0].photoFile)
        assertEquals("", back[1].note)
    }
}
