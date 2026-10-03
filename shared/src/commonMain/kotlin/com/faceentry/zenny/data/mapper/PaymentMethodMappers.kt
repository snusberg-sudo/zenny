package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.remote.dto.PaymentMethodDto
import com.faceentry.zenny.data.remote.dto.UpdatePaymentMethodDto

fun PaymentMethodDto.toDomain(): PaymentMethod = PaymentMethod(
    id = id,
    name = name,
    type = PaymentType.fromWire(type),
    note = note?.takeIf { it.isNotBlank() },
    isDefault = isDefault
)

/** Deactivated methods stay on the server because old transactions point at them; they aren't listed. */
fun List<PaymentMethodDto>.toDomain(): List<PaymentMethod> =
    filter { it.isActive }.map { it.toDomain() }

/** A default can only be handed to another method, never switched off, so only `true` is sent. */
fun PaymentMethod.toUpdateDto(before: PaymentMethod): UpdatePaymentMethodDto = UpdatePaymentMethodDto(
    name = name.takeIf { it != before.name },
    type = type.takeIf { it != before.type }?.wire,
    // `null` would be dropped from the JSON, so clearing a note is sent as "".
    note = if (note == before.note) null else note.orEmpty(),
    isDefault = true.takeIf { isDefault && !before.isDefault }
)
