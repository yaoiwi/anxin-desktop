package io.github.yaoiwi.anxinlauncher

import java.time.LocalDate

/**
 * 农历推算（v0.4.1）：经典 1900–2100 压缩表算法，完全离线、零依赖（java.time，minSdk 26 自带）。
 * 桌面时钟下新增一行「农历冬月初七 · 蛇年」，参考乐龄桌面生活页。
 * 全部纯函数，JVM 单测直接覆盖（以近年春节/闰月为锚点验证）。
 */
object ElderLunar {

    /** 农历基准：1900-01-31 是农历 1900 年正月初一 */
    val BASE_DATE: LocalDate = LocalDate.of(1900, 1, 31)

    data class LunarDate(
        val year: Int,          // 农历年
        val month: Int,         // 1~12（闰月用 isLeap 标注）
        val day: Int,           // 1~30
        val isLeap: Boolean,    // 是否闰月
    ) {
        val monthText: String get() = monthName(month, isLeap)
        val dayText: String get() = dayName(day)
    }

    // 农历压缩表（每年一个 hex：高 4 位含每月大小 + 闰月标记，低 4 位为闰月月份 0=无闰月）
    private val LUNAR_INFO = intArrayOf(
        0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2, // 1900-1909
        0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977, // 1910-1919
        0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970, // 1920-1929
        0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950, // 1930-1939
        0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557, // 1940-1949
        0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0, // 1950-1959
        0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0, // 1960-1969
        0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b5a0, 0x195a6, // 1970-1979
        0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570, // 1980-1989
        0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x055c0, 0x0ab60, 0x096d5, 0x092e0, // 1990-1999
        0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5, // 2000-2009
        0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930, // 2010-2019
        0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530, // 2020-2029
        0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45, // 2030-2039
        0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0, // 2040-2049
        0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae4, // 2050-2059
        0x0a2e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4, // 2060-2069
        0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0, // 2070-2079
        0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160, // 2080-2089
        0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252, // 2090-2099
        0x0d520, // 2100
    )

    private const val MIN_YEAR = 1900
    private val MAX_YEAR = MIN_YEAR + LUNAR_INFO.size - 1

    private val MONTH_NAMES = listOf(
        "正月", "二月", "三月", "四月", "五月", "六月",
        "七月", "八月", "九月", "十月", "冬月", "腊月",
    )
    private val DAY_TENS = listOf("初", "十", "廿", "三")
    private val DAY_ONES = listOf("一", "二", "三", "四", "五", "六", "七", "八", "九", "十")
    private val ZODIAC = listOf("鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪")

    /** 农历某年总天数（含闰月） */
    fun yearDays(year: Int): Int {
        var sum = 348
        var bit = 0x8000
        val info = info(year)
        while (bit > 0x8) {
            if (info and bit != 0) sum++
            bit = bit shr 1
        }
        return sum + leapDays(year)
    }

    /** 闰几月（0 = 无闰月） */
    fun leapMonth(year: Int): Int = info(year) and 0xF

    /** 闰月天数 */
    fun leapDays(year: Int): Int {
        if (leapMonth(year) == 0) return 0
        return if (info(year) and 0x10000 != 0) 30 else 29
    }

    /** 普通月天数 */
    fun monthDays(year: Int, month: Int): Int =
        if (info(year) and (0x10000 shr month) == 0) 29 else 30

    private fun info(year: Int): Int = LUNAR_INFO[year - MIN_YEAR]

    /**
     * 公历 -> 农历（纯函数）。超出 1900–2100 范围返回 null（桌面回落只显示公历）。
     * 闰 X 月排在普通 X 月之后：遍历到第 leap+1 个月时先消费闰月，再消费普通月。
     */
    fun lunarOf(date: LocalDate): LunarDate? {
        if (date.year < MIN_YEAR || date.year > MAX_YEAR) return null
        var offset = java.time.temporal.ChronoUnit.DAYS.between(BASE_DATE, date).toInt()
        var year = MIN_YEAR
        while (year < MAX_YEAR && offset >= yearDays(year)) {
            offset -= yearDays(year)
            year++
        }
        if (offset < 0) return null

        val leap = leapMonth(year)
        var leapConsumed = false
        var day = offset + 1
        var month = 1
        // 最多 13 个农历月（12 个普通月 + 1 个闰月），循环内必有返回
        for (i in 1..13) {
            // 到达闰月位置：先消费「闰 leap 月」（月份号 = leap，isLeap = true）
            if (leap > 0 && !leapConsumed && month == leap + 1) {
                leapConsumed = true
                val days = leapDays(year)
                if (day <= days) {
                    return LunarDate(year = year, month = leap, day = day, isLeap = true)
                }
                day -= days
            }
            val days = monthDays(year, month)
            if (day <= days) {
                return LunarDate(year = year, month = month, day = day, isLeap = false)
            }
            day -= days
            month++
        }
        return null
    }

    fun monthName(month: Int, leap: Boolean): String {
        val base = MONTH_NAMES.getOrElse(month - 1) { "" }
        return if (leap) "闰$base" else base
    }

    /** 日名：初一…初十、十一…十九、二十、廿一…廿九、三十 */
    fun dayName(day: Int): String {
        if (day !in 1..30) return ""
        return if (day == 10) "初十"
        else if (day == 20) "二十"
        else if (day == 30) "三十"
        else DAY_TENS[day / 10] + DAY_ONES[day % 10 - 1]
    }

    /** 生肖（按农历年） */
    fun zodiacName(lunarYear: Int): String = ZODIAC[(lunarYear - 4) % 12]

    /** 桌面时钟下的一行小字，如「农历冬月初七 · 蛇年」；超范围返回空串 */
    fun desktopText(date: LocalDate): String {
        val lunar = lunarOf(date) ?: return ""
        return "农历${lunar.monthText}${lunar.dayText} · ${zodiacName(lunar.year)}年"
    }
}
