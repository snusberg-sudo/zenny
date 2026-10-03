package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.remote.dto.ExpenseDto
import com.faceentry.zenny.data.remote.dto.UpdateExpenseDto
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TransactionMappersTest {

    @Test
    fun `decimal and integer amounts both become whole yen`() {
        assertEquals(1320L, "1320.00".toYen())
        assertEquals(1320L, "1320".toYen())
        assertEquals(0L, "".toYen())
    }

    @Test
    fun `blank counterparty and memo become null`() {
        val transaction = ExpenseDto("1", null, "500", "2", "3", LocalDate(2026, 9, 30), merchantName = " ", memo = "").toDomain()

        assertEquals(500L, transaction.amountYen)
        assertEquals("2", transaction.categoryId)
        assertEquals("3", transaction.paymentMethodId)
        assertNull(transaction.counterparty)
        assertNull(transaction.memo)
    }

    @Test
    fun `an update carries only what changed and clears with an empty string`() {
        val before = Transaction("1", TransactionType.Expense, 1320, "2", "3", LocalDate(2026, 9, 7), counterparty = "Lawson", memo = "Lunch")
        val after = before.copy(amountYen = 1500, memo = null)

        assertEquals(UpdateExpenseDto(amount = 1500, memo = ""), after.toUpdateDto(before))
    }

    @Test
    fun `an unchanged transaction makes an empty update`() {
        val transaction = Transaction("1", TransactionType.Expense, 1320, "2", "3", LocalDate(2026, 9, 7), counterparty = null, memo = null)

        assertEquals(UpdateExpenseDto(), transaction.toUpdateDto(transaction))
    }

    @Test
    fun `a missing or unknown type is an expense and income is income`() {
        assertEquals(TransactionType.Expense, ExpenseDto("1", null, "500", "2", "3", LocalDate(2026, 9, 30)).toDomain().type)
        assertEquals(TransactionType.Expense, ExpenseDto("1", "refund", "500", "2", "3", LocalDate(2026, 9, 30)).toDomain().type)
        assertEquals(TransactionType.Income, ExpenseDto("1", "income", "500", "2", "3", LocalDate(2026, 9, 30)).toDomain().type)
    }
}
