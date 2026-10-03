package com.faceentry.zenny.ui.transaction

import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.domain.Transaction
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransactionFilterTest {
    private val today = LocalDate(2026, 2, 10)

    private fun transaction(amount: Long = 1000, on: LocalDate = today, category: String = "1", method: String = "1") =
        Transaction("1", TransactionType.Expense, amount, category, method, on, counterparty = null, memo = null)

    @Test
    fun `no filter matches everything`() {
        assertTrue(TransactionFilter().matches(transaction(on = LocalDate(2019, 1, 1)), today))
        assertEquals(0, TransactionFilter().activeCount)
    }

    @Test
    fun `this month runs from the 1st to today`() {
        assertEquals(LocalDate(2026, 2, 1)..today, TransactionFilter(range = DateRange.ThisMonth).dates(today))
    }

    @Test
    fun `last three months takes this month and the two whole months before it`() {
        val filter = TransactionFilter(range = DateRange.LastThreeMonths)

        assertEquals(LocalDate(2025, 12, 1)..today, filter.dates(today))
        assertTrue(filter.matches(transaction(on = LocalDate(2025, 12, 1)), today))
        assertFalse(filter.matches(transaction(on = LocalDate(2025, 11, 30)), today))
    }

    @Test
    fun `a custom range is inclusive at both ends`() {
        val filter = TransactionFilter(range = DateRange.Custom, customStart = LocalDate(2026, 1, 5), customEnd = LocalDate(2026, 1, 9))

        assertTrue(filter.matches(transaction(on = LocalDate(2026, 1, 5)), today))
        assertTrue(filter.matches(transaction(on = LocalDate(2026, 1, 9)), today))
        assertFalse(filter.matches(transaction(on = LocalDate(2026, 1, 10)), today))
    }

    @Test
    fun `amount bounds are inclusive and either may be missing`() {
        val both = TransactionFilter(minYen = 500, maxYen = 1000)
        assertTrue(both.matches(transaction(amount = 500), today))
        assertTrue(both.matches(transaction(amount = 1000), today))
        assertFalse(both.matches(transaction(amount = 1001), today))

        assertTrue(TransactionFilter(minYen = 500).matches(transaction(amount = 99_999), today))
        assertFalse(TransactionFilter(maxYen = 500).matches(transaction(amount = 501), today))
    }

    @Test
    fun `categories and payment methods each match any of those picked`() {
        val filter = TransactionFilter(categoryIds = setOf("1", "2"), paymentMethodIds = setOf("9"))

        assertTrue(filter.matches(transaction(category = "2", method = "9"), today))
        assertFalse(filter.matches(transaction(category = "3", method = "9"), today))
        assertFalse(filter.matches(transaction(category = "1", method = "1"), today))
    }

    @Test
    fun `each kind of filter counts once except picked categories and methods`() {
        val filter = TransactionFilter(
            categoryIds = setOf("1", "2"),
            paymentMethodIds = setOf("9"),
            range = DateRange.ThisMonth,
            minYen = 1,
            maxYen = 2
        )

        assertEquals(5, filter.activeCount)
    }

    @Test
    fun `typed amounts become bounds and blanks become none`() {
        assertEquals(1500L, "1500".toYenBound())
        assertNull("".toYenBound())
        assertNull("  ".toYenBound())
    }
}
