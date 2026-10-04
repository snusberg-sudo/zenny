package com.faceentry.zenny.data.domain

import kotlinx.datetime.LocalDate
import kotlin.math.roundToLong

/** [wire] is the backend's `type` string. A transaction or category without one is an expense. */
enum class TransactionType(val wire: String) {
    Expense("expense"),
    Income("income");

    companion object {
        fun fromWire(value: String?): TransactionType = entries.firstOrNull { it.wire == value } ?: Expense
    }
}

data class Transaction(
    val id: String,
    val type: TransactionType,
    /** Whole yen, always positive; [type] says which way it went. */
    val amountYen: Long,
    /** A category of the same [type]. */
    val categoryId: String,
    /** How an expense was paid, or where income landed. */
    val paymentMethodId: String,
    val occurredOn: LocalDate,
    /** The merchant for an expense, the payer for income. */
    val counterparty: String?,
    val memo: String?,
    /** What the receipt lists, in order; expenses only. Can cover less than [amountYen], never more. */
    val items: List<TransactionItem> = emptyList(),
    /** The [RecurringTransaction] it was logged from, if any. */
    val recurringId: String? = null
) {
    val isIncome: Boolean get() = type == TransactionType.Income

    val itemsTotalYen: Long get() = items.sumOf { it.lineTotalYen }

    /** What the items don't account for: tax rounding, a bag fee, lines nobody typed in. */
    val unitemizedYen: Long get() = amountYen - itemsTotalYen
}

/** One line of a receipt. */
data class TransactionItem(
    val name: String,
    /** Whole yen, tax included, as the receipt prints it. */
    val unitPriceYen: Long,
    /** Usually whole, but can be 0.5 (kg, a half portion); never zero or negative. */
    val quantity: Double = 1.0,
    /** 8 (Japan's reduced rate: food, newspapers) or 10; null when unknown. */
    val taxRate: Int? = null
) {
    val lineTotalYen: Long get() = (unitPriceYen * quantity).roundToLong()
}
