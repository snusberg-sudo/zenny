package com.faceentry.zenny.data.domain

/** [wire] is the backend's `type` string. Anything it sends that we don't know becomes [Other]. */
enum class PaymentType(val wire: String) {
    Cash("cash"),
    CreditCard("credit_card"),
    IcCard("ic_card"),
    QrCode("qr"),
    // Where salary lands; an expense can be paid by bank transfer (振込) too.
    Bank("bank"),
    Other("other");

    companion object {
        fun fromWire(value: String?): PaymentType = entries.firstOrNull { it.wire == value } ?: Other
    }
}

data class PaymentMethod(
    val id: String,
    val name: String,
    val type: PaymentType,
    /** A short hint shown under the name ("JCB ···· 4412"); `null` when there is none. */
    val note: String?,
    /** Pre-selected on new transactions. At most one method is the default. */
    val isDefault: Boolean
)
