package com.faceentry.zenny.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

/**
 * Screen transitions, following Material's motion patterns.
 *
 * Navigation 3's default on Android is a plain 700 ms crossfade for every navigation (push, pop and
 * tab switch alike), which feels slow and gives no sense of direction. These are shorter and directional:
 *
 * - [push] / [pop]: "shared axis". Moving deeper, the new screen glides in from the right while the old one
 *   drifts left; going back reverses it. Used for screens that open on top of another (Categories).
 * - [fadeThrough]: for switching between unrelated top-level destinations (tabs, sign-in <-> app).
 *   The old screen fades out quickly, then the new one fades in while settling from a slightly smaller size.
 *
 * Every screen paints its own opaque background, so the brief overlap never shows the window behind.
 */
object ZennyMotion {
    private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    private const val SLIDE_MS = 340
    private const val FADE_IN_MS = 210
    private const val FADE_OUT_MS = 90
    private const val FADE_IN_DELAY_MS = 80

    /** The screen slides a tenth of its width, not all of it: enough to read as direction without a big sweep. */
    private const val SLIDE_FRACTION = 10

    fun push(): ContentTransform = shared(direction = 1)

    fun pop(): ContentTransform = shared(direction = -1)

    fun fadeThrough(): ContentTransform =
        (fadeIn(tween(FADE_IN_MS, delayMillis = FADE_OUT_MS, easing = LinearOutSlowInEasing)) +
            scaleIn(initialScale = 0.94f, animationSpec = tween(SLIDE_MS, delayMillis = FADE_OUT_MS, easing = EmphasizedDecelerate))) togetherWith
            fadeOut(tween(FADE_OUT_MS, easing = FastOutLinearInEasing))

    /** [direction] is 1 when going deeper (content moves right-to-left) and -1 when going back. */
    private fun shared(direction: Int): ContentTransform =
        (slideInHorizontally(tween(SLIDE_MS, easing = EmphasizedDecelerate)) { direction * it / SLIDE_FRACTION } +
            fadeIn(tween(FADE_IN_MS, delayMillis = FADE_IN_DELAY_MS, easing = LinearOutSlowInEasing))) togetherWith
            (slideOutHorizontally(tween(SLIDE_MS, easing = FastOutSlowInEasing)) { -direction * it / SLIDE_FRACTION } +
                fadeOut(tween(FADE_OUT_MS + 30, easing = FastOutLinearInEasing)))
}
