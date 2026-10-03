package com.faceentry.zenny.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

object ZennyPalette {

    // Neutrals — light
    val BackgroundLight = Color(0xFFF6FAF9)
    val SurfaceLight = Color(0xFFFFFFFF)
    val SurfaceVariantLight = Color(0xFFEDF3F1)   // --surf2
    val SurfaceContainerLight = Color(0xFFE0E9E6) // --surf3
    val OnSurfaceLight = Color(0xFF121A18)
    val OnSurfaceVariantLight = Color(0xFF4A5654) // --on2
    val OnSurfaceMutedLight = Color(0xFF7E8A88)   // --on3
    val OutlineLight = Color(0xFFDEE6E4)
    val ErrorLight = Color(0xFFB3261E)
    val ScrimLight = Color(0x6B0A1412)            // rgba(10,20,18,.42)

    // Neutrals — dark
    val BackgroundDark = Color(0xFF0E1413)
    val SurfaceDark = Color(0xFF19201F)
    val SurfaceVariantDark = Color(0xFF202826)
    val SurfaceContainerDark = Color(0xFF2B3432)
    val OnSurfaceDark = Color(0xFFE2E9E7)
    val OnSurfaceVariantDark = Color(0xFFB2BEBB)
    val OnSurfaceMutedDark = Color(0xFF85918E)
    val OutlineDark = Color(0xFF2C3533)
    val ErrorDark = Color(0xFFF2B8B5)
    val ScrimDark = Color(0x99000000)             // rgba(0,0,0,.6)

    // Accent — Teal (default)
    val TealPrimaryLight = Color(0xFF00695C)
    val TealContainerLight = Color(0xFFC8F1E9)
    val TealOnContainerLight = Color(0xFF00201C)
    val TealSoftLight = Color(0xFFEAF6F3)
    val TealPrimaryDark = Color(0xFF7ED4C5)
    val TealContainerDark = Color(0xFF004F48)
    val TealOnContainerDark = Color(0xFFB6F0E5)
    val TealSoftDark = Color(0xFF152E2A)

    // Accent — Indigo
    val IndigoPrimaryLight = Color(0xFF474799)
    val IndigoContainerLight = Color(0xFFDEDDFF)
    val IndigoOnContainerLight = Color(0xFF0B0A4A)
    val IndigoSoftLight = Color(0xFFEEEEFB)
    val IndigoPrimaryDark = Color(0xFFBCBBF5)
    val IndigoContainerDark = Color(0xFF31318A)
    val IndigoOnContainerDark = Color(0xFFE3E1FF)
    val IndigoSoftDark = Color(0xFF1B1B3C)

    // Income (--inc / --incsoft): money in, independent of the accent
    val IncomeLight = Color(0xFF1E7A4C)
    val IncomeSoftLight = Color(0xFFE4F3EA)
    val IncomeDark = Color(0xFF86D9A8)
    val IncomeSoftDark = Color(0xFF16291F)

    // Toast / inverse surface
    val InverseSurfaceLight = Color(0xFF20302D)
    val InverseOnSurfaceLight = Color(0xFFFFFFFF)
    val InverseSurfaceDark = Color(0xFFE2E9E7)
    val InverseOnSurfaceDark = Color(0xFF121A18)
    val OnErrorLight = Color(0xFFFFFFFF)
    val OnErrorDark = Color(0xFF3A0A08)

    // Camera / OCR surfaces (fixed, theme independent)
    val CameraBackdrop = Color(0xFF0B0D0C)
    val CameraChrome = Color(0xFF2A2F2D)
    val ReceiptPaper = Color(0xFFF7F3EA)
    val ReceiptInk = Color(0xFFCFC6B3)
    val ReceiptInkFaint = Color(0xFFE0D9C9)
    val ReceiptInkStrong = Color(0xFFBDB29B)
}

// ---------------------------------------------------------------------------
// Colour scheme
// ---------------------------------------------------------------------------

enum class ZennyAccent { Teal, Indigo }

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

fun zennyLightColors(accent: ZennyAccent = ZennyAccent.Teal): ZennyColors = ZennyColors(
    isDark = false,
    background = ZennyPalette.BackgroundLight,
    surface = ZennyPalette.SurfaceLight,
    surfaceVariant = ZennyPalette.SurfaceVariantLight,
    surfaceContainer = ZennyPalette.SurfaceContainerLight,
    onSurface = ZennyPalette.OnSurfaceLight,
    onSurfaceVariant = ZennyPalette.OnSurfaceVariantLight,
    onSurfaceMuted = ZennyPalette.OnSurfaceMutedLight,
    outline = ZennyPalette.OutlineLight,
    primary = if (accent == ZennyAccent.Teal) ZennyPalette.TealPrimaryLight else ZennyPalette.IndigoPrimaryLight,
    onPrimary = ZennyPalette.BackgroundLight,
    primaryContainer = if (accent == ZennyAccent.Teal) ZennyPalette.TealContainerLight else ZennyPalette.IndigoContainerLight,
    onPrimaryContainer = if (accent == ZennyAccent.Teal) ZennyPalette.TealOnContainerLight else ZennyPalette.IndigoOnContainerLight,
    primarySoft = if (accent == ZennyAccent.Teal) ZennyPalette.TealSoftLight else ZennyPalette.IndigoSoftLight,
    income = ZennyPalette.IncomeLight,
    incomeSoft = ZennyPalette.IncomeSoftLight,
    error = ZennyPalette.ErrorLight,
    onError = ZennyPalette.OnErrorLight,
    scrim = ZennyPalette.ScrimLight,
    inverseSurface = ZennyPalette.InverseSurfaceLight,
    inverseOnSurface = ZennyPalette.InverseOnSurfaceLight
)

fun zennyDarkColors(accent: ZennyAccent = ZennyAccent.Teal): ZennyColors = ZennyColors(
    isDark = true,
    background = ZennyPalette.BackgroundDark,
    surface = ZennyPalette.SurfaceDark,
    surfaceVariant = ZennyPalette.SurfaceVariantDark,
    surfaceContainer = ZennyPalette.SurfaceContainerDark,
    onSurface = ZennyPalette.OnSurfaceDark,
    onSurfaceVariant = ZennyPalette.OnSurfaceVariantDark,
    onSurfaceMuted = ZennyPalette.OnSurfaceMutedDark,
    outline = ZennyPalette.OutlineDark,
    primary = if (accent == ZennyAccent.Teal) ZennyPalette.TealPrimaryDark else ZennyPalette.IndigoPrimaryDark,
    onPrimary = ZennyPalette.BackgroundDark,
    primaryContainer = if (accent == ZennyAccent.Teal) ZennyPalette.TealContainerDark else ZennyPalette.IndigoContainerDark,
    onPrimaryContainer = if (accent == ZennyAccent.Teal) ZennyPalette.TealOnContainerDark else ZennyPalette.IndigoOnContainerDark,
    primarySoft = if (accent == ZennyAccent.Teal) ZennyPalette.TealSoftDark else ZennyPalette.IndigoSoftDark,
    income = ZennyPalette.IncomeDark,
    incomeSoft = ZennyPalette.IncomeSoftDark,
    error = ZennyPalette.ErrorDark,
    onError = ZennyPalette.OnErrorDark,
    scrim = ZennyPalette.ScrimDark,
    inverseSurface = ZennyPalette.InverseSurfaceDark,
    inverseOnSurface = ZennyPalette.InverseOnSurfaceDark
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