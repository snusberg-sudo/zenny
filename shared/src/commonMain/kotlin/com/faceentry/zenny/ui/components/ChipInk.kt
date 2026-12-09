package com.faceentry.zenny.ui.components

import androidx.compose.animation.core.CubicBezierEasing

/** Where something sits across a row, in px from its start. */
data class Span(val left: Float, val right: Float)

/** How long the ink takes to reach a new chip. */
const val INK_MILLIS = 480

/** Where the ink is at its widest: the front edge most of the way there, the back edge only setting off. */
private const val KEY = 0.42f
private const val FRONT = 0.82f
private const val BACK = 0.18f
private val Stretch = CubicBezierEasing(.4f, 0f, .6f, 1f)
private val Settle = CubicBezierEasing(.3f, 1.2f, .4f, 1f)

/**
 * The ink between two chips, [t] from 0 (on [from]) to 1 (on [to]). It stretches: the edge on the side it moves
 * toward leads, the other follows, and it settles onto the new chip with a slight overshoot.
 */
fun inkAt(from: Span, to: Span, t: Float): Span {
    if (t <= 0f) return from
    if (t >= 1f) return to
    val rightward = to.left + to.right >= from.left + from.right
    val leftShare = if (rightward) BACK else FRONT
    val rightShare = if (rightward) FRONT else BACK
    return Span(edge(from.left, to.left, leftShare, t), edge(from.right, to.right, rightShare, t))
}

private fun edge(from: Float, to: Float, share: Float, t: Float): Float {
    val key = from + (to - from) * share
    return if (t < KEY) from + (key - from) * Stretch.transform(t / KEY)
    else key + (to - key) * Settle.transform((t - KEY) / (1f - KEY))
}
