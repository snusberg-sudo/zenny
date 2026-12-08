package com.faceentry.zenny.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The older role names, all painted from [GraphiteColors]. New screens read `ZennyTheme.graphite`. */
@Immutable
data class ZennyColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    /** --surf2: chips, inputs, segmented tracks. */
    val surfaceVariant: Color,
    /** --surf3: pressed / deepest neutral fill. */
    val surfaceContainer: Color,
    val onSurface: Color,
    /** --on2: secondary copy. */
    val onSurfaceVariant: Color,
    /** --on3: tertiary labels, placeholders, icons. */
    val onSurfaceMuted: Color,
    val outline: Color,
    val primary: Color,
    /** Text/icon colour on top of [primary] — the app paints it with [background]. */
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    /** --prisoft: faintest primary wash (tonal buttons, selected rows). */
    val primarySoft: Color,
    /** --inc: income amounts and the Income side of a type toggle. */
    val income: Color,
    /** --incsoft: wash behind income actions. */
    val incomeSoft: Color,
    val error: Color,
    val onError: Color,
    val scrim: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color
)

fun zennyColors(graphite: GraphiteColors, isDark: Boolean): ZennyColors = ZennyColors(
    isDark = isDark,
    background = graphite.paper,
    surface = graphite.paper,
    surfaceVariant = graphite.tile,
    surfaceContainer = graphite.line,
    onSurface = graphite.ink,
    onSurfaceVariant = graphite.soft,
    onSurfaceMuted = graphite.soft,
    outline = graphite.line,
    primary = graphite.ink,
    onPrimary = graphite.paper,
    primaryContainer = graphite.tile,
    onPrimaryContainer = graphite.ink,
    primarySoft = graphite.tile,
    income = graphite.ink,
    incomeSoft = graphite.tile,
    error = graphite.ink,
    onError = graphite.paper,
    scrim = graphite.dim,
    inverseSurface = graphite.ink,
    inverseOnSurface = graphite.paper
)

// ---------------------------------------------------------------------------
// Colour maths
// ---------------------------------------------------------------------------

fun Color.darken(amount: Float): Color =
    Color(red * (1f - amount), green * (1f - amount), blue * (1f - amount), alpha)

fun Color.lighten(amount: Float): Color =
    Color(
        red + (1f - red) * amount,
        green + (1f - green) * amount,
        blue + (1f - blue) * amount,
        alpha
    )

/**
 * Packed 0xAARRGGBB, for persisting a colour the user picked.
 * Hand-rolled rather than using `toArgb()`, which is not available on every
 * Compose Multiplatform target.
 */
fun Color.toArgbLong(): Long {
    fun channel(v: Float): Long = (v * 255f + 0.5f).toInt().coerceIn(0, 255).toLong()
    return (channel(alpha) shl 24) or
            (channel(red) shl 16) or
            (channel(green) shl 8) or
            channel(blue)
}
