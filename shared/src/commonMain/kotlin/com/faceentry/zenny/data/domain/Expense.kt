package com.faceentry.zenny.data.domain

import kotlinx.datetime.LocalDate

data class Expense(
    val id: String,
    /** Whole yen. */
    val amountYen: Long,
    val categoryId: String,
    val paymentMethodId: String,
    val spentOn: LocalDate,
    val merchant: String?,
    val memo: String?
)
