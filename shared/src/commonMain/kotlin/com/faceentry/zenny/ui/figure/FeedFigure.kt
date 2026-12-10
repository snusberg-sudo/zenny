package com.faceentry.zenny.ui.figure

import com.faceentry.zenny.ui.figure.FigureShape.Dot
import com.faceentry.zenny.ui.figure.FigureShape.Lines
import com.faceentry.zenny.ui.figure.FigureShape.Reflection
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Feed, a port of hairline/feed.js: a compact counter receipt printer with a hinged paper hood, a
 * tactile feed button, and a blank paper tongue resting past the tear slot. Scrubbing forward along
 * the paper axis depresses the button, turns the platen roller and drapes blank paper onto the
 * counter with nothing printed. [value] is how far the paper feeds (22 to 60).
 */
class FeedFigure(value: Double = 42.0) : FigureModel() {
    private companion object {
        const val PW = 78.0
        const val PD = 82.0
        const val BH = 20.0
        const val TH = 44.0
        const val PX0 = 11.0
        const val PX1 = 53.0
        const val SY = 45.0
        const val SZ = 43.5
        const val L_REST = 34.0
        const val Y_HIT0 = 28.0
        const val Y_HIT1 = 122.0
    }

    /** Smooth 3D trajectory (y, z): arches out of the slot and settles gently onto the counter. */
    private fun paperCurve(s: Double, arch: Double): Pair<Double, Double> {
        val k = 0.025 + arch * 0.007
        val th0 = 0.74 - arch * 0.12
        var y = SY
        var z = SZ
        val steps = max(1, ceil(s / 3).toInt())
        val ds = s / steps
        for (i in 0 until steps) {
            var ang = max(-0.58, th0 - k * (i + 0.5) * ds)
            // Softly level out as the receipt approaches the counter plane (z = 2.5).
            if (ang < 0 && z < 16) ang *= clamp((z - 2.5) / 13.5, 0.0, 1.0)
            y += cos(ang) * ds
            z = max(2.5, z + sin(ang) * ds)
        }
        return y to z
    }

    private class Paper(val sil: Outline, val thick: Outline, val ticks: Outline, val crease: Outline, val tipEdge: Outline)

    private fun paperPaths(len: Double, arch: Double): Paper {
        val segs = 18
        val left = ArrayList<Pt>()
        val right = ArrayList<Pt>()
        val thick = ArrayList<Pt>()
        for (i in 0..segs) {
            val (y, z) = paperCurve(len * i / segs, arch)
            left.add(p(PX0, y, z))
            right.add(p(PX1, y, z))
            thick.add(p(PX1, y, z - 1.2))
        }
        val (ey, ez) = paperCurve(len, arch)
        val (py, pz) = paperCurve(max(0.0, len - 2), arch)
        val tl = hypot(ey - py, ez - pz).let { if (it == 0.0) 1.0 else it }
        val dy = (ey - py) / tl
        val dz = (ez - pz) / tl
        val tip = ArrayList<Pt>()
        for (i in 0..10) {
            val bump = if (i % 2 == 1) 1.5 else 0.0
            tip.add(p(lerp(PX0, PX1, i / 10.0), ey + dy * bump, ez + dz * bump))
        }
        val ticks = ArrayList<Polyline>()
        var s = 10.0
        while (s < len - 6) {
            val (y, z) = paperCurve(s, arch)
            ticks.addAll(seg(p(PX0 + 2.6, y, z), p(PX0 + 5.2, y, z)))
            s += 10
        }
        return Paper(
            sil = poly(left + tip.subList(1, tip.size - 1) + right.reversed()),
            thick = open(thick),
            ticks = ticks,
            crease = seg(p(PX0 + 1.5, SY + 1, SZ + 0.5), p(PX1 - 1.5, SY + 1, SZ + 0.5)),
            tipEdge = open(tip),
        )
    }

    private var maxFeed = value

    private val cam = Cam(45.0, 0.5, 2.0)
    private val p: Projector
    private val front: (Sample) -> Boolean

    // What never changes.
    private val reflection: Reflection
    private val base: Prism
    private val apron: Prism
    private val hood: Prism
    private val hinge: Outline
    private val slot: Outline
    private val bezelDot: Dot

    private val btnR: List<Sample>
    private val btnI: List<Sample>

    // What the springs move.
    private val spLen = Spring(L_REST, eps = 0.05)
    private val spArch = Spring(0.22, k = 82.0, c = 16.0, eps = 0.002)
    private val spBtn = Spring(0.0, eps = 0.01)
    private var dLen = Double.NaN
    private var dArch = Double.NaN
    private var dBtn = Double.NaN
    private var drawn = false

    private var btn: Prism = Prism(emptyList(), emptyList())
    private var statusCenter = Pt(0.0, 0.0)
    private var paper = Paper(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    private var rollerCenter = Pt(0.0, 0.0)

    private var overU: Double? = null
    private var active = false

    init {
        val (farY, farZ) = paperCurve(L_REST + 60, 0.8)
        cam.fit(
            listOf(
                doubleArrayOf(0.0, 0.0, 0.0), doubleArrayOf(PW, PD, -8.0), doubleArrayOf(PW, 0.0, 0.0), doubleArrayOf(0.0, PD, 0.0),
                doubleArrayOf(0.0, 0.0, TH + 12), doubleArrayOf(PX0, farY + 3, farZ), doubleArrayOf(PX1, farY + 3, farZ),
            ),
            204.0, 166.0,
        )
        p = cam.proj()
        front = cam.facing()

        val baseO = rrect(0.0, 0.0, PW, PD, 8.0, 6)
        val baseI = rrect(2.0, 2.0, PW - 2, PD - 2, 6.0, 6)
        val g = ghost(p, front, baseO, 0.0, 14.0)
        reflection = Reflection(g.outline, g.y0, g.y1)
        base = prism(p, front, baseO, baseI, 0.0, BH)

        // Front lower apron deck and back tapered paper-roll hood.
        apron = tapered(
            rrect(3.0, 46.0, PW - 3, PD - 3, 5.0, 6), rrect(4.0, 48.0, PW - 4, PD - 5, 4.5, 6),
            rrect(5.4, 49.4, PW - 5.4, PD - 6.4, 3.2, 6), BH, BH + 10,
        )
        hood = tapered(
            rrect(2.0, 2.0, PW - 2, 49.0, 7.0, 6), rrect(5.0, 6.0, PW - 5, 45.0, 6.0, 6),
            rrect(6.8, 7.8, PW - 6.8, 43.2, 4.4, 6), BH, TH,
        )
        // Lid-release hinge groove across the paper-roll hood top.
        hinge = seg(p(10.0, 19.0, TH), p(PW - 10, 19.0, TH))

        // Recessed top exit slot.
        slot = poly(ringAt(p, rrect(PX0 - 3, SY - 2.2, PX1 + 3, SY + 2.8, 1.6, 4), TH))

        val (r, i) = rings(59.0, 60.0, 70.0, 71.0, 3.0, 1.0)
        btnR = r
        btnI = i
        bezelDot = Dot(p(64.5, 54.5, BH + 10), 1.0, "dot off")
    }

    private fun tapered(foot: List<Sample>, top: List<Sample>, inner: List<Sample>, z0: Double, z1: Double) = Prism(
        sil = poly(hull(ringAt(p, foot, z0) + ringAt(p, top, z1))),
        crease = open(ringAt(p, run(inner, front), z1)),
    )

    private fun drawAll() {
        val l = jsRound(spLen.x * 20) / 20
        val a = jsRound(spArch.x * 200) / 200
        val b = jsRound(spBtn.x * 50) / 50
        if (b != dBtn) {
            dBtn = b
            val z1 = BH + 14.2 - b
            btn = prism(p, front, btnR, btnI, BH + 9.5, z1)
            statusCenter = p(64.5, 65.5, z1)
        }
        if (l != dLen || a != dArch) {
            dLen = l
            dArch = a
            paper = paperPaths(l, a)
            rollerCenter = p(PX1 + 1.5, SY + sin(l * 0.25) * 1.3, TH)
        }
        drawn = true
    }

    override fun tick(dt: Double, now: Double): Boolean {
        var moving = false
        if (stepS(spLen, dt)) moving = true
        if (stepS(spArch, dt)) moving = true
        if (stepS(spBtn, dt)) moving = true
        drawAll()
        return moving
    }

    private fun retarget() {
        val u0 = overU
        active = u0 != null
        val u = u0 ?: 0.0
        spLen.t = L_REST + maxFeed * u
        spArch.t = if (active) 0.22 + 0.58 * u else 0.22
        spBtn.t = if (active) 0.8 + 1.6 * u else 0.0
    }

    /** How far along the paper a screen point is, 0 to 1, or null off the printer. */
    private fun hit(at: Pt): Double? {
        val w = cam.unproj(at.x, at.y, 14.0)
        if (w.x < -12 || w.x > PW + 14 || w.y < -6 || w.y > Y_HIT1 + 10) return null
        return clamp((w.y - Y_HIT0) / (Y_HIT1 - Y_HIT0), 0.0, 1.0)
    }

    override fun move(at: Pt, now: Double) {
        overU = hit(at)
        retarget()
    }

    override fun leave(now: Double) {
        overU = null
        retarget()
    }

    /** Changes how far the paper feeds. */
    fun set(value: Double) {
        maxFeed = value
        if (overU != null) retarget()
    }

    override fun shapes(): List<FigureShape> {
        if (!drawn) return emptyList()
        val out = ArrayList<FigureShape>()
        out.add(reflection)
        out.add(Lines(base.sil, "sil"))
        out.add(Lines(base.crease, "nf lo"))
        out.add(Lines(apron.sil, "sil"))
        out.add(Lines(apron.crease, "nf lo"))
        out.add(Lines(hood.sil, "sil"))
        out.add(Lines(hood.crease, "nf lo"))
        out.add(Lines(hinge, "nf lo"))
        out.add(Lines(slot, "lo"))
        out.add(Dot(rollerCenter, 1.1, "dot m"))
        out.add(Lines(btn.sil, if (active) "sil" else "sil hi"))
        out.add(Lines(btn.crease, "nf lo"))
        out.add(Dot(statusCenter, 1.2, if (active) "dot off" else "dot"))
        out.add(bezelDot)
        out.add(Lines(paper.thick, "nf lo"))
        out.add(Lines(paper.sil, if (active) "sil hi" else "sil"))
        out.add(Lines(paper.crease, "nf lo"))
        out.add(Lines(paper.ticks, "nf lo"))
        out.add(Lines(paper.tipEdge, if (active) "nf hi" else "nf"))
        return out
    }
}
