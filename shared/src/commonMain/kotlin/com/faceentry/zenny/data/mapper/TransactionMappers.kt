package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.TransactionItem
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.dto.ExpenseDto
import com.faceentry.zenny.data.remote.dto.ExpenseItemDto
import com.faceentry.zenny.data.remote.dto.SendExpenseItemDto
import com.faceentry.zenny.data.remote.dto.UpdateExpenseDto

// The backend still calls the resource "expenses"; the app models both directions as a Transaction.

fun ExpenseDto.toDomain(): Transaction = Transaction(
    id = id,
    type = TransactionType.fromWire(type),
    amountYen = amount.toYen(),
    categoryId = categoryId,
    paymentMethodId = paymentMethodId,
    occurredOn = spentOn,
    counterparty = merchantName?.takeIf { it.isNotBlank() },
    memo = memo?.takeIf { it.isNotBlank() },
    items = items.orEmpty().sortedBy { it.sortOrder }.map { it.toDomain() },
    recurringId = recurringTransactionId?.takeIf { it.isNotBlank() }
)

fun ExpenseItemDto.toDomain(): TransactionItem = TransactionItem(
    name = name,
    unitPriceYen = unitPrice.toYen(),
    // A broken quantity counts once rather than zeroing the line.
    quantity = quantity.trim().toDoubleOrNull()?.takeIf { it > 0 } ?: 1.0,
    taxRate = taxRate
)

fun List<TransactionItem>.toSendDto(): List<SendExpenseItemDto> = mapIndexed { index, item ->
    SendExpenseItemDto(
        name = item.name,
        unitPrice = item.unitPriceYen,
        quantity = item.quantity,
        lineTotal = item.lineTotalYen,
        taxRate = item.taxRate,
        sortOrder = index
    )
}

fun Transaction.toUpdateDto(before: Transaction): UpdateExpenseDto = UpdateExpenseDto(
    amount = amountYen.takeIf { it != before.amountYen },
    categoryId = categoryId.takeIf { it != before.categoryId },
    paymentMethodId = paymentMethodId.takeIf { it != before.paymentMethodId },
    spentOn = occurredOn.takeIf { it != before.occurredOn },
    // `null` would be dropped from the JSON, so clearing is sent as "".
    merchantName = if (counterparty == before.counterparty) null else counterparty.orEmpty(),
    memo = if (memo == before.memo) null else memo.orEmpty(),
    items = items.takeIf { it != before.items }?.toSendDto()
)

/** `"1320.00"`, `"1320"` → 1320. Yen has no fraction, so anything after the point is dropped. */
internal fun String.toYen(): Long =
    trim().substringBefore('.').toLongOrNull() ?: 0L
