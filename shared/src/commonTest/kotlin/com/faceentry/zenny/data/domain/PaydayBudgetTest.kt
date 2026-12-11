package com.faceentry.zenny.data.domain

import com.faceentry.zenny.ui.main.dec
import com.faceentry.zenny.ui.main.earn
import com.faceentry.zenny.ui.main.nov
import com.faceentry.zenny.ui.main.rule
import com.faceentry.zenny.ui.main.spend
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PaydayBudgetTest {
    private val today = dec(8)

    private fun salary(due: LocalDate, yen: Long = 268_000, id: String = "pay") =
        rule(id, "Salary", due, yen, start = LocalDate(2026, 1, 25), type = TransactionType.Income)

    private fun paid(on: LocalDate, yen: Long = 268_000) = earn("salary", yen, on, rule = "pay")

    private fun left(transactions: List<Transaction>, rules: List<RecurringTransaction>, on: LocalDate = today) =
        assertIs<PaydayBudget.Left>(paydayBudget(transactions, rules, on))

    @Test
    fun `counts from the last salary to the next`() {
        val budget = left(
            listOf(paid(nov(25)), spend("1", 45_000, nov(27)), spend("2", 15_000, dec(3)), earn("3", 2_400, dec(3))),
            listOf(salary(dec(25)), rule("a", "Netflix", dec(15), 1_590), rule("b", "Electricity", dec(20), 6_800))
        )

        assertEquals(
            PaydayBudget.Left(
                leftYen = 202_010, salaryYen = 268_000, salaryOn = nov(25),
                otherIncomeYen = 2_400, spentYen = 60_000, billsYen = 8_390, payday = dec(25)
            ),
            budget
        )
    }

    @Test
    fun `a bill due on payday belongs to the next period`() {
        assertEquals(0, left(listOf(paid(nov(25))), listOf(salary(dec(25)), rule("a", "Phone", dec(25), 2_980))).billsYen)
    }

    @Test
    fun `an overdue bill still counts`() {
        assertEquals(2_980, left(listOf(paid(nov(25))), listOf(salary(dec(25)), rule("a", "Phone", dec(1), 2_980))).billsYen)
    }

    @Test
    fun `a weekly bill counts every time it falls before payday`() {
        val weekly = rule("a", "Lesson", dec(10), 1_000, Frequency.Weekly)

        assertEquals(3_000, left(listOf(paid(nov(25))), listOf(salary(dec(25)), weekly)).billsYen)
    }

    @Test
    fun `spending before the salary is ignored`() {
        val budget = left(listOf(paid(nov(25)), spend("1", 9_000, nov(24)), spend("2", 500, nov(25))), listOf(salary(dec(25))))

        assertEquals(500, budget.spentYen)
        assertEquals(267_500, budget.leftYen)
    }

    @Test
    fun `below zero is negative`() {
        assertEquals(-2_000, left(listOf(paid(nov(25)), spend("1", 270_000, dec(1))), listOf(salary(dec(25)))).leftYen)
    }

    @Test
    fun `works across new year`() {
        val budget = left(
            listOf(paid(dec(25)), spend("1", 8_000, LocalDate(2027, 1, 2))),
            listOf(salary(LocalDate(2027, 1, 25))),
            on = LocalDate(2027, 1, 3)
        )

        assertEquals(260_000, budget.leftYen)
        assertEquals(LocalDate(2027, 1, 25), budget.payday)
    }

    @Test
    fun `salary logged early starts the period early`() {
        val budget = left(
            listOf(paid(dec(23)), spend("1", 3_000, dec(22)), spend("2", 1_000, dec(24))),
            listOf(salary(LocalDate(2027, 1, 25))),
            on = dec(24)
        )

        assertEquals(dec(23), budget.salaryOn)
        assertEquals(267_000, budget.leftYen)
    }

    @Test
    fun `due today and not logged asks`() {
        assertEquals(PaydayBudget.AskReceived("pay", dec(25)), paydayBudget(listOf(paid(nov(25))), listOf(salary(dec(25))), dec(25)))
    }

    @Test
    fun `never logged and not due starts on payday`() {
        assertEquals(PaydayBudget.StartsOn(dec(25)), paydayBudget(listOf(earn("1", 500, dec(1))), listOf(salary(dec(25))), today))
    }

    @Test
    fun `no repeating income means no salary`() {
        assertEquals(PaydayBudget.NoSalary, paydayBudget(listOf(earn("1", 500, dec(1))), listOf(rule("a", "Rent", dec(1))), today))
    }

    @Test
    fun `a paused salary does not count`() {
        assertEquals(PaydayBudget.NoSalary, paydayBudget(listOf(paid(nov(25))), listOf(salary(dec(25)).copy(isActive = false)), today))
    }

    @Test
    fun `the largest of two salaries wins`() {
        val side = salary(dec(10), 30_000, id = "side")

        assertEquals(dec(25), left(listOf(paid(nov(25))), listOf(side, salary(dec(25)))).payday)
    }
}
