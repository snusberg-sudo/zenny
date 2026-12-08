package com.faceentry.zenny.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily

val LocalZennyColors = staticCompositionLocalOf { zennyColors(Graphite.light, isDark = false) }
val LocalGraphite = staticCompositionLocalOf { Graphite.light }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalBlur = staticCompositionLocalOf { true }

object ZennyTheme {
    val colors: ZennyColors
        @Composable @ReadOnlyComposable get() = LocalZennyColors.current
    val graphite: GraphiteColors
        @Composable @ReadOnlyComposable get() = LocalGraphite.current

    /** The phone asks for less motion: things jump to their place instead of moving there. */
    val reducedMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReducedMotion.current

    /** See [canBlur]. */
    val blur: Boolean
        @Composable @ReadOnlyComposable get() = LocalBlur.current
    val shapes get() = ZennyShapes
    val spacing get() = ZennySpacing
    val elevation get() = ZennyElevation
}

@Composable
fun ZennyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontFamily: FontFamily = ZennyTypography.getFontFamily(),
    content: @Composable () -> Unit
) {
    val graphite = if (darkTheme) Graphite.dark else Graphite.light
    val colors = remember(darkTheme) { zennyColors(graphite, darkTheme) }
    val typography = remember(fontFamily) { ZennyTypography.build(fontFamily) }

    val material = if (darkTheme) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primaryContainer,
            onPrimaryContainer = colors.onPrimaryContainer,
            background = colors.background,
            onBackground = colors.onSurface,
            surface = colors.surface,
            onSurface = colors.onSurface,
            surfaceVariant = colors.surfaceVariant,
            onSurfaceVariant = colors.onSurfaceVariant,
            outline = colors.outline,
            outlineVariant = colors.outline,
            error = colors.error,
            onError = colors.onError,
            scrim = colors.scrim,
            inverseSurface = colors.inverseSurface,
            inverseOnSurface = colors.inverseOnSurface
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primaryContainer,
            onPrimaryContainer = colors.onPrimaryContainer,
            background = colors.background,
            onBackground = colors.onSurface,
            surface = colors.surface,
            onSurface = colors.onSurface,
            surfaceVariant = colors.surfaceVariant,
            onSurfaceVariant = colors.onSurfaceVariant,
            outline = colors.outline,
            outlineVariant = colors.outline,
            error = colors.error,
            onError = colors.onError,
            scrim = colors.scrim,
            inverseSurface = colors.inverseSurface,
            inverseOnSurface = colors.inverseOnSurface
        )
    }

    CompositionLocalProvider(
        LocalZennyColors provides colors,
        LocalGraphite provides graphite,
        LocalReducedMotion provides prefersReducedMotion(),
        LocalBlur provides canBlur()
    ) {
        MaterialTheme(
            colorScheme = material,
            typography = typography,
            shapes = ZennyShapes.material,
            content = content
        )
    }
}
