package com.faceentry.zenny.ui.home

import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.Transaction
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MonthSummaryTest {
    private val today = LocalDate(2026, 9, 8)

    private fun category(id: Int, name: String = "Cat $id") =
        Category(id.toString(), TransactionType.Expense, name, 0xFF000000 + id, "restaurant", isDefault = false, sortOrder = id)

    private var nextId = 0
    private fun transaction(amount: Long, on: LocalDate, categoryId: Int = 1) =
        Transaction((++nextId).toString(), TransactionType.Expense, amount, categoryId.toString(), "1", on, counterparty = null, memo = null)

    @Test
    fun `totals entries and daily average count only this month`() {
        val summary = summarizeMonth(
            listOf(
                transaction(1000, LocalDate(2026, 9, 8)),
                transaction(2000, LocalDate(2026, 9, 1)),
                transaction(9999, LocalDate(2026, 8, 31)),
                transaction(9999, LocalDate(2025, 9, 8))
            ),
            listOf(category(1)),
            today
        )

        assertEquals(3000L, summary.totalYen)
        assertEquals(2, summary.entries)
        assertEquals(375L, summary.dailyAverageYen)
    }

    @Test
    fun `compares with last month up to the same day`() {
        val summary = summarizeMonth(
            listOf(
                transaction(900, LocalDate(2026, 9, 3)),
                transaction(1000, LocalDate(2026, 8, 8)),
                transaction(5000, LocalDate(2026, 8, 9))
            ),
            listOf(category(1)),
            today
        )

        assertEquals(1000L, summary.previousSamePeriodYen)
        assertEquals(-10, summary.changePercent)
    }

    @Test
    fun `the same period is clamped to a shorter last month`() {
        val summary = summarizeMonth(
            listOf(
                transaction(300, LocalDate(2026, 3, 31)),
                transaction(200, LocalDate(2026, 2, 28)),
                transaction(100, LocalDate(2026, 2, 1))
            ),
            listOf(category(1)),
            LocalDate(2026, 3, 31)
        )

        assertEquals(300L, summary.previousSamePeriodYen)
        assertEquals(0, summary.changePercent)
    }

    @Test
    fun `nothing last month means no comparison`() {
        val summary = summarizeMonth(listOf(transaction(500, today)), listOf(category(1)), today)

        assertEquals(0L, summary.previousSamePeriodYen)
        assertNull(summary.changePercent)
    }

    @Test
    fun `the top five categories get bars and the rest share one`() {
        val categories = (1..7).map { category(it) }
        val transactions = listOf(
            transaction(600, today, 1), transaction(500, today, 2), transaction(400, today, 3),
            transaction(300, today, 4), transaction(200, today, 5), transaction(100, today, 6),
            transaction(50, today, 7),
            // A category that has since been deleted counts as "everything else".
            transaction(50, today, 99)
        )

        val summary = summarizeMonth(transactions, categories, today)

        assertEquals(listOf("1", "2", "3", "4", "5", null), summary.shares.map { it.category?.id })
        assertEquals(listOf(600L, 500L, 400L, 300L, 200L, 200L), summary.shares.map { it.amountYen })
        assertEquals(listOf(27, 23, 18, 14, 9, 9), summary.shares.map { it.percent })
        assertEquals(1f, summary.shares.first().barFraction)
        assertEquals(0.5f, summary.shares[3].barFraction)
        assertEquals("1", summary.topCategory?.id)
    }

    @Test
    fun `an empty month has no bars and no top category`() {
        val summary = summarizeMonth(listOf(transaction(500, LocalDate(2026, 8, 2))), listOf(category(1)), today)

        assertEquals(0L, summary.totalYen)
        assertEquals(0, summary.entries)
        assertEquals(emptyList(), summary.shares)
        assertNull(summary.topCategory)
        assertEquals(-100, summary.changePercent)
    }
}
