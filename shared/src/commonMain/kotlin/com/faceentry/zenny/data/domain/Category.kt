package com.faceentry.zenny.data.domain

data class Category(
    val id: String,
    /** Expense categories and income categories are separate lists; a transaction only uses its own type's. */
    val type: TransactionType,
    val name: String,
    val colorArgb: Long,
    val iconName: String,
    val isDefault: Boolean,
    val sortOrder: Int
)

