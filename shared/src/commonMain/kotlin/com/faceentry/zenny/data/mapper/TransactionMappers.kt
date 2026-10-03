package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.dto.ExpenseDto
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
    memo = memo?.takeIf { it.isNotBlank() }
)

fun Transaction.toUpdateDto(before: Transaction): UpdateExpenseDto = UpdateExpenseDto(
    amount = amountYen.takeIf { it != before.amountYen },
    categoryId = categoryId.takeIf { it != before.categoryId },
    paymentMethodId = paymentMethodId.takeIf { it != before.paymentMethodId },
    spentOn = occurredOn.takeIf { it != before.occurredOn },
    // `null` would be dropped from the JSON, so clearing is sent as "".
    merchantName = if (counterparty == before.counterparty) null else counterparty.orEmpty(),
    memo = if (memo == before.memo) null else memo.orEmpty()
)

/** `"1320.00"`, `"1320"` → 1320. Yen has no fraction, so anything after the point is dropped. */
internal fun String.toYen(): Long =
    trim().substringBefore('.').toLongOrNull() ?: 0L
