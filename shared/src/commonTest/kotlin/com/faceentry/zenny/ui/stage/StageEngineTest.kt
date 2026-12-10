package com.faceentry.zenny.ui.stage

import com.faceentry.zenny.ui.figure.FigureKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StageEngineTest {
    private val button = BlockRect(0f, 600f, 350f, 54f, 16f)

    private fun row(id: String, y: Float) =
        BlockSpec(BlockKey.Entry(id), BlockRect(0f, y, 40f, 40f, 12f), BlockLook.Tile, spoken = id)

    private fun bar(id: String, y: Float, w: Float, members: List<String>, shade: Float = 0f) =
        BlockSpec(BlockKey.Group(id), BlockRect(0f, y, w, 12f, 4f), BlockLook.Solid, shade = shade, spoken = id, members = members)

    private fun engine(vararg rows: BlockSpec) = StageEngine().apply { show(rows.toList()) }

    private fun StageEngine.show(rows: List<BlockSpec>) = show(StageLayout(rows, emptyList(), 800f), "home", 0f, 0f, 800f, false)

    @Test
    fun `a new row grows out of the button that made it`() {
        val engine = engine(row("1", 100f))
        engine.growFrom = button

        engine.show(listOf(row("2", 100f), row("1", 160f)))

        assertEquals(button, engine.springs[BlockKey.Entry("2")])
    }

    @Test
    fun `only the next new row does`() {
        val engine = engine(row("1", 100f))
        engine.growFrom = button
        engine.show(listOf(row("2", 100f), row("1", 160f)))

        engine.show(listOf(row("3", 100f), row("2", 160f), row("1", 220f)))

        assertNotEquals(button, engine.springs[BlockKey.Entry("3")])
    }

    @Test
    fun `several new rows do not all come out of it`() {
        val engine = engine(row("1", 100f))
        engine.growFrom = button

        engine.show(listOf(row("2", 100f), row("3", 160f)))

        assertNotEquals(button, engine.springs[BlockKey.Entry("2")])
    }

    @Test
    fun `a layout shown with reduced motion lands blocks that were mid flight`() {
        val engine = engine(row("1", 100f))
        engine.tick(1L)
        engine.show(listOf(row("1", 400f)))
        engine.tick(1L + 100_000_000L)

        engine.show(StageLayout(listOf(row("1", 500f)), emptyList(), 800f), "home", 0f, 0f, 800f, true)

        assertEquals(500f, engine.springs[BlockKey.Entry("1")]?.y)
    }

    @Test
    fun `a group's words leave with the purchase drawn on top of it`() {
        val group = bar("cat:1", y = 100f, w = 240f, members = listOf("a", "b", "c")).copy(label = "Groceries", rect = BlockRect(0f, 100f, 240f, 120f, 14f))
        val engine = StageEngine()
        engine.show(StageLayout(listOf(group), emptyList(), 800f), "home", 0f, 0f, 800f, false)

        engine.show(StageLayout(listOf(row("a", 300f), row("b", 360f), row("c", 420f)), emptyList(), 800f), "activity", 0f, 0f, 800f, false)

        val carriers = engine.actors.filter { it.was?.label == "Groceries" }
        assertEquals(1, carriers.size, "only one carries the words")
        // They all start where the group was: any purchase drawn later would cover the words.
        assertEquals(engine.actors.last { it.key is BlockKey.Entry }, carriers.single())
    }

    @Test
    fun `old words fade out as slowly as other words`() {
        val engine = engine(row("1", 100f))
        var nanos = 1L
        engine.tick(nanos)
        engine.show(listOf(row("1", 100f).copy(look = BlockLook.Solid, label = "Groceries")))
        // Frame by frame: the engine caps a single long frame.
        repeat(8) { nanos += 16_000_000L; engine.tick(nanos) }

        val actor = engine[BlockKey.Entry("1")]!!
        assertTrue(actor.oldContents(engine.clock) in 0.2f..0.5f, "about a third left at 0.128 s")
    }

    @Test
    fun `a block has nearly its new colour a fifth of a second into a move`() {
        val engine = engine(row("1", 100f))
        var nanos = 1L
        engine.tick(nanos)
        engine.show(listOf(row("1", 400f).copy(look = BlockLook.Solid)))
        repeat(12) { nanos += 16_000_000L; engine.tick(nanos) }

        assertTrue(engine[BlockKey.Entry("1")]!!.change(engine.clock) >= 0.95f)
    }

    @Test
    fun `new words are already showing while the old ones go`() {
        val coming = LabelGroup(emptyList(), 0f, 0f, startedAt = 0f, alphaFrom = 0f, arriving = true)
        val going = LabelGroup(emptyList(), 0f, 0f, startedAt = 0f, alphaFrom = 1f, arriving = false)

        assertTrue(coming.alpha(0.09f) >= 0.35f)
        assertTrue(going.alpha(0.09f) > 0f)
        assertTrue(coming.blur(0.09f) <= going.blur(0.09f))
        assertEquals(1f, coming.alpha(0.36f))
    }

    @Test
    fun `a figure label swaps in place like words`() {
        fun figure(kind: FigureKind) = LabelSpec("figure:${kind.name}", 25f, 20f, 300f, style = LabelStyle.Figure, figure = kind)
        val feed = figure(FigureKind.Feed)
        val loupe = figure(FigureKind.Loupe)
        val engine = StageEngine()
        engine.show(StageLayout(emptyList(), listOf(feed), 800f), "activity", 0f, 0f, 800f, false)
        var nanos = 1L
        repeat(40) { engine.tick(nanos); nanos += 16_000_000L }
        assertEquals(listOf(feed), engine.staying)

        engine.show(StageLayout(emptyList(), listOf(loupe), 800f), "activity", 0f, 0f, 800f, false)

        assertEquals(listOf(feed), engine.departing?.labels)
        assertEquals(listOf(loupe), engine.arriving?.labels)
        assertEquals(0f, engine.departing?.shift)
        assertTrue(engine.staying.isEmpty())
        assertTrue(engine.actors.isEmpty(), "no block and no move")
    }

    private val heart = BlockRect(150f, 300f, 50f, 70f, 6f)

    @Test
    fun `a burst sends every block on screen out of one place`() {
        val engine = engine()
        engine.burstFrom = heart

        engine.show(listOf(row("1", 100f), row("2", 160f), row("far", 2000f)))

        assertEquals(heart, engine.springs[BlockKey.Entry("1")])
        assertEquals(heart, engine.springs[BlockKey.Entry("2")])
        assertEquals(2000f, engine.springs[BlockKey.Entry("far")]?.y)
        assertNull(engine.burstFrom, "only once")
    }

    @Test
    fun `gathering takes every block into one place and then they are gone`() {
        val engine = engine(row("1", 100f), row("2", 160f), row("far", 2000f))
        engine.gatherInto = heart

        engine.show(emptyList())
        assertEquals(2, engine.actors.size, "what is off screen just goes")
        var nanos = 1L
        repeat(120) { engine.tick(nanos); nanos += 16_000_000 }

        assertEquals(0, engine.actors.size)
    }

    @Test
    fun `a bar receiving gathering purchases stays hidden until they land`() {
        val purchase = row("1", 430f)
        val bar = BlockSpec(
            BlockKey.Group("cat:1"),
            BlockRect(0f, 89f, 240f, 12f, 4f),
            BlockLook.Solid,
            spoken = "Groceries",
            members = listOf("1")
        )
        val engine = engine(purchase)
        engine.show(StageLayout(listOf(bar), emptyList(), 800f), "stats", 0f, 0f, 800f, false)

        var nanos = 1_000_000L
        engine.tick(nanos)
        // Mid-flight (~0.24s): the purchase is still flying and the destination bar is still hidden.
        repeat(15) {
            nanos += 16_000_000L
            engine.tick(nanos)
        }
        assertEquals(0f, engine[bar.key]?.alpha(engine.clock))
        assertNotEquals(null, engine[purchase.key])

        // After landing (~0.50s): the destination bar is fully visible and the gathering purchase is gone.
        repeat(20) {
            nanos += 16_000_000L
            engine.tick(nanos)
        }
        assertEquals(1f, engine[bar.key]?.alpha(engine.clock))
        assertNull(engine[purchase.key])
    }

    @Test
    fun `switching back and forth between stats bar modes keeps destination bars hidden until pieces land`() {
        val catTop = bar("cat:5", y = 31f, w = 353f, members = listOf("a"), shade = 0f)
        val catLow = bar("cat:6", y = 263f, w = 49f, members = listOf("b"), shade = 0.8f)
        val payTop = bar("pay:3", y = 31f, w = 353f, members = listOf("a", "b"), shade = 0f)
        val categoryLayout = StageLayout(listOf(catTop, catLow), emptyList(), 800f)
        val paidLayout = StageLayout(listOf(payTop), emptyList(), 800f)

        val engine = StageEngine()
        engine.show(categoryLayout, "stats:category", 0f, 0f, 800f, false)
        var nanos = 1_000_000L
        engine.tick(nanos)

        // Category -> Paid with: leaving plain bars drop immediately and Paid bar waits for gathering pieces.
        engine.show(paidLayout, "stats:paid", 0f, 0f, 800f, false)
        assertNull(engine[catLow.key])
        assertEquals(0f, engine[payTop.key]?.alpha(engine.clock))

        // Switch back to Category mid-flight (~0.10s): destination bar stays hidden while piece flies back.
        repeat(6) {
            nanos += 16_000_000L
            engine.tick(nanos)
        }
        engine.show(categoryLayout, "stats:category", 0f, 0f, 800f, false)
        assertNull(engine[payTop.key])
        assertEquals(0f, engine[catLow.key]?.alpha(engine.clock))

        // Still hidden at +0.24s while the piece is flying to cat:6.
        repeat(15) {
            nanos += 16_000_000L
            engine.tick(nanos)
        }
        assertEquals(0f, engine[catLow.key]?.alpha(engine.clock))
        assertNotEquals(null, engine[BlockKey.Entry("b")])

        // Visible once landed (~0.50s), and the flying piece is gone.
        repeat(20) {
            nanos += 16_000_000L
            engine.tick(nanos)
        }
        assertEquals(1f, engine[catLow.key]?.alpha(engine.clock))
        assertNull(engine[BlockKey.Entry("b")])
    }

    @Test
    fun `a bar still fading out stays hidden until gathering pieces land when returning to its mode`() {
        val cat = bar("cat:1", y = 89f, w = 240f, members = listOf("a")).copy(label = "Groceries")
        val pay = bar("pay:1", y = 31f, w = 240f, members = listOf("a"))
        val engine = StageEngine()
        engine.show(StageLayout(listOf(cat), emptyList(), 800f), "stats:category", 0f, 0f, 800f, false)
        var nanos = 1_000_000L
        engine.tick(nanos)

        // Leave Category: labeled group stays in byKey fading out over 0.16s.
        engine.show(StageLayout(listOf(pay), emptyList(), 800f), "stats:paid", 0f, 0f, 800f, false)
        repeat(4) {
            nanos += 16_000_000L
            engine.tick(nanos)
        }
        assertNotEquals(null, engine[cat.key])

        // Return to Category while cat:1 is still in byKey: it must wait for the gathering piece, not fade up at wait 0.
        engine.show(StageLayout(listOf(cat), emptyList(), 800f), "stats:category", 0f, 0f, 800f, false)
        repeat(10) {
            nanos += 16_000_000L
            engine.tick(nanos)
        }
        assertEquals(0f, engine[cat.key]?.alpha(engine.clock))
    }

    @Test
    fun `orphaned gathering pieces fade out when switching to another mode mid flight`() {
        val first = row("1", 300f)
        val second = row("2", 360f)
        val cat = bar("cat:1", y = 263f, w = 180f, members = listOf("1", "2"))
        val pay = bar("pay:1", y = 31f, w = 180f, members = listOf("1", "2"))

        val engine = engine(first, second)
        var nanos = 1_000_000L
        engine.tick(nanos)

        // Activity -> Stats Category: both rows fly toward cat:1.
        engine.show(StageLayout(listOf(cat), emptyList(), 800f), "stats:category", 0f, 0f, 800f, false)
        repeat(6) {
            nanos += 16_000_000L
            engine.tick(nanos)
        }

        // Switch to Paid with mid-flight: only one representative entry gathers into pay:1; the other fades out quickly.
        engine.show(StageLayout(listOf(pay), emptyList(), 800f), "stats:paid", 0f, 0f, 800f, false)
        assertEquals(MoveKind.Gather, engine[first.key]?.leaving)
        assertEquals(MoveKind.Fade, engine[second.key]?.leaving)

        // After ~0.16s the orphaned piece is gone while the active gathering piece is still flying.
        repeat(10) {
            nanos += 16_000_000L
            engine.tick(nanos)
        }
        assertNull(engine[second.key])
        assertNotEquals(null, engine[first.key])
    }
}
