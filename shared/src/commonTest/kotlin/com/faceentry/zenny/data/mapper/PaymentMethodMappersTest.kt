package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.remote.dto.PaymentMethodDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PaymentMethodMappersTest {
    private val card = PaymentMethod("1", "Credit card", PaymentType.CreditCard, "JCB 4412", isDefault = false)

    @Test
    fun `known types map to their enum`() {
        assertEquals(PaymentType.Cash, PaymentMethodDto("1", "Cash", "cash").toDomain().type)
        assertEquals(PaymentType.CreditCard, PaymentMethodDto("1", "Card", "credit_card").toDomain().type)
        assertEquals(PaymentType.IcCard, PaymentMethodDto("1", "Suica", "ic_card").toDomain().type)
        assertEquals(PaymentType.QrCode, PaymentMethodDto("1", "PayPay", "qr").toDomain().type)
    }

    @Test
    fun `an unknown type becomes Other instead of failing`() {
        assertEquals(PaymentType.Other, PaymentMethodDto("1", "Gift card", "gift_card").toDomain().type)
    }

    @Test
    fun `a blank note becomes null`() {
        assertNull(PaymentMethodDto("1", "Cash", "cash", note = "  ").toDomain().note)
    }

    @Test
    fun `inactive methods are left out of the list`() {
        val list = listOf(
            PaymentMethodDto("1", "Cash", "cash"),
            PaymentMethodDto("2", "Old card", "credit_card", isActive = false)
        ).toDomain()

        assertEquals(listOf("Cash"), list.map { it.name })
    }

    @Test
    fun `update dto carries only the changed fields`() {
        val renamed = card.copy(name = "JCB").toUpdateDto(card)

        assertEquals("JCB", renamed.name)
        assertNull(renamed.type)
        assertNull(renamed.note)
        assertNull(renamed.isDefault)
    }

    @Test
    fun `clearing the note is sent as an empty string`() {
        assertEquals("", card.copy(note = null).toUpdateDto(card).note)
    }

    @Test
    fun `type is sent as its wire name`() {
        assertEquals("ic_card", card.copy(type = PaymentType.IcCard).toUpdateDto(card).type)
    }

    @Test
    fun `becoming the default is sent and staying the default is not`() {
        assertEquals(true, card.copy(isDefault = true).toUpdateDto(card).isDefault)

        val default = card.copy(isDefault = true)
        assertNull(default.copy(name = "JCB").toUpdateDto(default).isDefault)
    }
}
