package com.faceentry.zenny.ui.figure

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The fixture protocol of hairline/fixtures.mjs, in Kotlin. */
private class Run(kind: FigureKind) {
    val figure = kind.create()
    var now = 10000.0

    fun settle(frames: Int = 180) {
        repeat(frames) {
            now += 1000.0 / 60
            figure.tick(1.0 / 60, now)
        }
    }
}

private fun pose(kind: FigureKind, name: String): List<FigureShape> {
    val r = Run(kind)
    r.settle()
    if (name == "rest") return r.figure.shapes()
    if (kind == FigureKind.Pegs) {
        r.figure.move(Pt(5.0, 5.0), r.now)
        r.settle()
        if (name == "off") return r.figure.shapes()
        r.figure.leave(r.now)
        r.settle()
    }
    for (i in 0..1) {
        r.figure.move(kind.tour[i], r.now)
        r.settle()
        if (name == "at$i") return r.figure.shapes()
    }
    r.figure.leave(r.now)
    r.settle()
    check(name == "left") { "no pose $name" }
    return r.figure.shapes()
}

private fun fixture(kind: FigureKind, name: String) =
    parseFixture(FigureFixtures.poses["${kind.name.lowercase()}:$name"]!!)

class FiguresTest {
    @Test
    fun `pegs matches the JS at rest`() = assertShapesMatch(fixture(FigureKind.Pegs, "rest"), pose(FigureKind.Pegs, "rest"))

    @Test
    fun `pegs matches the JS at its first stop`() = assertShapesMatch(fixture(FigureKind.Pegs, "at0"), pose(FigureKind.Pegs, "at0"))

    @Test
    fun `pegs matches the JS at its second stop`() = assertShapesMatch(fixture(FigureKind.Pegs, "at1"), pose(FigureKind.Pegs, "at1"))

    @Test
    fun `pegs matches the JS after the pointer leaves`() = assertShapesMatch(fixture(FigureKind.Pegs, "left"), pose(FigureKind.Pegs, "left"))

    @Test
    fun `feed matches the JS at rest`() = assertShapesMatch(fixture(FigureKind.Feed, "rest"), pose(FigureKind.Feed, "rest"))

    @Test
    fun `feed matches the JS at its first stop`() = assertShapesMatch(fixture(FigureKind.Feed, "at0"), pose(FigureKind.Feed, "at0"))

    @Test
    fun `feed matches the JS at its second stop`() = assertShapesMatch(fixture(FigureKind.Feed, "at1"), pose(FigureKind.Feed, "at1"))

    @Test
    fun `feed matches the JS after the pointer leaves`() = assertShapesMatch(fixture(FigureKind.Feed, "left"), pose(FigureKind.Feed, "left"))

    @Test
    fun `loupe matches the JS at rest`() = assertShapesMatch(fixture(FigureKind.Loupe, "rest"), pose(FigureKind.Loupe, "rest"))

    @Test
    fun `loupe matches the JS at its first stop`() = assertShapesMatch(fixture(FigureKind.Loupe, "at0"), pose(FigureKind.Loupe, "at0"))

    @Test
    fun `loupe matches the JS at its second stop`() = assertShapesMatch(fixture(FigureKind.Loupe, "at1"), pose(FigureKind.Loupe, "at1"))

    @Test
    fun `loupe matches the JS after the pointer leaves`() = assertShapesMatch(fixture(FigureKind.Loupe, "left"), pose(FigureKind.Loupe, "left"))

    @Test
    fun `scanner matches the JS at rest`() = assertShapesMatch(fixture(FigureKind.Scanner, "rest"), pose(FigureKind.Scanner, "rest"))

    @Test
    fun `scanner matches the JS at its first stop`() = assertShapesMatch(fixture(FigureKind.Scanner, "at0"), pose(FigureKind.Scanner, "at0"))

    @Test
    fun `scanner matches the JS at its second stop`() = assertShapesMatch(fixture(FigureKind.Scanner, "at1"), pose(FigureKind.Scanner, "at1"))

    @Test
    fun `scanner matches the JS after the pointer leaves`() = assertShapesMatch(fixture(FigureKind.Scanner, "left"), pose(FigureKind.Scanner, "left"))

    @Test
    fun `blocks matches the JS at rest`() = assertShapesMatch(fixture(FigureKind.Blocks, "rest"), pose(FigureKind.Blocks, "rest"))

    @Test
    fun `blocks matches the JS at its first stop`() = assertShapesMatch(fixture(FigureKind.Blocks, "at0"), pose(FigureKind.Blocks, "at0"))

    @Test
    fun `blocks matches the JS at its second stop`() = assertShapesMatch(fixture(FigureKind.Blocks, "at1"), pose(FigureKind.Blocks, "at1"))

    @Test
    fun `blocks matches the JS after the pointer leaves`() = assertShapesMatch(fixture(FigureKind.Blocks, "left"), pose(FigureKind.Blocks, "left"))

    @Test
    fun `a point off the board is rest`() {
        val off = pose(FigureKind.Pegs, "off")
        assertShapesMatch(fixture(FigureKind.Pegs, "off"), off)
        assertShapesMatch(parseFixture(FigureFixtures.poses["pegs:rest"]!!), off)
    }

    @Test
    fun `pegs stops asking for frames once settled`() {
        val r = Run(FigureKind.Pegs)
        r.settle()
        r.now += 1000.0 / 60
        assertFalse(r.figure.tick(1.0 / 60, r.now))
    }

    @Test
    fun `gates matches the JS at rest`() = assertShapesMatch(fixture(FigureKind.Gates, "rest"), pose(FigureKind.Gates, "rest"))

    @Test
    fun `gates matches the JS at its first stop`() = assertShapesMatch(fixture(FigureKind.Gates, "at0"), pose(FigureKind.Gates, "at0"))

    @Test
    fun `gates matches the JS at its second stop`() = assertShapesMatch(fixture(FigureKind.Gates, "at1"), pose(FigureKind.Gates, "at1"))

    @Test
    fun `gates matches the JS after the pointer leaves`() = assertShapesMatch(fixture(FigureKind.Gates, "left"), pose(FigureKind.Gates, "left"))

    @Test
    fun `every figure settles`() {
        for (kind in FigureKind.entries) {
            val r = Run(kind)
            assertTrue(r.figure.shapes().isNotEmpty(), "${kind.name} empty before first tick")
            r.figure.move(kind.tour[0], r.now)
            r.now += 1000.0 / 60
            assertTrue(r.figure.tick(1.0 / 60, r.now), "${kind.name} did not start moving on move")
            r.settle(600)
            r.now += 1000.0 / 60
            assertFalse(r.figure.tick(1.0 / 60, r.now), "${kind.name} still moving after move")
            r.figure.leave(r.now)
            r.now += 1000.0 / 60
            assertTrue(r.figure.tick(1.0 / 60, r.now), "${kind.name} did not start moving on leave")
            r.settle(600)
            r.now += 1000.0 / 60
            assertFalse(r.figure.tick(1.0 / 60, r.now), "${kind.name} still moving after leave")
        }
    }

    @Test
    fun `every figure rests when the pointer moves off the figure`() {
        for (kind in FigureKind.entries) {
            val rest = fixture(kind, "rest")
            for (outside in listOf(Pt(-100.0, -100.0), Pt(500.0, 500.0))) {
                val r = Run(kind)
                r.settle()
                r.figure.move(kind.tour[0], r.now)
                r.settle()
                r.figure.move(outside, r.now)
                r.settle(600)
                assertShapesMatch(rest, r.figure.shapes())
            }
        }
    }
}
