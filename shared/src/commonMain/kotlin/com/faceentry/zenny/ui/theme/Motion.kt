package com.faceentry.zenny.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer

/** The curves everything outside the block stage moves on. */
object InkMotion {
    private val springStops = floatArrayOf(0f, .08f, .19f, .29f, .35f, .49f, .62f, .75f, 1f)
    private val springValues = floatArrayOf(0f, .32f, .86f, 1.09f, 1.12f, 1.04f, .985f, .99f, 1f)

    /** Overshoots by an eighth and settles. */
    val Spring = Easing { t ->
        val i = springStops.indexOfLast { it <= t }.coerceIn(0, springStops.size - 2)
        val part = (t - springStops[i]) / (springStops[i + 1] - springStops[i])
        springValues[i] + (springValues[i + 1] - springValues[i]) * part
    }

    /** Segments and other things that slide to a new place. */
    val Slide = CubicBezierEasing(.3f, 1.15f, .4f, 1f)

    /** Buttons coming back up after a press. */
    val Press = CubicBezierEasing(.3f, 1.5f, .5f, 1f)

    /** Digits rolling to their new value. */
    val Roll = CubicBezierEasing(.3f, .9f, .25f, 1f)

    /** Sheets coming up, and going down again. */
    val SheetIn = CubicBezierEasing(.4f, .8f, .2f, 1f)
    val SheetOut = CubicBezierEasing(.5f, 0f, .8f, .5f)
}

/** A tween, or a jump when the phone asks for less motion or Animations is off. */
@Composable
fun <T> inkTween(millis: Int, easing: Easing, delay: Int = 0): AnimationSpec<T> =
    if (ZennyTheme.reducedMotion) snap() else tween(millis, delay, easing)

/** Words come into focus as [progress] goes from 0 to 1. Read while drawing, so it never recomposes. */
@Composable
fun Modifier.focusIn(blurDp: Float = 8f, progress: () -> Float): Modifier {
    val blurs = ZennyTheme.blur
    return graphicsLayer {
        val shown = progress().coerceIn(0f, 1f)
        alpha = shown
        val blur = if (blurs && shown > 0f) (1f - shown) * blurDp * density else 0f
        renderEffect = if (blur > .5f) BlurEffect(blur, blur, TileMode.Decal) else null
    }
}
