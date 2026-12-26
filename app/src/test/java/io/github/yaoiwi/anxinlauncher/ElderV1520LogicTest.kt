package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** v0.15.20 单测：吃药提醒晚触发容差（修复跨分钟漏提醒） */
class ElderV1520LogicTest {
    private fun med(name: String, time: String) = ElderMed(id = "m_$name", name = name, time = time)

    private fun at(h: Int, min: Int, sec: Int = 0, addMs: Long = 0L): Long {
        val c = Calendar.getInstance()
        c.set(2026, Calendar.JANUARY, 15, h, min, sec)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis + addMs
    }

    @Test
    fun exactTime_hits() {
        val meds = listOf(med("降压药", "08:00"))
        assertEquals(listOf("降压药"), ElderMedAlarmReceiver.dueMedNames(meds, at(8, 0, 0)))
    }

    @Test
    fun lateWithinTolerance_stillHits() {
        // 闹钟晚触发 59 秒 / 90 秒：跨了分钟也必须提醒（旧实现漏提醒的根因）
        val meds = listOf(med("降压药", "08:00"))
        assertEquals(listOf("降压药"), ElderMedAlarmReceiver.dueMedNames(meds, at(8, 0, 59)))
        assertEquals(listOf("降压药"), ElderMedAlarmReceiver.dueMedNames(meds, at(8, 1, 30)))
    }

    @Test
    fun beyondTolerance_misses() {
        val meds = listOf(med("降压药", "08:00"))
        assertTrue(ElderMedAlarmReceiver.dueMedNames(meds, at(8, 2, 1)).isEmpty())
    }

    @Test
    fun earlyTrigger_doesNotHit() {
        // 只容忍晚到，不提前响（旧实现精确匹配天然不提前；保持该行为）
        val meds = listOf(med("降压药", "08:00"))
        assertTrue(ElderMedAlarmReceiver.dueMedNames(meds, at(7, 59, 0)).isEmpty())
    }

    @Test
    fun midnightBoundary_usesCircularMinuteDiff() {
        // 23:59 的药，闹钟晚到跨午夜到 00:01 触发：仍要提醒
        val meds = listOf(med("安眠药", "23:59"))
        assertEquals(listOf("安眠药"), ElderMedAlarmReceiver.dueMedNames(meds, at(0, 1, 0)))
        // 00:00 的药在 23:58 不该提前响
        assertTrue(ElderMedAlarmReceiver.dueMedNames(listOf(med("安眠药", "00:00")), at(23, 58, 0)).isEmpty())
    }

    @Test
    fun multipleMeds_filteredIndependently() {
        val meds = listOf(med("降压药", "08:00"), med("钙片", "08:03"))
        // 08:02 整：降压药还在 2 分钟容差内（恰好边界），钙片还没到
        assertEquals(listOf("降压药"), ElderMedAlarmReceiver.dueMedNames(meds, at(8, 2, 0)))
        // 08:03 整：降压药已超容差，钙片正点
        assertEquals(listOf("钙片"), ElderMedAlarmReceiver.dueMedNames(meds, at(8, 3, 0)))
    }

    @Test
    fun invalidTime_ignored() {
        assertTrue(ElderMedAlarmReceiver.dueMedNames(listOf(med("坏数据", "8点")), at(8, 0, 0)).isEmpty())
    }

    @Test
    fun dailyCycleUnaffected() {
        // 顺带回归：下一个触发时刻仍正确（今天已过顺延明天）
        val next = ElderMeds.nextFireAt("08:00", at(9, 0, 0))
        assertTrue(next != null && next > at(9, 0, 0))
    }
}
