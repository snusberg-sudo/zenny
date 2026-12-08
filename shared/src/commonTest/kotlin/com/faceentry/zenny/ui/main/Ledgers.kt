package com.faceentry.zenny.ui.main

import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.Frequency
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.TransactionType
import kotlinx.datetime.LocalDate

// Shared by the ledger and scene tests. Today is 8 December 2026.

internal val Today = LocalDate(2026, 12, 8)

internal val Categories = listOf("Groceries", "Eating out", "Coffee").mapIndexed { i, name ->
    Category("${i + 1}", TransactionType.Expense, name, 0xFF000000, "restaurant", false, i)
} + Category("9", TransactionType.Income, "Salary", 0xFF000000, "work", false, 9)

internal val Payments = listOf("PayPay", "Cash").mapIndexed { i, name ->
    PaymentMethod("${i + 1}", name, PaymentType.Cash, note = null, isDefault = i == 0)
}

internal fun dec(day: Int) = LocalDate(2026, 12, day)
internal fun nov(day: Int) = LocalDate(2026, 11, day)

internal fun spend(
    id: String,
    yen: Long,
    on: LocalDate,
    category: String = "1",
    payment: String = "1",
    name: String? = null,
    memo: String? = null,
    rule: String? = null
) = Transaction(id, TransactionType.Expense, yen, category, payment, on, name, memo, recurringId = rule)

internal fun earn(id: String, yen: Long, on: LocalDate, rule: String? = null) =
    Transaction(id, TransactionType.Income, yen, "9", "1", on, "Work", null, recurringId = rule)

internal fun rule(
    id: String,
    name: String,
    due: LocalDate,
    yen: Long = 1000,
    frequency: Frequency = Frequency.Monthly,
    start: LocalDate = due,
    type: TransactionType = TransactionType.Expense
) = RecurringTransaction(id, type, name, yen, "1", "1", frequency, 1, start, null, due, null, true)

internal fun ledger(
    transactions: List<Transaction>,
    rules: List<RecurringTransaction> = emptyList(),
    month: LocalDate = Today
) = monthLedger(transactions, Categories, Payments, rules, month, Today)
