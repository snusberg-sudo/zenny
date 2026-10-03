package com.faceentry.zenny.data.mapper

import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.dto.CategoryDto
import com.faceentry.zenny.data.remote.dto.CreateCategoryDto
import com.faceentry.zenny.data.remote.dto.UpdateCategoryDto

private const val FALLBACK_ARGB = 0xFFE4572E
private const val FALLBACK_ICON = "shopping_basket"

fun CategoryDto.toDomain(): Category = Category(
    id = id,
    type = TransactionType.fromWire(type),
    name = name,
    colorArgb = color.hexToArgb(),
    iconName = icon ?: FALLBACK_ICON,
    isDefault = isDefault,
    sortOrder = sortOrder
)

fun List<CategoryDto>.toDomain(): List<Category> =
    map { it.toDomain() }.sortedBy { it.sortOrder }

fun Category.toCreateDto(): CreateCategoryDto = CreateCategoryDto(
    type = type.wire,
    name = name,
    color = colorArgb.argbToHex(),
    icon = iconName
)

fun Category.toUpdateDto(before: Category): UpdateCategoryDto = UpdateCategoryDto(
    name = name.takeIf { it != before.name },
    color = colorArgb.takeIf { it != before.colorArgb }?.argbToHex(),
    icon = iconName.takeIf { it != before.iconName }
)

internal fun String.hexToArgb(): Long {
    val hex = removePrefix("#")
    val value = hex.toLongOrNull(16) ?: return FALLBACK_ARGB
    return when (hex.length) {
        6 -> 0xFF000000L or value
        8 -> value
        else -> FALLBACK_ARGB
    }
}

internal fun Long.argbToHex(): String =
    "#" + (this and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')
