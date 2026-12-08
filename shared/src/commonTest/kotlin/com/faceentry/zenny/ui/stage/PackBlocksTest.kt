package com.faceentry.zenny.ui.stage

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PackBlocksTest {
    private fun key(id: Int): BlockKey = BlockKey.Group("cat:$id")

    private fun block(id: Int, rect: BlockRect, rowWidth: Float? = null, touch: BlockRect? = null) =
        BlockSpec(key(id), rect, BlockLook.Solid, spoken = "$id", rowWidth = rowWidth, touch = touch)

    @Test
    fun `areas match amounts`() {
        val amounts = listOf(4000L, 2000L, 1000L, 1000L).mapIndexed { i, yen -> key(i) to yen }

        val packed = packBlocks(amounts, 0f, 0f, 350f, 200f, gap = 0f)

        amounts.forEach { (key, yen) ->
            val rect = packed.getValue(key)
            assertTrue(abs(rect.w * rect.h - yen * 70000f / 8000f) < 0.5f, "$key: $rect")
        }
    }

    @Test
    fun `blocks never overlap or leave the box`() {
        val random = Random(1)
        val rects = packBlocks(List(40) { key(it) to random.nextLong(100, 20_000) }, 10f, 20f, 350f, 200f).values.toList()

        assertEquals(40, rects.size)
        rects.forEach {
            assertTrue(it.x >= 9.99f && it.y >= 19.99f && it.x + it.w <= 360.01f && it.y + it.h <= 220.01f, "outside: $it")
            assertTrue(it.w > 0 && it.h > 0, "empty: $it")
        }
        for (a in rects.indices) for (b in a + 1 until rects.size) {
            val (p, q) = rects[a] to rects[b]
            val apart = p.x + p.w <= q.x + 0.01f || q.x + q.w <= p.x + 0.01f || p.y + p.h <= q.y + 0.01f || q.y + q.h <= p.y + 0.01f
            assertTrue(apart, "$p overlaps $q")
        }
    }

    @Test
    fun `nothing to pack gives nothing`() {
        assertTrue(packBlocks(emptyList(), 0f, 0f, 350f, 200f).isEmpty())
        assertTrue(packBlocks(listOf(key(1) to 0L, key(2) to 0L), 0f, 0f, 350f, 200f).isEmpty())
    }

    @Test
    fun `a tiny block beside a big one can be tapped`() {
        val blocks = listOf(
            block(1, BlockRect(0f, 0f, 300f, 200f, 14f)),
            block(2, BlockRect(304f, 100f, 6f, 6f, 1f))
        )

        assertEquals(key(2), blockAt(blocks, 318f, 103f)?.key)
        // Inside the big one, but a finger can't be more exact than this.
        assertEquals(key(2), blockAt(blocks, 296f, 103f)?.key)
        assertEquals(key(1), blockAt(blocks, 100f, 100f)?.key)
    }

    @Test
    fun `the whole row is tappable`() {
        val row = block(1, BlockRect(0f, 10f, 40f, 40f, 12f), rowWidth = 350f)

        assertEquals(key(1), blockAt(listOf(row), 300f, 30f)?.key)
        assertEquals(null, blockAt(listOf(row), 300f, 75f))
    }

    @Test
    fun `a short bar is hit anywhere in its column`() {
        val tall = block(1, BlockRect(1f, 0f, 9f, 110f, 3f), touch = BlockRect(0f, 0f, 11f, 110f, 0f))
        val short = block(2, BlockRect(12f, 106f, 9f, 4f, 3f), touch = BlockRect(11f, 0f, 11f, 110f, 0f))

        assertEquals(key(2), blockAt(listOf(tall, short), 16f, 20f)?.key)
        assertEquals(key(1), blockAt(listOf(tall, short), 5f, 108f)?.key)
    }
}
