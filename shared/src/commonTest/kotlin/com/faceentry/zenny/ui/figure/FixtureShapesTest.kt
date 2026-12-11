package com.faceentry.zenny.ui.figure

import kotlin.test.Test
import kotlin.test.assertEquals

class FixtureShapesTest {
    @Test
    fun `a fixture line of each kind is read back`() {
        val text = """
            path|sil hi|M1 2L3.5 -4Z
            path|nf lo|M0 0L1 1M5 5L6 6
            ghost|ghost|M1 2L3 4M5 6L7 8|10.5|20
            circle|dot off|1.5 2 3
            ellipse|dot|4 5 6 7
        """.trimIndent()

        val shapes = parseFixture(text)

        assertEquals(
            listOf(
                FixtureShape.Path("sil hi", listOf(Polyline(listOf(Pt(1.0, 2.0), Pt(3.5, -4.0)), closed = true))),
                FixtureShape.Path(
                    "nf lo",
                    listOf(
                        Polyline(listOf(Pt(0.0, 0.0), Pt(1.0, 1.0)), closed = false),
                        Polyline(listOf(Pt(5.0, 5.0), Pt(6.0, 6.0)), closed = false),
                    ),
                ),
                FixtureShape.Ghost(
                    listOf(
                        Polyline(listOf(Pt(1.0, 2.0), Pt(3.0, 4.0)), closed = false),
                        Polyline(listOf(Pt(5.0, 6.0), Pt(7.0, 8.0)), closed = false),
                    ),
                    y0 = 10.5,
                    y1 = 20.0,
                ),
                FixtureShape.Circle("dot off", 1.5, 2.0, 3.0),
                FixtureShape.Ellipse("dot", 4.0, 5.0, 6.0, 7.0),
            ),
            shapes,
        )
    }

    @Test
    fun `an empty path is an empty outline`() {
        assertEquals(listOf(FixtureShape.Path("nf", emptyList())), parseFixture("path|nf|"))
    }

    @Test
    fun `every pose in the generated fixtures reads`() {
        for ((key, text) in FigureFixtures.poses) {
            assertEquals(true, parseFixture(text).isNotEmpty(), key)
        }
    }
}
