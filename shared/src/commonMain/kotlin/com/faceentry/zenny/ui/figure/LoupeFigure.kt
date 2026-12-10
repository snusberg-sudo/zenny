package com.faceentry.zenny.ui.figure

import com.faceentry.zenny.ui.figure.FigureShape.Dot
import com.faceentry.zenny.ui.figure.FigureShape.Lines
import com.faceentry.zenny.ui.figure.FigureShape.Reflection
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin

/**
 * Loupe, a port of hairline/loupe.js: a round desk magnifying glass hovering over a bare scalloped
 * receipt slip on a counter mat. At rest the handle is bright; gliding the pointer moves the loupe
 * across four empty bands of the slip while the lens rim takes the highlight and reveals nothing
 * underneath. [value] is the sweep reach (20 to 48).
 */
class LoupeFigure(value: Double = 36.0) : FigureModel() {
    private companion object {
        const val MW = 112.0
        const val MD = 124.0
        const val MH = 4.0
        const val SX0 = 22.0
        const val SX1 = 90.0
        const val SY0 = 14.0
        const val SY1 = 110.0
        const val RO = 21.0
        const val RI = 16.2
        const val LH = 5.5
        const val HL_LEN = 36.0
        const val CX0 = 46.0
        const val CY0 = 46.0
        const val Z_REST = 20.0
        const val Z_INSPECT = 13.0

        val OUT_C = circ(RO, 40)
        val IN_C = circ(RI, 36)
        val CR_C = circ(RO - 1.5, 40)
        val HD_O = rrect(-3.8, RO - 1.5, 3.8, RO + HL_LEN, 3.4, 5)
        val HD_I = rrect(-2.4, RO, 2.4, RO + HL_LEN - 1.4, 2.0, 5)

        fun shift(ring: List<Sample>, cx: Double, cy: Double) = ring.map { Sample(it.u + cx, it.v + cy, it.nu, it.nv) }

        /** Signed area of a screen polygon, so the inner hole winds opposite to the outer hull. */
        fun area2(pts: List<Pt>): Double {
            var a = 0.0
            for (i in pts.indices) {
                val p = pts[i]
                val q = pts[(i + 1) % pts.size]
                a += p.x * q.y - q.x * p.y
            }
            return a
        }
    }

    /** The bare receipt slip: scalloped top and bottom, a shadow edge and four pairs of band ticks. */
    private class Slip(val sheet: Outline, val shadow: Outline, val bands: Outline)

    /** The loupe at one pose. */
    private class Pose(
        val scanRing: Outline,
        val drop: Outline,
        val handleSil: Outline,
        val handleCr: Outline,
        val pommel: Pt,
        val bezelSil: Outline,
        val bezelCr: Outline,
        val innerRim: Outline,
        val glint: Outline,
    )

    private var reach = value

    private val cam = Cam(45.0, 0.5, 1.68).apply {
        fit(
            listOf(
                doubleArrayOf(0.0, 0.0, -MH), doubleArrayOf(MW, MD, -MH), doubleArrayOf(MW + 22, MD + 6, 0.0),
                doubleArrayOf(0.0, MD, 0.0), doubleArrayOf(0.0, 0.0, Z_REST + LH + 6), doubleArrayOf(MW, 0.0, Z_REST + LH),
            ),
            198.0, 166.0,
        )
    }
    private val p = cam.proj()
    private val front = cam.facing()

    // What never changes: the mat, its reflection and the slip.
    private val reflection: Reflection
    private val base: Prism
    private val slip: Slip

    // What the springs move.
    private val spX = Spring(CX0, eps = 0.04)
    private val spY = Spring(CY0, eps = 0.04)
    private val spZ = Spring(Z_REST, eps = 0.04)
    private var dX = Double.NaN
    private var dY = Double.NaN
    private var dZ = Double.NaN
    private lateinit var pose: Pose

    private var over: Pt? = null
    private var active = false

    init {
        val (mr, mi) = rings(0.0, 0.0, MW, MD, 9.0, 2.0)
        val g = ghost(p, front, mr, -MH, 14.0)
        reflection = Reflection(g.outline, g.y0, g.y1)
        base = prism(p, front, mr, mi, -MH, 0.0)
        slip = receiptPaths()
        drawAll()
    }

    /** Builds a bare receipt slip with gently scalloped top and bottom edges. */
    private fun receiptPaths(): Slip {
        val top = ArrayList<Pt>()
        val bot = ArrayList<Pt>()
        for (i in 0..12) {
            val x = lerp(SX0, SX1, i / 12.0)
            val bump = if (i % 2 == 1) 1.4 else 0.0
            top.add(p(x, SY0 - bump, 0.8))
            bot.add(p(x, SY1 + bump, 0.8))
        }
        val sheet = poly(top + bot.reversed())
        val shadow = open(listOf(p(SX1, SY0, 0.0), p(SX1, SY1, 0.0), p(SX0, SY1, 0.0)))
        // Four faint empty band margin ticks along the left edge (shows zero entries).
        val bands = ArrayList<Polyline>()
        for (k in 0 until 4) {
            val y = lerp(SY0 + 14, SY1 - 14, k / 3.0)
            bands.addAll(seg(p(SX0 + 4, y, 0.8), p(SX0 + 9, y, 0.8)))
            bands.addAll(seg(p(SX1 - 9, y, 0.8), p(SX1 - 4, y, 0.8)))
        }
        return Slip(sheet, shadow, bands)
    }

    private fun loupePose(cx: Double, cy: Double, z: Double): Pose {
        val ro = shift(OUT_C, cx, cy)
        val ri = shift(IN_C, cx, cy)
        val rc = shift(CR_C, cx, cy)
        val oHull = hull(ringAt(p, ro, z) + ringAt(p, ro, z + LH))
        var iHole = ringAt(p, ri, z + LH)
        if (area2(oHull).sign == area2(iHole).sign) iHole = iHole.reversed()
        val bezelSil = poly(oHull) + poly(iHole)
        val bezelCr = open(ringAt(p, run(rc, front), z + LH))
        val innerRim = poly(ringAt(p, ri, z))
        // Subtle diagonal glass glint lines inside the open lens.
        val glint = seg(p(cx - 7, cy - 5, z + LH - 1), p(cx - 2, cy - 10, z + LH - 1)) +
            seg(p(cx - 4, cy - 1, z + LH - 1), p(cx + 3, cy - 8, z + LH - 1))
        // Dashed inspection ring projected straight down onto the bare receipt paper.
        val scanRing = poly(ringAt(p, shift(IN_C, cx, cy), 0.9))
        val drop = seg(p(cx - RI, cy, z), p(cx - RI, cy, 0.9)) + seg(p(cx + RI, cy, z), p(cx + RI, cy, 0.9))

        // Tapered rounded handle extending diagonally down-right (+x) without foreshortening.
        val ca = cos(-0.08)
        val sa = sin(-0.08)
        fun hp(u: Double, v: Double, w: Double) = p(cx + v * ca - u * sa, cy + v * sa + u * ca, z + 1.0 + w)
        val hTop = HD_O.map { hp(it.u, it.v, 4.2) }
        val hBot = HD_O.map { hp(it.u, it.v, 0.0) }
        val hCr = HD_I.map { hp(it.u, it.v, 4.2) }

        return Pose(
            scanRing = scanRing,
            drop = drop,
            handleSil = poly(hull(hTop + hBot)),
            handleCr = poly(hCr),
            pommel = hp(0.0, RO + HL_LEN - 5, 4.2),
            bezelSil = bezelSil,
            bezelCr = bezelCr,
            innerRim = innerRim,
            glint = glint,
        )
    }

    private fun drawAll() {
        val x = jsRound(spX.x * 20) / 20
        val y = jsRound(spY.x * 20) / 20
        val z = jsRound(spZ.x * 20) / 20
        if (x == dX && y == dY && z == dZ) return
        dX = x
        dY = y
        dZ = z
        pose = loupePose(x, y, z)
    }

    override fun tick(dt: Double, now: Double): Boolean {
        var moving = false
        if (stepS(spX, dt)) moving = true
        if (stepS(spY, dt)) moving = true
        if (stepS(spZ, dt)) moving = true
        drawAll()
        return moving
    }

    private fun retarget() {
        val o = over
        active = o != null
        if (o != null) {
            val mx = (SX0 + SX1) / 2
            val my = (SY0 + SY1) / 2
            val dx = o.x - mx
            val dy = o.y - my
            val d = hypot(dx, dy).let { if (it == 0.0) 1.0 else it }
            val sc = min(1.0, reach / d)
            spX.t = clamp(mx + dx * sc, SX0 + 12, SX1 - 12)
            spY.t = clamp(my + dy * sc, SY0 + 14, SY1 - 14)
            spZ.t = Z_INSPECT
        } else {
            spX.t = CX0
            spY.t = CY0
            spZ.t = Z_REST
        }
    }

    override fun move(at: Pt, now: Double) {
        val w = cam.unproj(at.x, at.y, 0.0)
        over = if (w.x >= -4 && w.x <= MW + 4 && w.y >= -4 && w.y <= MD + 4) w else null
        retarget()
    }

    override fun leave(now: Double) {
        over = null
        retarget()
    }

    /** Changes the sweep reach. */
    fun set(value: Double) {
        reach = value
        if (over != null) retarget()
    }

    override fun shapes(): List<FigureShape> {
        val q = pose
        val out = ArrayList<FigureShape>()
        out.add(reflection)
        out.add(Lines(base.sil, "sil"))
        out.add(Lines(base.crease, "nf lo"))
        out.add(Lines(slip.shadow, "nf lo"))
        out.add(Lines(slip.sheet, "sil"))
        out.add(Lines(slip.bands, "nf lo"))
        out.add(Lines(q.scanRing, "dash"))
        out.add(Lines(q.drop, "dash"))
        out.add(Lines(q.innerRim, "nf lo"))
        out.add(Lines(q.bezelSil, if (active) "sil hi" else "sil"))
        out.add(Lines(q.bezelCr, "nf lo"))
        out.add(Lines(q.glint, "nf lo"))
        out.add(Lines(q.handleSil, if (active) "sil" else "sil hi"))
        out.add(Lines(q.handleCr, "nf lo"))
        out.add(Dot(q.pommel, 1.2, if (active) "dot off" else "dot"))
        return out
    }
}
