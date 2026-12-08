package com.faceentry.zenny.ui.stage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlanMovesTest {
    private val groupRect = BlockRect(0f, 0f, 200f, 100f, 14f)

    private fun entry(id: String, y: Float = 10f, size: Float = 40f) =
        BlockSpec(BlockKey.Entry(id), BlockRect(0f, y, size, size, 12f), BlockLook.Tile, spoken = id)

    private fun group(id: String, rect: BlockRect = groupRect, members: List<String> = listOf("a", "b")) =
        BlockSpec(BlockKey.Group(id), rect, BlockLook.Solid, spoken = id, members = members)

    private fun plan(old: List<BlockSpec>, new: List<BlockSpec>, oldScroll: Float = 0f, newScroll: Float = 0f) =
        planMoves(old, new, oldScroll, newScroll, viewport = 600f)

    private fun List<BlockMove>.of(spec: BlockSpec) = single { it.spec.key == spec.key }

    @Test
    fun `a category splits into its purchases`() {
        val category = group("cat:1")
        val (a, b) = entry("a", y = 10f) to entry("b", y = 70f)

        val moves = plan(listOf(category), listOf(a, b))

        listOf(a, b).forEach {
            assertEquals(BlockMove(it, MoveKind.Split, groupRect, it.rect, category), moves.of(it))
        }
        assertEquals(MoveKind.Fade, moves.of(category).kind)
    }

    @Test
    fun `purchases gather into their day`() {
        val day = group("day:2026-12-08")
        val (a, b) = entry("a", y = 10f) to entry("b", y = 70f)

        val moves = plan(listOf(a, b), listOf(day))

        listOf(a, b).forEach {
            assertEquals(BlockMove(it, MoveKind.Gather, it.rect, groupRect, day), moves.of(it))
        }
        assertEquals(MoveKind.Fade, moves.of(day).kind)
    }

    @Test
    fun `a category spreads over the days its purchases fall on`() {
        val category = group("cat:1")
        val first = group("day:1", BlockRect(0f, 0f, 9f, 50f, 3f), listOf("a"))
        val second = group("day:2", BlockRect(20f, 0f, 9f, 80f, 3f), listOf("b"))

        val pieces = plan(listOf(category), listOf(first, second)).filter { it.kind == MoveKind.Gather }

        assertEquals(listOf(groupRect to first.rect, groupRect to second.rect), pieces.map { it.from to it.to })
        assertEquals(2, pieces.map { it.spec.key }.toSet().size)
    }

    @Test
    fun `a block in both layouts travels`() {
        val before = entry("a", y = 10f)
        val after = entry("a", y = 300f)

        assertEquals(listOf(BlockMove(after, MoveKind.Travel, before.rect, after.rect)), plan(listOf(before), listOf(after)))
    }

    @Test
    fun `something new grows from its own middle`() {
        val a = entry("a", y = 10f)
        val middle = BlockRect(20f, 30f, 0f, 0f, 0f)

        assertEquals(listOf(BlockMove(a, MoveKind.Grow, middle, a.rect)), plan(emptyList(), listOf(a)))
        assertEquals(listOf(BlockMove(a, MoveKind.Shrink, a.rect, middle)), plan(listOf(a), emptyList()))
    }

    @Test
    fun `off screen blocks do not move`() {
        assertTrue(plan(listOf(entry("a", y = 900f)), listOf(entry("a", y = 1500f))).isEmpty())
        assertTrue(plan(emptyList(), listOf(entry("b", y = 900f))).isEmpty())
    }

    @Test
    fun `at most sixty blocks move`() {
        val new = List(200) { entry("$it", y = 0f, size = 1f + it) }

        val moves = plan(emptyList(), new)

        val (fading, moving) = moves.partition { it.kind == MoveKind.Fade }
        assertEquals((140..199).map { "$it" }.toSet(), moving.map { it.spec.spoken }.toSet())
        assertEquals(140, fading.size)
    }

    @Test
    fun `only purchases on screen fly between a list and their group`() {
        val all = List(150) { entry("$it", y = it * 60f) }
        val category = group("cat:1", members = all.map { it.spoken })
        val visible = (0..9).map { "$it" }

        assertEquals(visible, plan(listOf(category), all).filter { it.kind == MoveKind.Split }.map { it.spec.spoken })
        assertEquals(visible, plan(all, listOf(category)).filter { it.kind == MoveKind.Gather }.map { it.spec.spoken })
    }

    @Test
    fun `scrolling does not cause a jump`() {
        val move = plan(listOf(entry("a", y = 520f)), listOf(entry("a", y = 100f)), oldScroll = 500f).single()

        assertEquals(20f, move.from.y)
        assertEquals(100f, move.to.y)
    }
}
