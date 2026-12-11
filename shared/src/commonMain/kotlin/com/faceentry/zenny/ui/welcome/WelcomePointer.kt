package com.faceentry.zenny.ui.welcome

import com.faceentry.zenny.ui.figure.EASE_LIFT
import com.faceentry.zenny.ui.figure.Pt
import com.faceentry.zenny.ui.figure.lerp
import kotlin.math.min

private const val HALF_W = 200.0
private const val HALF_H = 160.0

/** Where the line from the centre of the 400 x 320 viewbox through [stop] leaves the box; bottom-centre for the centre itself. */
internal fun entry(stop: Pt): Pt {
    val dx = stop.x - HALF_W
    val dy = stop.y - HALF_H
    if (dx == 0.0 && dy == 0.0) return Pt(HALF_W, HALF_H * 2)
    val kx = if (dx != 0.0) (if (dx > 0.0) HALF_W else -HALF_W) / dx else Double.POSITIVE_INFINITY
    val ky = if (dy != 0.0) (if (dy > 0.0) HALF_H else -HALF_H) / dy else Double.POSITIVE_INFINITY
    val k = min(kx, ky)
    return Pt(HALF_W + dx * k, HALF_H + dy * k)
}

/**
 * The unseen pointer that a pager swipe walks into a figure: from the edge of the viewbox to its first
 * tour stop as [arriving] goes 0..1. Returns null once settled, unseen, or with reduced motion.
 */
internal fun welcomePointer(tour: List<Pt>, arriving: Float, reduced: Boolean): Pt? {
    if (reduced || arriving <= 0f || arriving >= 1f || tour.isEmpty()) return null
    val to = tour[0]
    val from = entry(to)
    val t = EASE_LIFT(arriving.toDouble())
    return Pt(lerp(from.x, to.x, t), lerp(from.y, to.y, t))
}
