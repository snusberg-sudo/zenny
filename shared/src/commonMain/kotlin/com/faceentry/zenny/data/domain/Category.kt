package com.faceentry.zenny.data.domain

data class Category(
    val id: String,
    val name: String,
    val colorArgb: Long,
    val iconName: String,
    val isDefault: Boolean,
    val sortOrder: Int
)

