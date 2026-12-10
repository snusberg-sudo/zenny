package com.faceentry.zenny.ui.components

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class DatesTest {
    private val today = LocalDate(2026, 9, 30)
    private val date = LocalDate(2026, 9, 4)

    @Test
    fun `english dates read as in the prototype`() {
        assertEquals("Fri, Sep 4, 2026", date.fullDate(DateStyle.English))
        assertEquals("Fri, Sep 4", date.dayHeading(today, DateStyle.English))
        assertEquals("September", date.monthName(DateStyle.English))
        assertEquals("Sep", date.shortMonthName(DateStyle.English))
        assertEquals("September 2026", date.monthYear(DateStyle.English))
        assertEquals("2026", yearLabel(2026, DateStyle.English))
    }

    @Test
    fun `japanese dates use 年月日 and a bracketed weekday`() {
        assertEquals("2026年9月4日(金)", date.fullDate(DateStyle.Japanese))
        assertEquals("9月4日(金)", date.dayHeading(today, DateStyle.Japanese))
        assertEquals("9月", date.monthName(DateStyle.Japanese))
        assertEquals("9月", date.shortMonthName(DateStyle.Japanese))
        assertEquals("2026年9月", date.monthYear(DateStyle.Japanese))
        assertEquals("2026年", yearLabel(2026, DateStyle.Japanese))
    }

    @Test
    fun `a day heading in another year shows the year`() {
        assertEquals("Wed, Dec 31, 2025", LocalDate(2025, 12, 31).dayHeading(today, DateStyle.English))
        assertEquals("2025年12月31日(水)", LocalDate(2025, 12, 31).dayHeading(today, DateStyle.Japanese))
    }

    @Test
    fun `the redesign writes the day before the month`() {
        assertEquals("4 Sep", date.dayMonth(DateStyle.English))
        assertEquals("9月4日", date.dayMonth(DateStyle.Japanese))
        assertEquals("Fri 4 Sep", date.weekdayDayMonth(today, DateStyle.English))
        assertEquals("9月4日(金)", date.weekdayDayMonth(today, DateStyle.Japanese))
        assertEquals("Wed 31 Dec 2025", LocalDate(2025, 12, 31).weekdayDayMonth(today, DateStyle.English))
        assertEquals("2025年12月31日(水)", LocalDate(2025, 12, 31).weekdayDayMonth(today, DateStyle.Japanese))
    }
}
