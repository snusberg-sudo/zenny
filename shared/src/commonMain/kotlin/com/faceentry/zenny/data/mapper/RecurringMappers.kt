package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.domain.Frequency
import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.dto.CreateRecurringDto
import com.faceentry.zenny.data.remote.dto.RecurringTransactionDto
import com.faceentry.zenny.data.remote.dto.UpdateRecurringDto

fun RecurringTransactionDto.toDomain(): RecurringTransaction = RecurringTransaction(
    id = id,
    type = TransactionType.fromWire(type),
    name = name,
    amountYen = amount.toYen(),
    categoryId = categoryId,
    paymentMethodId = paymentMethodId?.takeIf { it.isNotBlank() },
    frequency = Frequency.fromWire(frequency),
    intervalCount = intervalCount.coerceAtLeast(1),
    startDate = startDate,
    endDate = endDate,
    nextDueOn = nextDueOn,
    // 0 is how the app turns a reminder off (a null would be dropped from the PATCH).
    remindDaysBefore = remindDaysBefore?.takeIf { it > 0 },
    isActive = isActive
)

fun RecurringTransaction.toCreateDto(): CreateRecurringDto = CreateRecurringDto(
    type = type.wire,
    name = name,
    amount = amountYen,
    categoryId = categoryId,
    paymentMethodId = paymentMethodId,
    frequency = frequency.wire,
    intervalCount = intervalCount,
    startDate = startDate,
    endDate = endDate,
    nextDueOn = nextDueOn,
    remindDaysBefore = remindDaysBefore,
    isActive = isActive
)

fun RecurringTransaction.toUpdateDto(before: RecurringTransaction): UpdateRecurringDto = UpdateRecurringDto(
    name = name.takeIf { it != before.name },
    amount = amountYen.takeIf { it != before.amountYen },
    categoryId = categoryId.takeIf { it != before.categoryId },
    paymentMethodId = paymentMethodId.takeIf { it != before.paymentMethodId },
    frequency = frequency.wire.takeIf { frequency != before.frequency },
    intervalCount = intervalCount.takeIf { it != before.intervalCount },
    startDate = startDate.takeIf { it != before.startDate },
    nextDueOn = nextDueOn.takeIf { it != before.nextDueOn },
    remindDaysBefore = if (remindDaysBefore == before.remindDaysBefore) null else remindDaysBefore ?: 0,
    isActive = isActive.takeIf { it != before.isActive }
)
