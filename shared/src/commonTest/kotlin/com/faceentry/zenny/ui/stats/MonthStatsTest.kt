package com.faceentry.zenny.ui.stats

import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.Transaction
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MonthStatsTest {
    private val today = LocalDate(2026, 9, 8)
    private val categories = (1..7).map { Category(it.toString(), TransactionType.Expense, "Cat $it", 0xFF000000 + it, "restaurant", false, it) }

    private var nextId = 0
    private fun transaction(amount: Long, on: LocalDate, categoryId: Int = 1) =
        Transaction((++nextId).toString(), TransactionType.Expense, amount, categoryId.toString(), "1", on, counterparty = null, memo = null)

    @Test
    fun `a past month compares with the whole month before it`() {
        val stats = monthStats(
            listOf(
                transaction(1200, LocalDate(2026, 7, 31)),
                transaction(1000, LocalDate(2026, 6, 1)),
                transaction(1000, LocalDate(2026, 6, 30))
            ),
            categories,
            month = LocalDate(2026, 7, 15),
            today = today
        )

        assertEquals(LocalDate(2026, 7, 1), stats.month)
        assertEquals(1200L, stats.totalYen)
        assertEquals(2000L, stats.previousYen)
        assertEquals(-40, stats.changePercent)
    }

    @Test
    fun `the current month compares with last month up to the same day`() {
        val stats = monthStats(
            listOf(
                transaction(1500, LocalDate(2026, 9, 2)),
                transaction(1000, LocalDate(2026, 8, 8)),
                transaction(9000, LocalDate(2026, 8, 9))
            ),
            categories,
            month = today,
            today = today
        )

        assertEquals(1000L, stats.previousYen)
        assertEquals(50, stats.changePercent)
    }

    @Test
    fun `every category gets a share with no top five cut off`() {
        val transactions = (1..7).map { transaction(it * 100L, today, it) } + transaction(50, today, categoryId = 99)

        val stats = monthStats(transactions, categories, today, today)

        assertEquals(listOf("7", "6", "5", "4", "3", "2", "1", null), stats.shares.map { it.category?.id })
        assertEquals(8, stats.entries)
        assertEquals(2850L, stats.totalYen)
    }

    @Test
    fun `nothing in the previous period means no comparison`() {
        val stats = monthStats(listOf(transaction(500, today)), categories, today, today)

        assertNull(stats.changePercent)
    }

    @Test
    fun `month totals run oldest first across a year boundary`() {
        val totals = monthTotals(
            listOf(
                transaction(100, LocalDate(2026, 2, 3)),
                transaction(200, LocalDate(2026, 2, 27)),
                transaction(300, LocalDate(2025, 11, 30)),
                transaction(999, LocalDate(2025, 9, 1))
            ),
            lastMonth = LocalDate(2026, 2, 14),
            count = 4
        )

        assertEquals(
            listOf(LocalDate(2025, 11, 1), LocalDate(2025, 12, 1), LocalDate(2026, 1, 1), LocalDate(2026, 2, 1)),
            totals.map { it.month }
        )
        assertEquals(listOf(300L, 0L, 0L, 300L), totals.map { it.totalYen })
    }

    @Test
    fun `compact amounts round to thousands`() {
        assertEquals("0", compactYen(0))
        assertEquals("980", compactYen(980))
        assertEquals("38k", compactYen(38_420))
        assertEquals("39k", compactYen(38_500))
    }
}
