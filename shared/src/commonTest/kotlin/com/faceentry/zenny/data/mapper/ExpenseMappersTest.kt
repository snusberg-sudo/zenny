package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.remote.dto.ExpenseDto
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
}
