package com.faceentry.zenny.data.remote.dto

import kotlinx.datetime.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Reads `2026-09-30` and also a Laravel datetime cast (`2026-09-30T00:00:00.000000Z`) by keeping only
 * the date part. Writes plain ISO. A malformed value fails decoding, which `safeCall` reports as an error.
 */
object LenientLocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("zenny.LenientLocalDate", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString().take(10))

    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
}
