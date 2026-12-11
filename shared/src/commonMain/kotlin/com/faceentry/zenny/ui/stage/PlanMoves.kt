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
            // Its purchases fly in from wherever they were on screen, and this appears once they land.
            spec.members.any { oldByKey[BlockKey.Entry(it)]?.rect?.onScreen() == true || oldGroupOf[it]?.rect?.onScreen() == true } ->
                BlockMove(spec, MoveKind.Fade, spec.rect, spec.rect)
            else -> BlockMove(spec, MoveKind.Grow, spec.rect.middle(), spec.rect)
        }
    }

    // One group to another, such as categories to payment methods: one piece for each pair that shares purchases, as
    // big as what they share. It leaves as its slice of the old bar and lands as its slice of the new one, so the new
    // bar is only whole once all its pieces are in; a whole copy would stand in a row both bars share, looking done.
    val shares = linkedMapOf<Pair<BlockKey, BlockKey>, Share>()
    for (target in new) {
        if (target.key in oldByKey) continue
        target.members.forEachIndexed { index, id ->
            val entry = BlockKey.Entry(id)
            val source = oldGroupOf[id] ?: return@forEachIndexed
            if (newGroupOf[id] !== target || entry in oldByKey || entry in newByKey || source.key in newByKey) return@forEachIndexed
            shares.getOrPut(source.key to target.key) { Share(source, target, entry) }.weight += target.weightOf(index)
        }
    }
    // Slices of an old bar go in the order of the new bars, and the other way round, so each reads top first.
    val leftOf = mutableMapOf<BlockKey, Float>()
    shares.values.forEach { share ->
        val total = share.source.totalWeight()
        val start = leftOf[share.source.key] ?: 0f
        share.from = share.source.slice(start / total, share.weight / total)
        leftOf[share.source.key] = start + share.weight
    }
    val oldOrder = before.withIndex().associate { it.value.key to it.index }
    val filled = mutableMapOf<BlockKey, Float>()
    shares.values.sortedBy { oldOrder[it.source.key] }.forEach { share ->
        val total = share.target.totalWeight()
        val start = filled[share.target.key] ?: 0f
        share.to = share.target.slice(start / total, share.weight / total)
        filled[share.target.key] = start + share.weight
    }
    val groupGathers = shares.values.map { share ->
        val piece = share.source.copy(key = share.entry, rect = share.from, icon = null, label = null, amount = null, members = emptyList(), weights = emptyList())
        BlockMove(piece, MoveKind.Gather, share.from, share.to, share.target)
    }
    val gatheredFrom = shares.values.filter { it.source.rect.onScreen() }.mapTo(mutableSetOf()) { it.source.key }

    for (spec in before) {
        if (spec.key in newByKey) continue
        val target = (spec.key as? BlockKey.Entry)?.let { newGroupOf[it.id] }
        when {
            target != null -> moves += BlockMove(spec, MoveKind.Gather, spec.rect, target.rect, target)
            // A plain group bar whose pieces are already flying out doesn't leave a fading ghost behind.
            spec.key is BlockKey.Group && spec.label == null && spec.icon == null && spec.key in gatheredFrom -> Unit
            spec.key is BlockKey.Group -> moves += BlockMove(spec, MoveKind.Fade, spec.rect, spec.rect)
            else -> moves += BlockMove(spec, MoveKind.Shrink, spec.rect, spec.rect.middle())
        }
    }
    moves += groupGathers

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

/** What one old group gives a new one: the piece that carries it, and where it leaves from and lands. */
private class Share(val source: BlockSpec, val target: BlockSpec, val entry: BlockKey) {
    var weight = 0f
    var from = source.rect
    var to = target.rect
}

private fun BlockSpec.weightOf(index: Int): Float = weights.getOrNull(index)?.toFloat() ?: 1f

private fun BlockSpec.totalWeight(): Float = members.indices.sumOf { weightOf(it).toDouble() }.toFloat()

/**
 * The part of a bar from [start] for [part], both shares of the whole, along its length: from the left of a wide bar,
 * up from the bottom of a tall one. Tiles aren't cut.
 */
private fun BlockSpec.slice(start: Float, part: Float): BlockRect {
    if (look != BlockLook.Solid && look != BlockLook.Rest) return rect
    return with(rect) { if (w >= h) copy(x = x + w * start, w = w * part) else copy(y = y + h * (1 - start - part), h = h * part) }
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
