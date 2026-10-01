package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.domain.Expense
import com.faceentry.zenny.data.remote.dto.ExpenseDto
import com.faceentry.zenny.data.remote.dto.UpdateExpenseDto
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExpenseMappersTest {

    @Test
    fun `decimal and integer amounts both become whole yen`() {
        assertEquals(1320L, "1320.00".toYen())
        assertEquals(1320L, "1320".toYen())
        assertEquals(0L, "".toYen())
    }

    @Test
    fun `blank merchant and memo become null`() {
        val expense = ExpenseDto("1", "500", "2", "3", LocalDate(2026, 9, 30), merchantName = " ", memo = "").toDomain()

        assertEquals(500L, expense.amountYen)
        assertEquals("2", expense.categoryId)
        assertEquals("3", expense.paymentMethodId)
        assertNull(expense.merchant)
        assertNull(expense.memo)
    }

    @Test
    fun `an update carries only what changed and clears with an empty string`() {
        val before = Expense("1", 1320, "2", "3", LocalDate(2026, 9, 7), merchant = "Lawson", memo = "Lunch")
        val after = before.copy(amountYen = 1500, memo = null)

        assertEquals(UpdateExpenseDto(amount = 1500, memo = ""), after.toUpdateDto(before))
    }

    @Test
    fun `an unchanged expense makes an empty update`() {
        val expense = Expense("1", 1320, "2", "3", LocalDate(2026, 9, 7), merchant = null, memo = null)

        assertEquals(UpdateExpenseDto(), expense.toUpdateDto(expense))
    }
}
