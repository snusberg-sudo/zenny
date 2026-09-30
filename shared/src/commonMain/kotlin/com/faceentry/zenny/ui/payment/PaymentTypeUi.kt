package com.faceentry.zenny.ui.payment

import com.faceentry.zenny.data.domain.PaymentType
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_contactless
import zenny.shared.generated.resources.ic_credit_card
import zenny.shared.generated.resources.ic_payments
import zenny.shared.generated.resources.ic_qr_code_2
import zenny.shared.generated.resources.ic_wallet
import zenny.shared.generated.resources.payment_type_cash
import zenny.shared.generated.resources.payment_type_credit_card
import zenny.shared.generated.resources.payment_type_ic_card
import zenny.shared.generated.resources.payment_type_other
import zenny.shared.generated.resources.payment_type_qr

val PaymentType.icon: DrawableResource
    get() = when (this) {
        PaymentType.Cash -> Res.drawable.ic_payments
        PaymentType.CreditCard -> Res.drawable.ic_credit_card
        PaymentType.IcCard -> Res.drawable.ic_contactless
        PaymentType.QrCode -> Res.drawable.ic_qr_code_2
        PaymentType.Other -> Res.drawable.ic_wallet
    }

val PaymentType.label: StringResource
    get() = when (this) {
        PaymentType.Cash -> Res.string.payment_type_cash
        PaymentType.CreditCard -> Res.string.payment_type_credit_card
        PaymentType.IcCard -> Res.string.payment_type_ic_card
        PaymentType.QrCode -> Res.string.payment_type_qr
        PaymentType.Other -> Res.string.payment_type_other
    }
