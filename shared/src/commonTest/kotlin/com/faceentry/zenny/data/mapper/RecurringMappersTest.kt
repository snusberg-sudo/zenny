package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.domain.Frequency
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.dto.RecurringTransactionDto
import com.faceentry.zenny.data.remote.dto.UpdateRecurringDto
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RecurringMappersTest {

    private val dto = RecurringTransactionDto(
        id = "4",
        type = null,
        name = "Netflix",
        amount = "1590.00",
        categoryId = "2",
        paymentMethodId = "3",
        frequency = "monthly",
        startDate = LocalDate(2026, 1, 2),
        nextDueOn = LocalDate(2026, 10, 2)
    )

    @Test
    fun `a decimal amount becomes whole yen and a missing type is an expense`() {
        val rule = dto.toDomain()

        assertEquals(1590L, rule.amountYen)
        assertEquals(TransactionType.Expense, rule.type)
        assertEquals(Frequency.Monthly, rule.frequency)
        assertEquals(LocalDate(2026, 10, 2), rule.nextDueOn)
    }

    @Test
    fun `an unknown frequency reads as monthly and a zero interval as one`() {
        val rule = dto.copy(frequency = "fortnightly", intervalCount = 0).toDomain()

        assertEquals(Frequency.Monthly, rule.frequency)
        assertEquals(1, rule.intervalCount)
    }

    @Test
    fun `a zero reminder means none`() {
        assertNull(dto.copy(remindDaysBefore = 0).toDomain().remindDaysBefore)
        assertEquals(2, dto.copy(remindDaysBefore = 2).toDomain().remindDaysBefore)
    }

    @Test
    fun `an update carries only what changed`() {
        val before = dto.toDomain()
        val after = before.copy(amountYen = 1890, nextDueOn = LocalDate(2026, 11, 2))

        assertEquals(UpdateRecurringDto(amount = 1890, nextDueOn = LocalDate(2026, 11, 2)), after.toUpdateDto(before))
        assertEquals(UpdateRecurringDto(), before.toUpdateDto(before))
    }

    @Test
    fun `turning the reminder off is sent as zero`() {
        val before = dto.copy(remindDaysBefore = 2).toDomain()

        assertEquals(UpdateRecurringDto(remindDaysBefore = 0), before.copy(remindDaysBefore = null).toUpdateDto(before))
    }
}
