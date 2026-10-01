package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.domain.Expense
import com.faceentry.zenny.data.remote.dto.ExpenseDto
import com.faceentry.zenny.data.remote.dto.UpdateExpenseDto

fun ExpenseDto.toDomain(): Expense = Expense(
    id = id,
    amountYen = amount.toYen(),
    categoryId = categoryId,
    paymentMethodId = paymentMethodId,
    spentOn = spentOn,
    merchant = merchantName?.takeIf { it.isNotBlank() },
    memo = memo?.takeIf { it.isNotBlank() }
)

fun Expense.toUpdateDto(before: Expense): UpdateExpenseDto = UpdateExpenseDto(
    amount = amountYen.takeIf { it != before.amountYen },
    categoryId = categoryId.takeIf { it != before.categoryId },
    paymentMethodId = paymentMethodId.takeIf { it != before.paymentMethodId },
    spentOn = spentOn.takeIf { it != before.spentOn },
    // `null` would be dropped from the JSON, so clearing is sent as "".
    merchantName = if (merchant == before.merchant) null else merchant.orEmpty(),
    memo = if (memo == before.memo) null else memo.orEmpty()
)

/** `"1320.00"`, `"1320"` → 1320. Yen has no fraction, so anything after the point is dropped. */
internal fun String.toYen(): Long =
    trim().substringBefore('.').toLongOrNull() ?: 0L
