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
