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

val LocalGraphite = staticCompositionLocalOf { Graphite.light }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalBlur = staticCompositionLocalOf { true }

object ZennyTheme {
    val graphite: GraphiteColors
        @Composable @ReadOnlyComposable get() = LocalGraphite.current

    /** The phone asks for less motion, or Animations is off in Settings: things jump to their place instead of moving there. */
    val reducedMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReducedMotion.current

    /** See [canBlur]. */
    val blur: Boolean
        @Composable @ReadOnlyComposable get() = LocalBlur.current
}

/** Either one is enough: the phone asking for less motion wins over Animations being on. */
internal fun reduceMotion(phoneAsks: Boolean, animations: Boolean): Boolean = phoneAsks || !animations

@Composable
fun ZennyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontFamily: FontFamily = ZennyTypography.getFontFamily(),
    animations: Boolean = true,
    content: @Composable () -> Unit
) {
    val graphite = if (darkTheme) Graphite.dark else Graphite.light
    val typography = remember(fontFamily) { ZennyTypography.build(fontFamily) }

    // For Material's own pieces, such as the date picker and text menus.
    val material = (if (darkTheme) darkColorScheme() else lightColorScheme()).copy(
        primary = graphite.ink,
        onPrimary = graphite.paper,
        primaryContainer = graphite.tile,
        onPrimaryContainer = graphite.ink,
        background = graphite.paper,
        onBackground = graphite.ink,
        surface = graphite.paper,
        onSurface = graphite.ink,
        surfaceVariant = graphite.tile,
        onSurfaceVariant = graphite.soft,
        outline = graphite.line,
        outlineVariant = graphite.line,
        error = graphite.ink,
        onError = graphite.paper,
        scrim = graphite.dim,
        inverseSurface = graphite.ink,
        inverseOnSurface = graphite.paper
    )

    CompositionLocalProvider(
        LocalGraphite provides graphite,
        LocalReducedMotion provides reduceMotion(prefersReducedMotion(), animations),
        LocalBlur provides canBlur()
    ) {
        MaterialTheme(
            colorScheme = material,
            typography = typography,
            shapes = ZennyShapes,
            content = content
        )
    }
}
