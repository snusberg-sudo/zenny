/*
 * Copyright (c) 2026 Lucas Marques
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package com.faceentry.zenny.ui.figure

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// A port of the isometric core of @lucasmarkes/hairline (iso.ts), line for line so the
// numbers match the JS. World space is x/y on the ground and z up; the viewbox is 400 x 320.

/** A point on the screen, or on the ground when it comes from [unproj]. */
data class Pt(val x: Double, val y: Double)

/** A point on a ring: its place in the ring's plane and the outward normal there. */
data class Sample(val u: Double, val v: Double, val nu: Double, val nv: Double)

/** A run of points; [closed] joins the last back to the first. */
data class Polyline(val points: List<Pt>, val closed: Boolean)

/** What a path draws: one or more polylines. */
typealias Outline = List<Polyline>

/** A camera: azimuth, [k] = sin(elevation) (0.5 is the 2:1 view), scale [s]. */
class Cam(azDeg: Double, val k: Double, val s: Double) {
    val az: Double = rad(azDeg)
    var ox: Double = 0.0
    var oy: Double = 0.0
}

/** World point to screen point. */
fun interface Projector {
    operator fun invoke(x: Double, y: Double, z: Double): Pt
}

fun clamp(v: Double, a: Double, b: Double): Double = max(a, min(b, v))

fun lerp(a: Double, b: Double, t: Double): Double = a + (b - a) * t

fun rad(deg: Double): Double = deg * PI / 180

/** A closed path through [points]. */
fun poly(points: List<Pt>): Outline = listOf(Polyline(points, closed = true))

/** An open path through [points]; nothing below two points. */
fun open(points: List<Pt>): Outline = if (points.size < 2) emptyList() else listOf(Polyline(points, closed = false))

/** One segment, as its own subpath. */
fun seg(a: Pt, b: Pt): Outline = listOf(Polyline(listOf(a, b), closed = false))

fun Cam.proj(): Projector {
    val c = cos(az)
    val sn = sin(az)
    val zf = sqrt(1 - k * k)
    return Projector { x, y, z ->
        val bx = x * c - y * sn
        val by = x * sn + y * c
        Pt(ox + s * bx, oy + s * (by * k - z * zf))
    }
}

/** The world x and y under a screen point, on the plane at height [z]. */
fun Cam.unproj(sx: Double, sy: Double, z: Double): Pt {
    val c = cos(az)
    val sn = sin(az)
    val zf = sqrt(1 - k * k)
    val bx = (sx - ox) / s
    val by = ((sy - oy) / s + z * zf) / k
    return Pt(bx * c + by * sn, -bx * sn + by * c)
}

/** Centres the box of [points] (x, y, z) on (cx, cy). It only centres, it never scales. */
fun Cam.fit(points: List<DoubleArray>, cx: Double, cy: Double) {
    ox = 0.0
    oy = 0.0
    val p = proj()
    var a = 1e9
    var b = -1e9
    var c = 1e9
    var d = -1e9
    for (q in points) {
        val s0 = p(q[0], q[1], q[2])
        a = min(a, s0.x)
        b = max(b, s0.x)
        c = min(c, s0.y)
        d = max(d, s0.y)
    }
    ox = cx - (a + b) / 2
    oy = cy - (c + d) / 2
}

/** A rounded rectangle as a ring of samples, [n] steps a corner. */
fun rrect(u0: Double, v0: Double, u1: Double, v1: Double, r: Double, n: Int = 4): List<Sample> {
    val rr = max(0.0, min(r, min((u1 - u0) / 2, (v1 - v0) / 2)))
    val out = ArrayList<Sample>()
    val corners = listOf(
        doubleArrayOf(u1 - rr, v1 - rr, 0.0),
        doubleArrayOf(u0 + rr, v1 - rr, 90.0),
        doubleArrayOf(u0 + rr, v0 + rr, 180.0),
        doubleArrayOf(u1 - rr, v0 + rr, 270.0),
    )
    for ((cu, cv, a0) in corners) {
        for (k in 0..n) {
            val a = rad(a0 + 90.0 * k / n)
            val ca = cos(a)
            val sa = sin(a)
            out.add(Sample(cu + rr * ca, cv + rr * sa, ca, sa))
        }
    }
    return out
}

/** A circle of radius [r] as a ring. */
fun circ(r: Double, n: Int = 96): List<Sample> {
    val out = ArrayList<Sample>(n)
    for (k in 0 until n) {
        val a = k.toDouble() / n * PI * 2
        val ca = cos(a)
        val sa = sin(a)
        out.add(Sample(r * ca, r * sa, ca, sa))
    }
    return out
}

private fun byXThenY(a: Pt, b: Pt): Int {
    val dx = a.x - b.x
    if (dx != 0.0) return if (dx < 0) -1 else 1
    val dy = a.y - b.y
    return if (dy < 0) -1 else if (dy > 0) 1 else 0
}

/** The convex hull of screen points. */
fun hull(points: List<Pt>): List<Pt> {
    val pts = points.sortedWith(::byXThenY)
    fun cross(o: Pt, a: Pt, b: Pt) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
    val lo = ArrayList<Pt>()
    val up = ArrayList<Pt>()
    for (p in pts) {
        while (lo.size > 1 && cross(lo[lo.size - 2], lo[lo.size - 1], p) <= 0) lo.removeAt(lo.lastIndex)
        lo.add(p)
    }
    for (i in pts.indices.reversed()) {
        val p = pts[i]
        while (up.size > 1 && cross(up[up.size - 2], up[up.size - 1], p) <= 0) up.removeAt(up.lastIndex)
        up.add(p)
    }
    if (lo.isNotEmpty()) lo.removeAt(lo.lastIndex)
    if (up.isNotEmpty()) up.removeAt(up.lastIndex)
    return lo + up
}

/** The ring's points, projected at height [z]. */
fun ringAt(p: Projector, ring: List<Sample>, z: Double): List<Pt> = ring.map { p(it.u, it.v, z) }

/** Whether a ring sample faces the camera. */
fun Cam.facing(): (Sample) -> Boolean {
    val sn = sin(az)
    val c = cos(az)
    return { q -> q.nu * sn + q.nv * c >= -1e-6 }
}

/** The one cyclic run of samples that pass [keep]. */
fun run(ring: List<Sample>, keep: (Sample) -> Boolean): List<Sample> {
    val n = ring.size
    if (n == 0) return emptyList()
    var start = -1
    for (i in 0 until n) {
        if (keep(ring[i]) && !keep(ring[(i + n - 1) % n])) {
            start = i
            break
        }
    }
    if (start < 0) return if (keep(ring[0])) ring.toList() else emptyList()
    val out = ArrayList<Sample>()
    var k = 0
    while (k < n && keep(ring[(start + k) % n])) {
        out.add(ring[(start + k) % n])
        k++
    }
    return out
}

/** A solid's silhouette and the crease along its top. */
data class Prism(val sil: Outline, val crease: Outline)

/** A solid standing from [z0] to [z1]; [inner] is the crease ring, if it has one. */
fun prism(
    p: Projector,
    front: (Sample) -> Boolean,
    ring: List<Sample>,
    inner: List<Sample>?,
    z0: Double,
    z1: Double,
): Prism = Prism(
    sil = poly(hull(ringAt(p, ring, z1) + ringAt(p, ring, z0))),
    crease = if (inner != null) open(ringAt(p, run(inner, front), z1)) else emptyList(),
)

/** A rounded footprint and its crease ring, inset by [b]. */
fun rings(x0: Double, y0: Double, x1: Double, y1: Double, r: Double, b: Double): Pair<List<Sample>, List<Sample>> =
    rrect(x0, y0, x1, y1, r) to rrect(x0 + b, y0 + b, x1 - b, y1 - b, max(0.3, r - b))

/** The left, right and nearest samples of a ring: where dashed drops fall from. */
fun extremes(p: Projector, ring: List<Sample>): Triple<Sample, Sample, Sample> {
    val pr = ring.map { p(it.u, it.v, 0.0) }
    var a = 0
    var b = 0
    var c = 0
    pr.forEachIndexed { k, pt ->
        if (pt.x < pr[a].x) a = k
        if (pt.x > pr[b].x) b = k
        if (pt.y > pr[c].y) c = k
    }
    return Triple(ring[a], ring[b], ring[c])
}

/** Rounds every vertex of a closed polygon; [n] steps a corner, so each vertex becomes n + 1 points. */
fun fillet(points: List<Pt>, radii: List<Double>, n: Int = 4): List<Pt> {
    val m = points.size
    val out = ArrayList<Pt>()
    for (i in 0 until m) {
        val a = points[(i + m - 1) % m]
        val p = points[i]
        val b = points[(i + 1) % m]
        val la = hypot(a.x - p.x, a.y - p.y)
        val lb = hypot(b.x - p.x, b.y - p.y)
        val t = min(radii[i], min(la / 2, lb / 2))
        val p1 = Pt(p.x + (a.x - p.x) / la * t, p.y + (a.y - p.y) / la * t)
        val p2 = Pt(p.x + (b.x - p.x) / lb * t, p.y + (b.y - p.y) / lb * t)
        for (k in 0..n) {
            val s = k.toDouble() / n
            val w = 1 - s
            out.add(
                Pt(
                    w * w * p1.x + 2 * w * s * p.x + s * s * p2.x,
                    w * w * p1.y + 2 * w * s * p.y + s * s * p2.y,
                ),
            )
        }
    }
    return out
}

/** A reflection's path, and the screen heights its fade runs between. */
data class GhostPath(val outline: Outline, val y0: Double, val y1: Double)

fun ghost(p: Projector, front: (Sample) -> Boolean, ring: List<Sample>, z0: Double, depth: Double): GhostPath {
    val f = run(ring, front)
    if (f.isEmpty()) return GhostPath(emptyList(), 0.0, 0.0)
    val lowP = ringAt(p, f, z0 - depth)
    val ends = listOf(f.first(), f.last()).flatMap { q -> seg(p(q.u, q.v, z0), p(q.u, q.v, z0 - depth)) }
    return GhostPath(
        outline = open(lowP) + ends,
        y0 = ringAt(p, f, z0).minOf { it.y },
        y1 = lowP.maxOf { it.y } + 2,
    )
}
