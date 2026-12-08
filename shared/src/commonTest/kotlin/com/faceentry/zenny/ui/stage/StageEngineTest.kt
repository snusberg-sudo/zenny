package com.faceentry.zenny.ui.stage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class StageEngineTest {
    private val button = BlockRect(0f, 600f, 350f, 54f, 16f)

    private fun row(id: String, y: Float) =
        BlockSpec(BlockKey.Entry(id), BlockRect(0f, y, 40f, 40f, 12f), BlockLook.Tile, spoken = id)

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
}
