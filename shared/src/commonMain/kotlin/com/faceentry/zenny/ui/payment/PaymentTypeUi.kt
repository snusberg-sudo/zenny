package com.faceentry.zenny.ui.payment

import com.faceentry.zenny.data.domain.PaymentType
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_line_bank
import zenny.shared.generated.resources.ic_line_tap
import zenny.shared.generated.resources.ic_line_pays
import zenny.shared.generated.resources.ic_line_payments
import zenny.shared.generated.resources.ic_line_qr
import zenny.shared.generated.resources.ic_line_wallet
import zenny.shared.generated.resources.payment_type_bank
import zenny.shared.generated.resources.payment_type_cash
import zenny.shared.generated.resources.payment_type_credit_card
import zenny.shared.generated.resources.payment_type_ic_card
import zenny.shared.generated.resources.payment_type_other
import zenny.shared.generated.resources.payment_type_qr

val PaymentType.icon: DrawableResource
    get() = when (this) {
        PaymentType.Cash -> Res.drawable.ic_line_payments
        PaymentType.CreditCard -> Res.drawable.ic_line_pays
        PaymentType.IcCard -> Res.drawable.ic_line_tap
        PaymentType.QrCode -> Res.drawable.ic_line_qr
        PaymentType.Bank -> Res.drawable.ic_line_bank
        PaymentType.Other -> Res.drawable.ic_line_wallet
    }

val PaymentType.label: StringResource
    get() = when (this) {
        PaymentType.Cash -> Res.string.payment_type_cash
        PaymentType.CreditCard -> Res.string.payment_type_credit_card
        PaymentType.IcCard -> Res.string.payment_type_ic_card
        PaymentType.QrCode -> Res.string.payment_type_qr
        PaymentType.Bank -> Res.string.payment_type_bank
        PaymentType.Other -> Res.string.payment_type_other
    }
