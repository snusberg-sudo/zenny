package com.faceentry.zenny.ui.figure

import com.faceentry.zenny.ui.figure.FigureShape.Dot
import com.faceentry.zenny.ui.figure.FigureShape.Lines
import com.faceentry.zenny.ui.figure.FigureShape.Reflection
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max

/**
 * Pegs, a port of hairline/pegs.js: a desk bill-calendar pegboard with four weekly rails, each
 * drilled with three bare peg sockets, and a turned marker pin sliding in a side track. At rest the
 * pin is bright beside week 2; picking a week slides the pin along its track and lifts that rail,
 * staggered outward, to show every socket empty. [value] is how far the rail lifts (8 to 24).
 */
class PegsFigure(value: Double = 16.0) : FigureModel() {
    private companion object {
        const val N = 4
        const val BW = 124.0
        const val BD = 110.0
        const val BH = 6.0
        const val RX0 = 10.0
        const val RX1 = 94.0
        const val RW = 14.0
        const val STEP = 24.0
        const val Y0 = 12.0
        val REST_H = doubleArrayOf(8.0, 13.0, 9.0, 7.0)
        const val REST_MARK = 1
        const val STAG = 48.0
        const val PIN_X = 111.0

        val SOCK = circ(3.8, 20)
        val SOCK_X = doubleArrayOf(24.0, 52.0, 80.0)
        val PIN_BASE = circ(3.2, 18)
        val PIN_HEAD = circ(6.0, 24)
        val PIN_CR = circ(4.6, 24)

        fun shift(ring: List<Sample>, cx: Double, cy: Double) = ring.map { Sample(it.u + cx, it.v + cy, it.nu, it.nv) }
    }

    /** One weekly rail: its footprint, its height and what it last drew. */
    private class Rail(val cy: Double, val rr: List<Sample>, val ri: List<Sample>, startH: Double) {
        val h = Tween(startH)
        var drawn = Double.NaN
        var hi = false
        var sil: Outline = emptyList()
        var crease: Outline = emptyList()
        val sockets = Array<Outline>(SOCK_X.size) { emptyList() }
        val depths = Array<Outline>(SOCK_X.size) { emptyList() }
    }

    private var liftMax = value

    private val cam = Cam(45.0, 0.5, 1.66).apply {
        fit(
            listOf(
                doubleArrayOf(0.0, 0.0, -BH), doubleArrayOf(BW, BD, -BH), doubleArrayOf(BW, 0.0, 0.0),
                doubleArrayOf(0.0, BD, 0.0), doubleArrayOf(0.0, 0.0, 38.0), doubleArrayOf(PIN_X + 7, BD, 30.0),
            ),
            200.0, 166.0,
        )
    }
    private val p = cam.proj()
    private val front = cam.facing()

    // What never changes: the board, its reflection, the groove and the four track dots.
    private val reflection: Reflection
    private val base: Prism
    private val groove: Outline
    private val trackDots: List<Dot>

    private val rails: List<Rail>

    private val pinY = Tween(Y0 + REST_MARK * STEP + RW / 2)
    private val pinZ = Tween(0.5)
    private var dPinY = Double.NaN
    private var dPinZ = Double.NaN
    private var pinStem: Outline = emptyList()
    private var pinStemCrease: Outline = emptyList()
    private var pinHead: Outline = emptyList()
    private var pinHeadCrease: Outline = emptyList()
    private var pinCenter = Pt(0.0, 0.0)
    private var pinHi = true
    private var act = -1

    init {
        val (br, bi) = rings(0.0, 0.0, BW, BD, 9.0, 2.0)
        val g = ghost(p, front, br, -BH, 14.0)
        reflection = Reflection(g.outline, g.y0, g.y1)
        base = prism(p, front, br, bi, -BH, 0.0)
        groove = poly(ringAt(p, rrect(PIN_X - 4.4, Y0, PIN_X + 4.4, Y0 + (N - 1) * STEP + RW, 3.8, 5), 0.0))
        trackDots = List(N) { i -> Dot(p(PIN_X, Y0 + i * STEP + RW / 2, 0.0), 1.0, "dot off") }
        rails = List(N) { i ->
            val ry0 = Y0 + i * STEP
            val (rr, ri) = rings(RX0, ry0, RX1, ry0 + RW, 3.4, 1.1)
            Rail(ry0 + RW / 2, rr, ri, REST_H[i])
        }
    }

    private fun drawRail(rl: Rail, h: Double) {
        val q = jsRound(h * 40) / 40
        if (q == rl.drawn) return
        rl.drawn = q
        val pr = prism(p, front, rl.rr, rl.ri, 0.0, q)
        rl.sil = pr.sil
        rl.crease = pr.crease
        SOCK_X.forEachIndexed { k, sx ->
            val sr = shift(SOCK, sx, rl.cy)
            rl.sockets[k] = poly(ringAt(p, sr, q))
            rl.depths[k] = open(ringAt(p, run(sr) { !front(it) }, max(1.0, q - 2.6)))
        }
    }

    private fun drawPin(y: Double, z: Double) {
        val qy = jsRound(y * 40) / 40
        val qz = jsRound(z * 40) / 40
        if (qy == dPinY && qz == dPinZ) return
        dPinY = qy
        dPinZ = qz
        val stem = prism(p, front, shift(PIN_BASE, PIN_X, qy), shift(circ(2.1, 18), PIN_X, qy), qz, qz + 16)
        val head = prism(p, front, shift(PIN_HEAD, PIN_X, qy), shift(PIN_CR, PIN_X, qy), qz + 14, qz + 20)
        pinStem = stem.sil
        pinStemCrease = stem.crease
        pinHead = head.sil
        pinHeadCrease = head.crease
        pinCenter = p(PIN_X, qy, qz + 20)
    }

    override fun tick(dt: Double, now: Double): Boolean {
        var moving = false
        for (rl in rails) {
            drawRail(rl, tval(rl.h, now))
            if (!tdone(rl.h, now)) moving = true
        }
        drawPin(tval(pinY, now), tval(pinZ, now))
        if (!tdone(pinY, now) || !tdone(pinZ, now)) moving = true
        return moving
    }

    /** The week under a screen point, or -1 off the board. */
    private fun hit(at: Pt): Int {
        val w = cam.unproj(at.x, at.y, 8.0)
        if (w.x < -4 || w.x > BW + 4 || w.y < -4 || w.y > BD + 4) return -1
        return clamp(floor((w.y - Y0 + (STEP - RW) / 2) / STEP), 0.0, (N - 1).toDouble()).toInt()
    }

    private fun retarget(a: Int, immediate: Boolean, now: Double) {
        val from = if (a >= 0) a else if (act >= 0) act else REST_MARK
        act = a
        val active = a >= 0
        rails.forEachIndexed { i, rl ->
            val dist = if (active) abs(i - a) else 0
            val target = when {
                !active -> REST_H[i]
                dist == 0 -> 10 + liftMax
                dist == 1 -> 10 + liftMax * 0.36
                else -> 7.0
            }
            val delay = if (immediate) 0.0 else abs(i - from) * STAG
            rl.h.set(target, now, delay)
            rl.hi = i == a
        }
        pinY.set(rails[if (active) a else REST_MARK].cy, now, 0.0)
        pinZ.set(if (active) 2.5 else 0.5, now, 0.0)
        pinHi = !active
    }

    override fun move(at: Pt, now: Double) {
        val a = hit(at)
        if (a != act) retarget(a, false, now)
    }

    override fun leave(now: Double) {
        if (act != -1) retarget(-1, false, now)
    }

    /** Changes how far the picked rail lifts. */
    fun set(value: Double, now: Double) {
        liftMax = value
        if (act >= 0) retarget(act, true, now)
    }

    override fun shapes(): List<FigureShape> {
        val out = ArrayList<FigureShape>()
        out.add(reflection)
        out.add(Lines(base.sil, "sil"))
        out.add(Lines(base.crease, "nf lo"))
        out.add(Lines(groove, "nf lo"))
        out.addAll(trackDots)
        for (rl in rails) {
            out.add(Lines(rl.sil, if (rl.hi) "sil hi" else "sil"))
            out.add(Lines(rl.crease, "nf lo"))
            rl.sockets.forEach { out.add(Lines(it, "nf")) }
            rl.depths.forEach { out.add(Lines(it, "nf lo")) }
        }
        val pinSil = if (pinHi) "sil hi" else "sil"
        out.add(Lines(pinStem, pinSil))
        out.add(Lines(pinStemCrease, "nf lo"))
        out.add(Lines(pinHead, pinSil))
        out.add(Lines(pinHeadCrease, "nf lo"))
        out.add(Dot(pinCenter, 1.15, if (pinHi) "dot" else "dot off"))
        return out
    }
}
