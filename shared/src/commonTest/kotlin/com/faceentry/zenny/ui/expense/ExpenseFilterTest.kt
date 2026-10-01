package com.faceentry.zenny.ui.expense

import com.faceentry.zenny.data.domain.Expense
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExpenseFilterTest {
    private val today = LocalDate(2026, 2, 10)

    private fun expense(amount: Long = 1000, on: LocalDate = today, category: String = "1", method: String = "1") =
        Expense("1", amount, category, method, on, merchant = null, memo = null)

    @Test
    fun `no filter matches everything`() {
        assertTrue(ExpenseFilter().matches(expense(on = LocalDate(2019, 1, 1)), today))
        assertEquals(0, ExpenseFilter().activeCount)
    }

    @Test
    fun `this month runs from the 1st to today`() {
        assertEquals(LocalDate(2026, 2, 1)..today, ExpenseFilter(range = DateRange.ThisMonth).dates(today))
    }

    @Test
    fun `last three months takes this month and the two whole months before it`() {
        val filter = ExpenseFilter(range = DateRange.LastThreeMonths)

        assertEquals(LocalDate(2025, 12, 1)..today, filter.dates(today))
        assertTrue(filter.matches(expense(on = LocalDate(2025, 12, 1)), today))
        assertFalse(filter.matches(expense(on = LocalDate(2025, 11, 30)), today))
    }

    @Test
    fun `a custom range is inclusive at both ends`() {
        val filter = ExpenseFilter(range = DateRange.Custom, customStart = LocalDate(2026, 1, 5), customEnd = LocalDate(2026, 1, 9))

        assertTrue(filter.matches(expense(on = LocalDate(2026, 1, 5)), today))
        assertTrue(filter.matches(expense(on = LocalDate(2026, 1, 9)), today))
        assertFalse(filter.matches(expense(on = LocalDate(2026, 1, 10)), today))
    }

    @Test
    fun `amount bounds are inclusive and either may be missing`() {
        val both = ExpenseFilter(minYen = 500, maxYen = 1000)
        assertTrue(both.matches(expense(amount = 500), today))
        assertTrue(both.matches(expense(amount = 1000), today))
        assertFalse(both.matches(expense(amount = 1001), today))

        assertTrue(ExpenseFilter(minYen = 500).matches(expense(amount = 99_999), today))
        assertFalse(ExpenseFilter(maxYen = 500).matches(expense(amount = 501), today))
    }

    @Test
    fun `categories and payment methods each match any of those picked`() {
        val filter = ExpenseFilter(categoryIds = setOf("1", "2"), paymentMethodIds = setOf("9"))

        assertTrue(filter.matches(expense(category = "2", method = "9"), today))
        assertFalse(filter.matches(expense(category = "3", method = "9"), today))
        assertFalse(filter.matches(expense(category = "1", method = "1"), today))
    }

    @Test
    fun `each kind of filter counts once except picked categories and methods`() {
        val filter = ExpenseFilter(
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
