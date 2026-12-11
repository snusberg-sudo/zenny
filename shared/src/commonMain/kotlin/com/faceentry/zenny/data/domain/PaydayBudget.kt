package com.faceentry.zenny.data.domain

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** What is left of the last salary until the next one. Not a bank balance: money from before doesn't count. */
sealed interface PaydayBudget {
    /** No repeating income is set up. */
    data object NoSalary : PaydayBudget

    /** The first salary hasn't been due yet. */
    data class StartsOn(val payday: LocalDate) : PaydayBudget

    /** It should have arrived, but nobody has said so. */
    data class AskReceived(val ruleId: String, val dueOn: LocalDate) : PaydayBudget

    /** [leftYen] is below zero when the money runs out before [payday]. */
    data class Left(
        val leftYen: Long,
        val salaryYen: Long,
        val salaryOn: LocalDate,
        val otherIncomeYen: Long,
        val spentYen: Long,
        /** Unpaid bills due before [payday], overdue ones included. */
        val billsYen: Long,
        val payday: LocalDate
    ) : PaydayBudget
}

/** The period runs from the day the last salary was logged to the day before the next one is due. */
fun paydayBudget(transactions: List<Transaction>, rules: List<RecurringTransaction>, today: LocalDate): PaydayBudget {
    val salary = rules
        .filter { it.isIncome && it.dueOn(it.nextDueOn).isNotEmpty() }
        .maxByOrNull { it.monthlyYen }
        ?: return PaydayBudget.NoSalary
    val payday = salary.nextDueOn
    if (payday <= today) return PaydayBudget.AskReceived(salary.id, payday)

    val last = transactions.filter { it.isIncome && it.recurringId == salary.id }.maxByOrNull { it.occurredOn }
        ?: return PaydayBudget.StartsOn(payday)
    val period = transactions.filter { it.occurredOn >= last.occurredOn && it.occurredOn < payday }
    val otherIncome = period.filter { it.isIncome && it.id != last.id }.sumOf { it.amountYen }
    val spent = period.filter { !it.isIncome }.sumOf { it.amountYen }
    val lastDay = payday.minus(1, DateTimeUnit.DAY)
    val bills = rules.filter { !it.isIncome }.sumOf { it.amountYen * it.dueOn(lastDay).size }

    return PaydayBudget.Left(
        leftYen = last.amountYen + otherIncome - spent - bills,
        salaryYen = last.amountYen,
        salaryOn = last.occurredOn,
        otherIncomeYen = otherIncome,
        spentYen = spent,
        billsYen = bills,
        payday = payday
    )
}
