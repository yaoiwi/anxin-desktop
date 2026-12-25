package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** 农历推算锚点验证：以近年春节/闰月/十五为已知答案 */
class ElderLunarTest {

    @Test
    fun `近年春节对应农历正月初一`() {
        // 2024-02-10（龙年）、2025-01-29（蛇年）、2026-02-17（马年）春节
        val d2024 = ElderLunar.lunarOf(LocalDate.of(2024, 2, 10))!!
        assertEquals(1, d2024.month)
        assertEquals(1, d2024.day)
        assertEquals(false, d2024.isLeap)
        assertEquals("龙", ElderLunar.zodiacName(d2024.year))
        assertEquals("正月初一", "${d2024.monthText}${d2024.dayText}")

        val d2025 = ElderLunar.lunarOf(LocalDate.of(2025, 1, 29))!!
        assertEquals("正月初一", "${d2025.monthText}${d2025.dayText}")
        assertEquals("蛇", ElderLunar.zodiacName(d2025.year))

        val d2026 = ElderLunar.lunarOf(LocalDate.of(2026, 2, 17))!!
        assertEquals("正月初一", "${d2026.monthText}${d2026.dayText}")
        assertEquals("马", ElderLunar.zodiacName(d2026.year))
    }

    @Test
    fun `春节后十四天是正月十五`() {
        val d = ElderLunar.lunarOf(LocalDate.of(2026, 3, 3))!!
        assertEquals(1, d.month)
        assertEquals(15, d.day)
        assertEquals("正月十五", "${d.monthText}${d.dayText}")
    }

    @Test
    fun `闰月年份正确标注闰月`() {
        // 2023 年闰二月：2023-03-22 为闰二月初一
        val d = ElderLunar.lunarOf(LocalDate.of(2023, 3, 22))!!
        assertEquals(2, d.month)
        assertTrue(d.isLeap)
        assertEquals("闰二月初一", "${d.monthText}${d.dayText}")
        // 次日仍是闰二月
        val d2 = ElderLunar.lunarOf(LocalDate.of(2023, 3, 23))!!
        assertTrue(d2.isLeap)
        assertEquals("闰二月初二", "${d2.monthText}${d2.dayText}")
        // 闰二月结束后进入普通三月（2023-04-20 为三月初一）
        val d3 = ElderLunar.lunarOf(LocalDate.of(2023, 4, 20))!!
        assertEquals(3, d3.month)
        assertEquals(false, d3.isLeap)
        assertEquals("三月初一", "${d3.monthText}${d3.dayText}")
    }

    @Test
    fun `腊月与三十日名`() {
        // 2025-01-28 是甲辰年腊月廿九（2025 年腊月只有 29 天，次日即春节）
        val d = ElderLunar.lunarOf(LocalDate.of(2025, 1, 28))!!
        assertEquals(12, d.month)
        assertEquals("腊月", d.monthText)
        assertEquals("廿九", d.dayText)
        // 三十日名（2024 年有年三十：2024-02-09 为腊月三十）
        val d2 = ElderLunar.lunarOf(LocalDate.of(2024, 2, 9))!!
        assertEquals("三十", d2.dayText)
    }

    @Test
    fun `超出范围返回null与桌面文案`() {
        assertNull(ElderLunar.lunarOf(LocalDate.of(1899, 1, 1)))
        assertNull(ElderLunar.lunarOf(LocalDate.of(2200, 1, 1)))
        // 桌面文案格式
        assertEquals("农历正月初一 · 马年", ElderLunar.desktopText(LocalDate.of(2026, 2, 17)))
        assertEquals("", ElderLunar.desktopText(LocalDate.of(1899, 1, 1)))
    }
}
