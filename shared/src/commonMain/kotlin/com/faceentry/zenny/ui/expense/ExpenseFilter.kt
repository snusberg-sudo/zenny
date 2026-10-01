package com.faceentry.zenny.ui.expense

import androidx.compose.runtime.Immutable
import com.faceentry.zenny.data.domain.Expense
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

enum class DateRange { AllTime, ThisMonth, LastThreeMonths, Custom }

/** What the Expenses tab is narrowed to, besides the search text. Empty sets mean "any". */
@Immutable
data class ExpenseFilter(
    val categoryIds: Set<String> = emptySet(),
    val paymentMethodIds: Set<String> = emptySet(),
    val range: DateRange = DateRange.AllTime,
    /** Both set when [range] is [DateRange.Custom], inclusive. */
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
    val minYen: Long? = null,
    val maxYen: Long? = null
) {
    /** One per category or payment method picked, plus one each for a date range and an amount range. */
    val activeCount: Int
        get() = categoryIds.size + paymentMethodIds.size +
            (if (range != DateRange.AllTime) 1 else 0) +
            (if (minYen != null || maxYen != null) 1 else 0)

    val isActive: Boolean get() = activeCount > 0

    /** The days [range] covers on [today], or null for all of them. */
    fun dates(today: LocalDate): ClosedRange<LocalDate>? {
        val monthStart = LocalDate(today.year, today.month, 1)
        return when (range) {
            DateRange.AllTime -> null
            DateRange.ThisMonth -> monthStart..today
            // This month and the two before it, whole.
            DateRange.LastThreeMonths -> monthStart.minus(2, DateTimeUnit.MONTH)..today
            DateRange.Custom -> if (customStart != null && customEnd != null) customStart..customEnd else null
        }
    }

    fun matches(expense: Expense, today: LocalDate): Boolean =
        (categoryIds.isEmpty() || expense.categoryId in categoryIds) &&
            (paymentMethodIds.isEmpty() || expense.paymentMethodId in paymentMethodIds) &&
            (dates(today)?.let { expense.spentOn in it } ?: true) &&
            (minYen == null || expense.amountYen >= minYen) &&
            (maxYen == null || expense.amountYen <= maxYen)
}

/** What's typed in an amount box: digits only, so anything else (or nothing) is no bound. */
internal fun String.toYenBound(): Long? = trim().takeIf { it.isNotEmpty() }?.toLongOrNull()
