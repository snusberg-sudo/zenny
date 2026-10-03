package com.faceentry.zenny.data.domain

import kotlinx.datetime.LocalDate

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
    val memo: String?
) {
    val isIncome: Boolean get() = type == TransactionType.Income
}
