package com.faceentry.zenny.ui.category

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.ui.theme.darken
import com.faceentry.zenny.ui.theme.lighten

val Category.composeColor: Color get() = Color(colorArgb)

fun Color.categoryTint(dark: Boolean): Color =
    copy(alpha = if (dark) 0.20f else 0.13f)

fun Color.categoryInk(dark: Boolean): Color {
    val l = luminance()
    return when {
        l > 0.65f -> darken(0.55f)
        l < 0.06f -> lighten(0.55f)
        dark -> lighten(0.42f)
        else -> darken(0.30f)
    }
}

fun Category.tint(dark: Boolean): Color = composeColor.categoryTint(dark)
fun Category.ink(dark: Boolean): Color = composeColor.categoryInk(dark)

object CategorySwatches {
    val all: List<Color> = listOf(
        Color(0xFFE4572E), Color(0xFF2F9E5B), Color(0xFF3C7DD9), Color(0xFFD68F12),
        Color(0xFFA94FC9), Color(0xFF0C8F8F), Color(0xFFDB4A83), Color(0xFF57798F)
    )
}