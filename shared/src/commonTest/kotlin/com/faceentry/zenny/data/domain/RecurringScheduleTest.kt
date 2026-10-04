package com.faceentry.zenny.data.domain

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecurringScheduleTest {

    private fun rule(
        frequency: Frequency = Frequency.Monthly,
        start: LocalDate = LocalDate(2026, 1, 31),
        nextDueOn: LocalDate = start,
        endDate: LocalDate? = null,
        amountYen: Long = 1590,
        intervalCount: Int = 1,
        isActive: Boolean = true
    ) = RecurringTransaction(
        id = "1", type = TransactionType.Expense, name = "Rent", amountYen = amountYen, categoryId = "1",
        paymentMethodId = "1", frequency = frequency, intervalCount = intervalCount, startDate = start,
        endDate = endDate, nextDueOn = nextDueOn, remindDaysBefore = null, isActive = isActive
    )

    @Test
    fun `a monthly bill on the 31st falls on the last of short months and returns to the 31st`() {
        val rent = rule()

        assertEquals(LocalDate(2026, 2, 28), rent.occurrenceAfter(LocalDate(2026, 1, 31)))
        assertEquals(LocalDate(2026, 3, 31), rent.occurrenceAfter(LocalDate(2026, 2, 28)))
        assertEquals(LocalDate(2026, 4, 30), rent.occurrenceAfter(LocalDate(2026, 3, 31)))
    }

    @Test
    fun `a yearly charge from Feb 29 falls on Feb 28 in common years`() {
        val yearly = rule(Frequency.Yearly, start = LocalDate(2028, 2, 29))

        assertEquals(LocalDate(2029, 2, 28), yearly.occurrenceAfter(LocalDate(2028, 2, 29)))
        assertEquals(LocalDate(2032, 2, 29), yearly.occurrenceAfter(LocalDate(2031, 2, 28)))
    }

    @Test
    fun `weekly steps seven days and every second month skips one`() {
        assertEquals(LocalDate(2026, 10, 9), rule(Frequency.Weekly, start = LocalDate(2026, 10, 2)).occurrenceAfter(LocalDate(2026, 10, 2)))
        assertEquals(
            LocalDate(2026, 3, 15),
            rule(start = LocalDate(2026, 1, 15), intervalCount = 2).occurrenceAfter(LocalDate(2026, 1, 15))
        )
    }

    @Test
    fun `a date before the start gives the start`() {
        assertEquals(LocalDate(2026, 1, 31), rule().occurrenceAfter(LocalDate(2025, 12, 1)))
    }

    @Test
    fun `nothing comes after the end date`() {
        assertNull(rule(endDate = LocalDate(2026, 2, 27)).occurrenceAfter(LocalDate(2026, 1, 31)))
    }

    @Test
    fun `every missed occurrence is due oldest first`() {
        val due = rule(start = LocalDate(2026, 7, 2)).dueOn(today = LocalDate(2026, 10, 4))

        assertEquals(
            listOf(LocalDate(2026, 7, 2), LocalDate(2026, 8, 2), LocalDate(2026, 9, 2), LocalDate(2026, 10, 2)),
            due
        )
    }

    @Test
    fun `due counts from next_due_on and stops at the end date`() {
        val due = rule(
            start = LocalDate(2026, 7, 2),
            nextDueOn = LocalDate(2026, 9, 2),
            endDate = LocalDate(2026, 9, 30)
        ).dueOn(today = LocalDate(2026, 10, 4))

        assertEquals(listOf(LocalDate(2026, 9, 2)), due)
    }

    @Test
    fun `nothing is due before next_due_on or while paused`() {
        assertTrue(rule(start = LocalDate(2026, 10, 5)).dueOn(LocalDate(2026, 10, 4)).isEmpty())
        assertTrue(rule(start = LocalDate(2026, 7, 2), isActive = false).dueOn(LocalDate(2026, 10, 4)).isEmpty())
    }

    @Test
    fun `the monthly figure spreads weekly and yearly amounts over twelve months`() {
        assertEquals(1590L, rule(amountYen = 1590).monthlyYen)
        assertEquals(492L, rule(Frequency.Yearly, amountYen = 5900).monthlyYen)
        assertEquals(4333L, rule(Frequency.Weekly, amountYen = 1000).monthlyYen)
        assertEquals(795L, rule(amountYen = 1590, intervalCount = 2).monthlyYen)
    }
}
