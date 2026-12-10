package com.faceentry.zenny.ui.figure

/** One drawn element as the fixture generator (`hairline/fixtures.mjs`) wrote it down. */
sealed interface FixtureShape {
    data class Path(val cls: String, val outline: Outline) : FixtureShape
    data class Ghost(val outline: Outline, val y0: Double, val y1: Double) : FixtureShape
    data class Circle(val cls: String, val cx: Double, val cy: Double, val r: Double) : FixtureShape
    data class Ellipse(val cls: String, val cx: Double, val cy: Double, val rx: Double, val ry: Double) : FixtureShape
}

/**
 * Reads a fixture: one line per element, `|` between fields.
 *
 *     path|<class>|<d>
 *     ghost|ghost|<d>|<gradient y1>|<gradient y2>
 *     circle|<class>|<cx> <cy> <r>
 *     ellipse|<class>|<cx> <cy> <rx> <ry>
 */
fun parseFixture(text: String): List<FixtureShape> =
    text.lines().filter { it.isNotEmpty() }.map { line ->
        val f = line.split("|")
        when (f[0]) {
            "path" -> FixtureShape.Path(f[1], parsePath(f[2]))
            "ghost" -> FixtureShape.Ghost(parsePath(f[2]), f[3].toDouble(), f[4].toDouble())
            "circle" -> f[2].split(" ").map { it.toDouble() }.let { FixtureShape.Circle(f[1], it[0], it[1], it[2]) }
            "ellipse" -> f[2].split(" ").map { it.toDouble() }.let { FixtureShape.Ellipse(f[1], it[0], it[1], it[2], it[3]) }
            else -> error("unknown fixture line: $line")
        }
    }

/** An SVG path of the only shape the engine writes: `M x yL x y…`, `Z` closing a subpath, several subpaths, sometimes spaced apart. */
fun parsePath(d: String): Outline =
    d.split("M").map { it.trim() }.filter { it.isNotEmpty() }.map { sub ->
        val closed = sub.endsWith("Z")
        val points = sub.removeSuffix("Z").split("L").filter { it.isNotEmpty() }.map { pair ->
            val xy = pair.split(" ")
            Pt(xy[0].toDouble(), xy[1].toDouble())
        }
        Polyline(points, closed)
    }

private fun normal(cls: String): String = cls.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")

private fun near(a: Double, b: Double, tolerance: Double) = kotlin.math.abs(a - b) <= tolerance

/** Fails unless [actual] draws what [expected] says: same count and order, class, kind and every number within [tolerance]. */
fun assertShapesMatch(expected: List<FixtureShape>, actual: List<FigureShape>, tolerance: Double = 0.011) {
    kotlin.test.assertEquals(expected.size, actual.size, "shape count")
    expected.zip(actual).forEachIndexed { i, (e, a) ->
        val where = "shape $i (${normal(a.cls)})"
        fun expect(ok: Boolean, what: String) {
            if (!ok) kotlin.test.fail("$where: $what\n  expected $e\n  actual   $a")
        }
        fun nums(vararg pairs: Pair<Double, Double>) {
            pairs.forEachIndexed { k, (x, y) -> expect(near(x, y, tolerance), "number $k is $y, expected $x") }
        }
        fun outlines(want: Outline, got: Outline) {
            expect(want.size == got.size, "${got.size} subpaths, expected ${want.size}")
            want.zip(got).forEachIndexed { s, (w, g) ->
                expect(w.closed == g.closed, "subpath $s closed is ${g.closed}, expected ${w.closed}")
                expect(w.points.size == g.points.size, "subpath $s has ${g.points.size} points, expected ${w.points.size}")
                w.points.zip(g.points).forEachIndexed { p, (q, r) ->
                    expect(near(q.x, r.x, tolerance) && near(q.y, r.y, tolerance), "subpath $s point $p is $r, expected $q")
                }
            }
        }
        when (e) {
            is FixtureShape.Path -> {
                expect(a is FigureShape.Lines, "not a path")
                expect(normal(e.cls) == normal(a.cls), "class ${normal(a.cls)}, expected ${normal(e.cls)}")
                outlines(e.outline, (a as FigureShape.Lines).outline)
            }
            is FixtureShape.Ghost -> {
                expect(a is FigureShape.Reflection, "not a reflection")
                a as FigureShape.Reflection
                outlines(e.outline, a.outline)
                nums(e.y0 to a.y0, e.y1 to a.y1)
            }
            is FixtureShape.Circle -> {
                expect(a is FigureShape.Dot, "not a dot")
                a as FigureShape.Dot
                expect(normal(e.cls) == normal(a.cls), "class ${normal(a.cls)}, expected ${normal(e.cls)}")
                nums(e.cx to a.center.x, e.cy to a.center.y, e.r to a.r)
            }
            is FixtureShape.Ellipse -> {
                expect(a is FigureShape.FlatDot, "not a flat dot")
                a as FigureShape.FlatDot
                expect(normal(e.cls) == normal(a.cls), "class ${normal(a.cls)}, expected ${normal(e.cls)}")
                nums(e.cx to a.center.x, e.cy to a.center.y, e.rx to a.rx, e.ry to a.ry)
            }
        }
    }
}
