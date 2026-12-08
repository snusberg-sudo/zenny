package com.faceentry.zenny.data.export

import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.TransactionItem

private const val COLUMNS = "date,type,amount,category,payment method,shop,note,items"

/** Every entry, oldest first. The byte order mark is how Excel knows the Japanese in it is UTF-8. */
fun transactionsCsv(transactions: List<Transaction>, categories: List<Category>, payments: List<PaymentMethod>): String {
    val category = categories.associate { it.id to it.name }
    val payment = payments.associate { it.id to it.name }
    return buildString {
        append('﻿').append(COLUMNS).append("\r\n")
        transactions.sortedBy { it.occurredOn }.forEach { entry ->
            listOf(
                entry.occurredOn.toString(),
                entry.type.wire,
                entry.amountYen.toString(),
                category[entry.categoryId].orEmpty(),
                payment[entry.paymentMethodId].orEmpty(),
                entry.counterparty.orEmpty(),
                entry.memo.orEmpty(),
                entry.items.joinToString("; ") { it.cell() }
            ).joinTo(this, ",") { it.quoted() }
            append("\r\n")
        }
    }
}

private fun TransactionItem.cell(): String {
    val count = if (quantity % 1.0 == 0.0) quantity.toLong().toString() else quantity.toString()
    return if (count == "1") "$name ¥$lineTotalYen" else "$name x$count ¥$lineTotalYen"
}

private fun String.quoted(): String = if (any { it in ",\"\r\n" }) "\"" + replace("\"", "\"\"") + "\"" else this
