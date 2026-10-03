package com.faceentry.zenny.ui.home

import androidx.compose.runtime.Immutable
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.Transaction
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** One bar in "Where it went". [category] is null for the "Everything else" bar. */
@Immutable
data class CategoryShare(
    val category: Category?,
    val amountYen: Long,
    /** Share of the month's total, rounded to a whole percent. */
    val percent: Int,
    /** Bar length relative to the longest bar, 0..1. */
    val barFraction: Float
)

@Immutable
data class MonthSummary(
    val totalYen: Long,
    val entries: Int,
    /** The total over the days so far, today included. */
    val dailyAverageYen: Long,
    val topCategory: Category?,
    /** Spent last month up to the same day. */
    val previousSamePeriodYen: Long,
    /** Change against [previousSamePeriodYen]; null when last month had nothing to compare with. */
    val changePercent: Int?,
    val shares: List<CategoryShare>
)

/** How many categories get their own bar; the rest share one. */
internal const val TOP_CATEGORIES = 5

internal fun summarizeMonth(transactions: List<Transaction>, categories: List<Category>, today: LocalDate): MonthSummary {
    val thisMonth = transactions.filter { it.occurredOn.year == today.year && it.occurredOn.month == today.month }
    val total = thisMonth.sumOf { it.amountYen }

    // Same day last month, clamped to its length: on Mar 31, February up to the 28th (or 29th).
    val previousEnd = today.minus(1, DateTimeUnit.MONTH)
    val previousStart = LocalDate(previousEnd.year, previousEnd.month, 1)
    val previous = transactions.filter { it.occurredOn in previousStart..previousEnd }.sumOf { it.amountYen }

    val shares = categoryShares(thisMonth, categories, top = TOP_CATEGORIES)

    return MonthSummary(
        totalYen = total,
        entries = thisMonth.size,
        dailyAverageYen = total / today.day,
        topCategory = shares.firstOrNull()?.category,
        previousSamePeriodYen = previous,
        changePercent = if (previous == 0L) null else percentOf(total - previous, previous),
        shares = shares
    )
}

/**
 * [transactions] totalled by category, largest first. Past the first [top] categories the rest share one
 * bar with a null category; so does spending in a since-deleted category, which has no name or colour.
 */
internal fun categoryShares(transactions: List<Transaction>, categories: List<Category>, top: Int = Int.MAX_VALUE): List<CategoryShare> {
    val total = transactions.sumOf { it.amountYen }
    val categoriesById = categories.associateBy { it.id }
    val byCategory = transactions
        .groupBy { categoriesById[it.categoryId] }
        .mapValues { (_, list) -> list.sumOf { it.amountYen } }
    val ranked = byCategory.filterKeys { it != null }.toList().sortedByDescending { it.second }
    val rest = ranked.drop(top).sumOf { it.second } + (byCategory[null] ?: 0L)

    val bars: List<Pair<Category?, Long>> = ranked.take(top) + listOfNotNull((null to rest).takeIf { rest > 0 })
    val longest = bars.maxOfOrNull { it.second } ?: 0L

    return bars.map { (category, amount) ->
        CategoryShare(
            category = category,
            amountYen = amount,
            percent = percentOf(amount, total),
            barFraction = if (longest == 0L) 0f else amount.toFloat() / longest
        )
    }
}

/** [part] as a whole percent of [whole], rounded half away from zero. */
internal fun percentOf(part: Long, whole: Long): Int {
    if (whole == 0L) return 0
    val scaled = part * 200 / whole
    return ((scaled + if (scaled >= 0) 1 else -1) / 2).toInt()
}
