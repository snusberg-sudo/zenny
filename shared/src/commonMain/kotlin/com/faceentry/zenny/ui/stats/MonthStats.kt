package com.faceentry.zenny.ui.stats

import androidx.compose.runtime.Immutable
import com.faceentry.zenny.data.domain.Transaction
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** A calendar month, as its first day. */
internal fun LocalDate.monthStart(): LocalDate = LocalDate(year, month, 1)

@Immutable
data class MonthTotal(
    /** First day of the month. */
    val month: LocalDate,
    val totalYen: Long
)

/** Totals for the [count] months ending with [lastMonth], oldest first. */
internal fun monthTotals(transactions: List<Transaction>, lastMonth: LocalDate, count: Int): List<MonthTotal> {
    val byMonth = transactions.groupBy { it.occurredOn.monthStart() }.mapValues { (_, list) -> list.sumOf { it.amountYen } }
    val last = lastMonth.monthStart()
    return (count - 1 downTo 0).map { back ->
        val month = last.minus(back, DateTimeUnit.MONTH)
        MonthTotal(month, byMonth[month] ?: 0L)
    }
}

/** The month after [month]. */
internal fun nextMonth(month: LocalDate): LocalDate = month.monthStart().plus(1, DateTimeUnit.MONTH)

/** The month before [month]. */
internal fun previousMonth(month: LocalDate): LocalDate = month.monthStart().minus(1, DateTimeUnit.MONTH)
