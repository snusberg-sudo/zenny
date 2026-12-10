package com.faceentry.zenny.ui.figure

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IsoTest {
    /** The camera and points the fixtures were drawn with: Pegs' board. */
    private fun camera(): Cam {
        val c = Cam(45.0, 0.5, 1.66)
        c.fit(
            listOf(
                doubleArrayOf(0.0, 0.0, -6.0),
                doubleArrayOf(124.0, 110.0, -6.0),
                doubleArrayOf(124.0, 0.0, 0.0),
                doubleArrayOf(0.0, 110.0, 0.0),
                doubleArrayOf(0.0, 0.0, 38.0),
                doubleArrayOf(118.0, 110.0, 30.0),
            ),
            200.0,
            166.0,
        )
        return c
    }

    private fun kernel(key: String) = FigureFixtures.kernel.getValue(key)

    private fun pair(key: String) = kernel(key).split(" ").map { it.toDouble() }

    private fun assertOutlines(expected: Outline, actual: Outline, what: String, tolerance: Double = 0.011) {
        assertEquals(expected.size, actual.size, "$what: polylines")
        expected.zip(actual).forEachIndexed { i, (e, a) ->
            assertEquals(e.closed, a.closed, "$what[$i]: closed")
            assertEquals(e.points.size, a.points.size, "$what[$i]: points")
            e.points.zip(a.points).forEachIndexed { j, (pe, pa) ->
                assertTrue(abs(pe.x - pa.x) <= tolerance && abs(pe.y - pa.y) <= tolerance, "$what[$i][$j]: $pe vs $pa")
            }
        }
    }

    private fun path(text: String) = (parseFixture(text).single() as FixtureShape.Path).outline

    @Test
    fun `projection and fit match the kernel`() {
        val (x, y) = pair("proj")
        val p = camera().proj()(10.0, 20.0, 5.0)
        assertEquals(x, p.x, 0.011)
        assertEquals(y, p.y, 0.011)
    }

    @Test
    fun `unproj matches the kernel`() {
        val (x, y) = pair("unproj")
        val p = camera().unproj(210.0, 150.0, 8.0)
        assertEquals(x, p.x, 0.011)
        assertEquals(y, p.y, 0.011)
    }

    @Test
    fun `unproj undoes proj`() {
        val c = camera()
        val s = c.proj()(10.0, 20.0, 5.0)
        val w = c.unproj(s.x, s.y, 5.0)
        assertEquals(10.0, w.x, 1e-9)
        assertEquals(20.0, w.y, 1e-9)
    }

    @Test
    fun `prism matches the kernel`() {
        val c = camera()
        val (ring, inner) = rings(0.0, 0.0, 124.0, 110.0, 9.0, 2.0)
        val actual = prism(c.proj(), c.facing(), ring, inner, -6.0, 0.0)
        val expected = parseFixture(kernel("prism")).map { (it as FixtureShape.Path).outline }
        assertOutlines(expected[0], actual.sil, "sil")
        assertOutlines(expected[1], actual.crease, "crease")
    }

    @Test
    fun `fillet matches the kernel`() {
        val square = listOf(Pt(0.0, 0.0), Pt(40.0, 0.0), Pt(40.0, 30.0), Pt(0.0, 30.0))
        assertOutlines(path(kernel("fillet")), open(fillet(square, listOf(4.0, 4.0, 4.0, 4.0))), "fillet")
    }

    @Test
    fun `an open path under two points is empty`() {
        assertEquals(emptyList(), open(listOf(Pt(1.0, 1.0))))
    }

    @Test
    fun `a ring of a circle has one sample a step and unit normals`() {
        val ring = circ(3.0, 20)
        assertEquals(20, ring.size)
        for (q in ring) assertEquals(1.0, q.nu * q.nu + q.nv * q.nv, 1e-12)
    }

    @Test
    fun `a run is the cyclic stretch that passes the test`() {
        val ring = circ(1.0, 8)
        val upper = run(ring) { it.v > 0.1 }
        assertEquals(3, upper.size)
        assertTrue(upper.all { it.v > 0.1 })
        assertEquals(emptyList(), run(ring) { false })
        assertEquals(ring, run(ring) { true })
    }

    @Test
    fun `the hull of a square with a point inside is the square`() {
        val corners = listOf(Pt(0.0, 0.0), Pt(10.0, 0.0), Pt(10.0, 10.0), Pt(0.0, 10.0))
        assertEquals(4, hull(corners + Pt(5.0, 5.0)).size)
    }
}
