package com.faceentry.zenny.ui.components

import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate
import kotlinx.datetime.format
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.date_style

/** How dates are written: English ("Wed, Sep 30, 2026") or Japanese ("2026年9月30日(水)"). */
enum class DateStyle { English, Japanese }

/**
 * The style that goes with the strings on screen. Each strings.xml names its own (`date_style`), so
 * dates always match the language Compose picked, whether from the phone or a per-app setting.
 */
@Composable
fun dateStyle(): DateStyle = if (stringResource(Res.string.date_style) == "ja") DateStyle.Japanese else DateStyle.English

private val JapaneseWeekdays = DayOfWeekNames(listOf("月", "火", "水", "木", "金", "土", "日"))

private val EnglishFull = LocalDate.Format {
    dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED); chars(", ")
    monthName(MonthNames.ENGLISH_ABBREVIATED); char(' '); day(padding = Padding.NONE); chars(", ")
    year()
}
private val JapaneseFull = LocalDate.Format {
    year(); char('年'); monthNumber(padding = Padding.NONE); char('月'); day(padding = Padding.NONE); char('日')
    char('('); dayOfWeek(JapaneseWeekdays); char(')')
}
private val EnglishWeekdayDay = LocalDate.Format {
    dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED); chars(", ")
    monthName(MonthNames.ENGLISH_ABBREVIATED); char(' '); day(padding = Padding.NONE)
}
private val JapaneseWeekdayDay = LocalDate.Format {
    monthNumber(padding = Padding.NONE); char('月'); day(padding = Padding.NONE); char('日')
    char('('); dayOfWeek(JapaneseWeekdays); char(')')
}
private val EnglishMonthDay = LocalDate.Format { monthName(MonthNames.ENGLISH_ABBREVIATED); char(' '); day(padding = Padding.NONE) }
private val JapaneseMonthDay = LocalDate.Format { monthNumber(padding = Padding.NONE); char('月'); day(padding = Padding.NONE); char('日') }
private val EnglishMonth = LocalDate.Format { monthName(MonthNames.ENGLISH_FULL) }
private val EnglishShortMonth = LocalDate.Format { monthName(MonthNames.ENGLISH_ABBREVIATED) }
private val JapaneseMonth = LocalDate.Format { monthNumber(padding = Padding.NONE); char('月') }
private val EnglishMonthYear = LocalDate.Format { monthName(MonthNames.ENGLISH_FULL); char(' '); year() }
private val JapaneseMonthYear = LocalDate.Format { year(); char('年'); monthNumber(padding = Padding.NONE); char('月') }

/** "Wed, Sep 30, 2026" / "2026年9月30日(水)". */
fun LocalDate.fullDate(style: DateStyle): String =
    format(if (style == DateStyle.Japanese) JapaneseFull else EnglishFull)

/** "Fri, Sep 4" / "9月4日(金)"; the full date when it isn't [today]'s year. */
fun LocalDate.dayHeading(today: LocalDate, style: DateStyle): String = when {
    year != today.year -> fullDate(style)
    style == DateStyle.Japanese -> format(JapaneseWeekdayDay)
    else -> format(EnglishWeekdayDay)
}

/** "Sep 8" / "9月8日". */
fun LocalDate.monthDay(style: DateStyle): String =
    format(if (style == DateStyle.Japanese) JapaneseMonthDay else EnglishMonthDay)

/** "September" / "9月". */
fun LocalDate.monthName(style: DateStyle): String =
    format(if (style == DateStyle.Japanese) JapaneseMonth else EnglishMonth)

/** "Sep" / "9月", where space is short (under a chart bar). */
fun LocalDate.shortMonthName(style: DateStyle): String =
    format(if (style == DateStyle.Japanese) JapaneseMonth else EnglishShortMonth)

/** "September 2026" / "2026年9月". */
fun LocalDate.monthYear(style: DateStyle): String =
    format(if (style == DateStyle.Japanese) JapaneseMonthYear else EnglishMonthYear)

// The redesign puts the day first in English: "4 Sep". Japanese dates don't change.

private val EnglishDayMonth = LocalDate.Format { day(padding = Padding.NONE); char(' '); monthName(MonthNames.ENGLISH_ABBREVIATED) }
private val EnglishWeekdayDayMonth = LocalDate.Format {
    dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED); char(' ')
    day(padding = Padding.NONE); char(' '); monthName(MonthNames.ENGLISH_ABBREVIATED)
}

/** "4 Sep" / "9月4日". */
fun LocalDate.dayMonth(style: DateStyle): String =
    format(if (style == DateStyle.Japanese) JapaneseMonthDay else EnglishDayMonth)

/** "Fri 4 Sep" / "9月4日(金)"; with the year when it isn't [today]'s. */
fun LocalDate.weekdayDayMonth(today: LocalDate, style: DateStyle): String = when {
    style == DateStyle.Japanese -> dayHeading(today, style)
    year != today.year -> "${format(EnglishWeekdayDayMonth)} $year"
    else -> format(EnglishWeekdayDayMonth)
}
