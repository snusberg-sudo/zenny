package com.faceentry.zenny.ui.stage

import kotlin.math.max

enum class MoveKind {
    /** In both layouts. */
    Travel,

    /** A purchase coming out of its group. */
    Split,

    /** New, and from nowhere. */
    Grow,

    /** A purchase going into its group; gone once it arrives. */
    Gather,

    /** Removed, and going nowhere. */
    Shrink,

    /** Appears or disappears in place. */
    Fade
}

/**
 * [from] and [to] are in the new layout's content, whatever either was scrolled to. [group] is what a
 * [MoveKind.Split] block comes out of, or a [MoveKind.Gather] one goes into.
 */
data class BlockMove(val spec: BlockSpec, val kind: MoveKind, val from: BlockRect, val to: BlockRect, val group: BlockSpec? = null)

/**
 * How to get from one layout to the next. Only blocks that start or end on screen are listed; any other block
 * of the new layout is simply in its place. At most [limit] blocks move and the rest fade: those that stay go
 * first, then those that end on screen, then the largest.
 */
fun planMoves(
    old: List<BlockSpec>,
    new: List<BlockSpec>,
    oldScroll: Float,
    newScroll: Float,
    viewport: Float,
    limit: Int = 60
): List<BlockMove> {
    val shift = newScroll - oldScroll
    fun BlockRect.onScreen() = y + h > newScroll && y < newScroll + viewport

    val before = old.map { if (shift == 0f) it else it.copy(rect = it.rect.copy(y = it.rect.y + shift)) }
    val oldByKey = before.associateBy { it.key }
    val newByKey = new.associateBy { it.key }
    val oldGroupOf = before.groupByMember { it.rect.onScreen() }
    val newGroupOf = new.groupByMember { it.rect.onScreen() }

    val moves = mutableListOf<BlockMove>()

    for (spec in new) {
        val was = oldByKey[spec.key]
        val source = (spec.key as? BlockKey.Entry)?.let { oldGroupOf[it.id] }
        moves += when {
            was != null -> BlockMove(spec, MoveKind.Travel, was.rect, spec.rect)
            source != null -> BlockMove(spec, MoveKind.Split, source.rect, spec.rect, source)
            // Its purchases fly in from wherever they were, and this appears over them.
            spec.members.any { BlockKey.Entry(it) in oldByKey || it in oldGroupOf } -> BlockMove(spec, MoveKind.Fade, spec.rect, spec.rect)
            else -> BlockMove(spec, MoveKind.Grow, spec.rect.middle(), spec.rect)
        }
    }

    for (spec in before) {
        if (spec.key in newByKey) continue
        val target = (spec.key as? BlockKey.Entry)?.let { newGroupOf[it.id] }
        moves += when {
            target != null -> BlockMove(spec, MoveKind.Gather, spec.rect, target.rect, target)
            spec.key is BlockKey.Group -> BlockMove(spec, MoveKind.Fade, spec.rect, spec.rect)
            else -> BlockMove(spec, MoveKind.Shrink, spec.rect, spec.rect.middle())
        }
    }

    // One group to another, such as categories to days: one piece for each pair that shares a purchase.
    val pairs = mutableSetOf<Pair<BlockKey, BlockKey>>()
    for (target in new) {
        if (target.key in oldByKey) continue
        for (id in target.members) {
            val entry = BlockKey.Entry(id)
            val source = oldGroupOf[id] ?: continue
            if (newGroupOf[id] !== target || entry in oldByKey || entry in newByKey || source.key in newByKey) continue
            if (!pairs.add(source.key to target.key)) continue
            val piece = target.copy(key = entry, icon = null, label = null, amount = null, members = emptyList())
            moves += BlockMove(piece, MoveKind.Gather, source.rect, target.rect, target)
        }
    }

    // A group on screen can hold a whole month. Its purchases far down the list would cross the screen as big slabs,
    // so only rows that can be seen fly; the others are already in their place, or just gone.
    fun BlockMove.isSeen() = when (kind) {
        MoveKind.Split -> to.onScreen()
        MoveKind.Gather -> from.onScreen()
        else -> from.onScreen() || to.onScreen()
    }

    val (fading, moving) = moves.filter { it.isSeen() }.partition { it.kind == MoveKind.Fade }
    if (moving.size <= limit) return moving + fading

    val ranked = moving.sortedWith(
        compareByDescending<BlockMove> { it.kind == MoveKind.Travel }
            .thenByDescending { it.to.onScreen() }
            .thenByDescending { max(it.from.area, it.to.area) }
    )
    val rest = ranked.drop(limit).mapNotNull { move ->
        val place = when (move.spec.key) {
            in newByKey -> move.to
            in oldByKey -> move.from
            // A piece between two groups isn't a block of its own.
            else -> return@mapNotNull null
        }
        BlockMove(move.spec, MoveKind.Fade, place, place).takeIf { place.onScreen() }
    }
    return ranked.take(limit) + rest + fading
}

/** For each transaction, the group that holds it; one on screen if there is a choice. */
private fun List<BlockSpec>.groupByMember(onScreen: (BlockSpec) -> Boolean): Map<String, BlockSpec> {
    val groups = mutableMapOf<String, BlockSpec>()
    for (spec in this) {
        val visible = spec.members.isNotEmpty() && onScreen(spec)
        for (id in spec.members) {
            val held = groups[id]
            if (held == null || visible && !onScreen(held)) groups[id] = spec
        }
    }
    return groups
}
