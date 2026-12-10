package com.faceentry.zenny.ui.figure

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

// A port of the motion core of @lucasmarkes/hairline (motion.ts). The JS keeps "reduced motion" in a
// module variable; here each call is told.

/** A spring at rest on [x]; write [t] to retarget it. */
class Spring(x: Double, val k: Double = 100.0, val c: Double = 18.0, val m: Double = 1.0, val eps: Double = 0.01) {
    var x: Double = x
    var v: Double = 0.0
    var t: Double = x
}

/** Advances by [dt] seconds in steps of at most 1/240 s; false once it has come to rest. */
fun Spring.step(dt: Double, reduced: Boolean): Boolean {
    if (reduced) {
        x = t
        v = 0.0
        return false
    }
    val n = max(1, ceil(dt * 240).toInt())
    val h = dt / n
    repeat(n) {
        val a = (-k * (x - t) - c * v) / m
        v += a * h
        x += v * h
    }
    if (abs(x - t) < eps && abs(v) < eps * 10) {
        x = t
        v = 0.0
        return false
    }
    return true
}

/** A CSS cubic-bezier, as a function of progress. */
fun bezier(x1: Double, y1: Double, x2: Double, y2: Double): (Double) -> Double {
    val cx = 3 * x1
    val bx = 3 * (x2 - x1) - cx
    val ax = 1 - cx - bx
    val cy = 3 * y1
    val by = 3 * (y2 - y1) - cy
    val ay = 1 - cy - by
    fun sampleX(u: Double) = ((ax * u + bx) * u + cx) * u
    fun sampleY(u: Double) = ((ay * u + by) * u + cy) * u
    fun dx(u: Double) = (3 * ax * u + 2 * bx) * u + cx
    return { t ->
        if (t <= 0) {
            0.0
        } else if (t >= 1) {
            1.0
        } else {
            var u = t
            for (i in 0 until 8) {
                val e = sampleX(u) - t
                if (abs(e) < 1e-5) break
                val d = dx(u)
                if (abs(d) < 1e-6) break
                u -= e / d
            }
            if (!(u >= 0 && u <= 1) || abs(sampleX(u) - t) > 1e-4) {
                var lo = 0.0
                var hi = 1.0
                u = t
                for (i in 0 until 24) {
                    if (sampleX(u) < t) lo = u else hi = u
                    u = (lo + hi) / 2
                }
            }
            sampleY(u)
        }
    }
}

/** The lift curve: quick off the mark, a long settle. */
val EASE_LIFT: (Double) -> Double = bezier(0.32, 0.72, 0.0, 1.0)

/** A tween at rest on [v], [dur] ms long. */
class Tween(v: Double, val dur: Double = 700.0) {
    var from: Double = v
    var to: Double = v
    var t0: Double = -1e9
}

fun Tween.value(now: Double, reduced: Boolean): Double {
    val p = clamp((now - t0) / dur, 0.0, 1.0)
    return from + (to - from) * (if (reduced) 1.0 else EASE_LIFT(p))
}

/** Retargets from where it is, after [delay] ms. The same target again does nothing, so calling it on every pointer move is safe. */
fun Tween.set(to: Double, now: Double, delay: Double) {
    if (this.to == to) return
    from = value(now, reduced = false)
    this.to = to
    t0 = now + delay
}

fun Tween.done(now: Double, reduced: Boolean): Boolean = reduced || now >= t0 + dur
