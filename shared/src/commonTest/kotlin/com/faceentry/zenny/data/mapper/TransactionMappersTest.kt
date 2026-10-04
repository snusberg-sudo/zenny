package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.remote.dto.SendExpenseItemDto
import com.faceentry.zenny.data.remote.dto.ExpenseItemDto
import com.faceentry.zenny.data.domain.TransactionItem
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

    @Test
    fun `items are read leniently in sort order`() {
        val dto = ExpenseDto(
            "1", null, "3480.00", "2", "3", LocalDate(2026, 9, 7),
            items = listOf(
                ExpenseItemDto("Bacon", "348.00", "2.000", taxRate = 8, sortOrder = 1),
                ExpenseItemDto("Milk", "218", sortOrder = 0),
                ExpenseItemDto("Chicken", "580.00", "nonsense", sortOrder = 2)
            )
        )

        val items = dto.toDomain().items

        assertEquals(listOf("Milk", "Bacon", "Chicken"), items.map { it.name })
        assertEquals(listOf(218L, 348L, 580L), items.map { it.unitPriceYen })
        assertEquals(listOf(1.0, 2.0, 1.0), items.map { it.quantity })
        assertEquals(8, items[1].taxRate)
        assertEquals(696L, items[1].lineTotalYen)
        assertEquals(1_494L, dto.toDomain().itemsTotalYen)
    }

    @Test
    fun `an update sends the whole item list only when it changed`() {
        val before = Transaction(
            "1", TransactionType.Expense, 1320, "2", "3", LocalDate(2026, 9, 7), null, null,
            items = listOf(TransactionItem("Milk", 218))
        )

        assertNull(before.copy(amountYen = 1400).toUpdateDto(before).items)
        assertEquals(emptyList(), before.copy(items = emptyList()).toUpdateDto(before).items)
        assertEquals(
            listOf(SendExpenseItemDto("Milk", 218, 2.0, lineTotal = 436, sortOrder = 0)),
            before.copy(items = listOf(TransactionItem("Milk", 218, 2.0))).toUpdateDto(before).items
        )
    }

    @Test
    fun `a transaction logged from a recurring one keeps its id`() {
        val dto = ExpenseDto("1", null, "1590", "2", "3", LocalDate(2026, 10, 2))

        assertEquals("4", dto.copy(recurringTransactionId = "4").toDomain().recurringId)
        assertNull(dto.toDomain().recurringId)
    }
}
