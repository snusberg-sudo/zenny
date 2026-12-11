package com.faceentry.zenny.ui.main

import com.faceentry.zenny.data.domain.Frequency
import com.faceentry.zenny.data.domain.TransactionType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MonthLedgerTest {
    @Test
    fun `bills are not everyday spending`() {
        val ledger = ledger(listOf(spend("1", 78_000, dec(1), rule = "5"), spend("2", 380, dec(1)), earn("3", 2400, dec(3))))

        assertEquals(78_380, ledger.spentYen)
        assertEquals(380, ledger.everydayYen)
        assertEquals(78_000, ledger.billsYen)
        assertEquals(2400, ledger.incomeYen)
        assertEquals(listOf("1"), ledger.bills?.entries?.map { it.id })
        assertEquals(listOf("2"), ledger.byCategory.flatMap { it.entries }.map { it.id })
    }

    @Test
    fun `this month compares with the same days of last month`() {
        val ledger = ledger(listOf(spend("1", 900, dec(2)), spend("2", 1000, nov(5)), spend("3", 5000, nov(20))))

        assertEquals(MonthCompare(diffYen = -100, month = nov(1), samePeriod = true), ledger.compare)
    }

    @Test
    fun `a past month compares with the whole month before`() {
        val october = listOf(LocalDate(2026, 10, 1), LocalDate(2026, 10, 31))
        val ledger = ledger(october.mapIndexed { i, day -> spend("$i", 1000, day) } + spend("9", 2500, nov(30)), month = nov(15))

        assertEquals(MonthCompare(diffYen = 500, month = LocalDate(2026, 10, 1), samePeriod = false), ledger.compare)
    }

    @Test
    fun `nothing to compare with gives null`() {
        assertNull(ledger(listOf(spend("1", 900, dec(2)), earn("2", 5000, nov(2)))).compare)
    }

    @Test
    fun `an entry in a missing category or method is grouped as other`() {
        val ledger = ledger(listOf(spend("1", 500, dec(2), category = "77", payment = "88"), spend("2", 300, dec(2))))

        assertEquals(800, ledger.everydayYen)
        assertEquals(listOf(null to 500L, "Groceries" to 300L), ledger.byCategory.map { it.name to it.totalYen })
        assertEquals(listOf(null to 500L, "PayPay" to 300L), ledger.byPayment.map { it.name to it.totalYen })
    }

    @Test
    fun `an empty month is all zeros`() {
        val ledger = ledger(emptyList())

        assertEquals(0, ledger.spentYen + ledger.everydayYen + ledger.billsYen + ledger.incomeYen)
        assertTrue(ledger.byCategory.isEmpty() && ledger.byPayment.isEmpty() && ledger.byDay.isEmpty() && ledger.latest.isEmpty())
        assertNull(ledger.bills)
        assertNull(ledger.compare)
    }

    @Test
    fun `a month with only salary is not empty`() {
        assertFalse(ledger(listOf(earn("1", 250_000, dec(5)))).isEmpty)
    }

    @Test
    fun `a month with only an unpaid bill is not empty`() {
        assertFalse(ledger(emptyList(), listOf(rule("1", "Netflix", dec(15)))).isEmpty)
    }

    @Test
    fun `a month with nothing is empty`() {
        assertTrue(ledger(emptyList()).isEmpty)
    }

    @Test
    fun `latest is the four newest purchases`() {
        val ledger = ledger((1..6).map { spend("$it", 100, dec(it)) } + earn("9", 100, dec(8)))

        assertEquals(listOf("6", "5", "4", "3"), ledger.latest.map { it.id })
    }

    @Test
    fun `upcoming lists this month and overdue`() {
        val rules = listOf(
            rule("1", "Netflix", dec(15)),
            rule("2", "Gym", nov(30)),
            rule("3", "Insurance", LocalDate(2027, 1, 5)),
            rule("4", "Salary", dec(25), type = TransactionType.Income),
            rule("5", "Paused", dec(20)).copy(isActive = false)
        )

        assertEquals(
            listOf("Gym" to nov(30), "Netflix" to dec(15), "Gym" to dec(30)),
            ledger(emptyList(), rules).upcoming.map { it.rule.name to it.dueOn }
        )
        assertTrue(ledger(emptyList(), rules, month = nov(1)).upcoming.isEmpty())
    }

    @Test
    fun `only the oldest unpaid one can be marked`() {
        val weekly = rule("1", "Cleaner", dec(17), frequency = Frequency.Weekly, start = dec(3)).copy(nextDueOn = dec(10))

        assertEquals(
            listOf(dec(10) to true, dec(17) to false),
            ledger(emptyList(), listOf(weekly)).upcoming.take(2).map { it.dueOn to it.canMark }
        )
    }

    @Test
    fun `a bill can be paid once the one before it has passed`() {
        val monthly = rule("1", "Phone", due = dec(25), start = LocalDate(2026, 6, 25))

        assertEquals(nov(25), monthly.previousDue())
        assertFalse(monthly.canLog(nov(25)))
        assertTrue(monthly.canLog(nov(26)))
        assertFalse(monthly.copy(isActive = false).canLog(dec(25)))
    }

    @Test
    fun `previous due of a first occurrence is one period earlier`() {
        assertEquals(nov(25), rule("1", "Phone", due = dec(25)).previousDue())
    }
}
