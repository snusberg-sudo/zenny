package com.faceentry.zenny.ui.stats

import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.domain.Transaction
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class MonthStatsTest {
    private var nextId = 0
    private fun transaction(amount: Long, on: LocalDate, categoryId: Int = 1) =
        Transaction((++nextId).toString(), TransactionType.Expense, amount, categoryId.toString(), "1", on, counterparty = null, memo = null)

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
}
