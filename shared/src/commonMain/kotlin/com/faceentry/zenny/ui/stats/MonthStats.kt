package com.faceentry.zenny.ui.stats

import androidx.compose.runtime.Immutable
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.ui.home.CategoryShare
import com.faceentry.zenny.ui.home.categoryShares
import com.faceentry.zenny.ui.home.percentOf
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

@Immutable
data class MonthStats(
    /** First day of the month shown. */
    val month: LocalDate,
    val totalYen: Long,
    val entries: Int,
    /** Every category, largest first; spending in deleted categories last, with a null category. */
    val shares: List<CategoryShare>,
    /** What the comparison is against: the whole previous month, or for the current month the same days of it. */
    val previousYen: Long,
    /** Null when the previous period had nothing to compare with. */
    val changePercent: Int?
)

internal fun monthStats(transactions: List<Transaction>, categories: List<Category>, month: LocalDate, today: LocalDate): MonthStats {
    val start = month.monthStart()
    val inMonth = transactions.filter { it.occurredOn.monthStart() == start }
    val total = inMonth.sumOf { it.amountYen }

    // The current month is only partly over: compare it with last month up to the same day, as Home does.
    val previousStart = start.minus(1, DateTimeUnit.MONTH)
    val previousEnd = if (start == today.monthStart()) today.minus(1, DateTimeUnit.MONTH) else start.minus(1, DateTimeUnit.DAY)
    val previous = transactions.filter { it.occurredOn in previousStart..previousEnd }.sumOf { it.amountYen }

    return MonthStats(
        month = start,
        totalYen = total,
        entries = inMonth.size,
        shares = categoryShares(inMonth, categories),
        previousYen = previous,
        changePercent = if (previous == 0L) null else percentOf(total - previous, previous)
    )
}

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
