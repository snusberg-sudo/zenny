package com.faceentry.zenny.ui.stage

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private const val MIN_TOUCH = 44f
private const val ROW_HEIGHT = 60f
private const val MAX_CORNER = 14f

/** The thinnest a block gets once the gap is taken off. */
private const val SLIVER = 1f

/**
 * Fills the box with one block per amount, biggest first, each with an area proportional to its amount
 * (a squarified treemap). [gap] is taken evenly from the blocks, not from the edges of the box.
 */
fun packBlocks(
    amounts: List<Pair<BlockKey, Long>>,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    gap: Float = 4f
): Map<BlockKey, BlockRect> {
    val queue = amounts.filter { it.second > 0 }.sortedByDescending { it.second }
    if (queue.isEmpty() || w <= 0f || h <= 0f) return emptyMap()

    val half = gap / 2
    var left = (x - half).toDouble()
    var top = (y - half).toDouble()
    var width = (w + gap).toDouble()
    var height = (h + gap).toDouble()
    val scale = width * height / queue.sumOf { it.second }

    fun worstRatio(row: List<Double>, side: Double): Double {
        val sum = row.sum()
        return max(side * side * row.first() / (sum * sum), sum * sum / (side * side * row.last()))
    }

    val packed = mutableMapOf<BlockKey, BlockRect>()
    var next = 0
    while (next < queue.size) {
        val side = min(width, height)
        val row = mutableListOf(queue[next].second * scale)
        var end = next + 1
        while (end < queue.size) {
            val longer = row + queue[end].second * scale
            if (worstRatio(longer, side) > worstRatio(row, side)) break
            row += longer.last()
            end++
        }

        val thickness = row.sum() / side
        var offset = 0.0
        row.forEachIndexed { i, area ->
            val length = area / thickness
            val cell = if (width <= height) Cell(left + offset, top, length, thickness) else Cell(left, top + offset, thickness, length)
            packed[queue[next + i].first] = cell.inset(half, x, y, w, h)
            offset += length
        }
        if (width <= height) {
            top += thickness
            height -= thickness
        } else {
            left += thickness
            width -= thickness
        }
        next = end
    }
    return packed
}

private class Cell(val x: Double, val y: Double, val w: Double, val h: Double) {
    /** A block too thin for the gap keeps a sliver, held inside the box. */
    fun inset(half: Float, boxX: Float, boxY: Float, boxW: Float, boxH: Float): BlockRect {
        val width = (w.toFloat() - half * 2).coerceAtLeast(SLIVER)
        val height = (h.toFloat() - half * 2).coerceAtLeast(SLIVER)
        return BlockRect(
            x = ((x + w / 2).toFloat() - width / 2).coerceIn(boxX, max(boxX, boxX + boxW - width)),
            y = ((y + h / 2).toFloat() - height / 2).coerceIn(boxY, max(boxY, boxY + boxH - height)),
            w = width,
            h = height,
            r = min(MAX_CORNER, min(width, height) / 4)
        )
    }
}

/**
 * The block a tap at ([x], [y]) means. Every block is at least 44dp to a finger, so a tiny one beside a big
 * one wins near its edge; between two small ones it's the nearer.
 */
fun blockAt(blocks: List<BlockSpec>, x: Float, y: Float): BlockSpec? {
    var best: BlockSpec? = null
    var bestScore = Float.MAX_VALUE
    for (block in blocks) {
        val rect = block.rect
        if (!block.touchArea().contains(x, y)) continue

        val exact = block.touch != null || block.rowWidth != null
        val small = rect.w < MIN_TOUCH || rect.h < MIN_TOUCH
        val score = if (exact) 0f else if (small) rect.distanceTo(x, y) else BIG
        if (score < bestScore || score == bestScore && rect.area < (best?.rect?.area ?: Float.MAX_VALUE)) {
            best = block
            bestScore = score
        }
    }
    return best
}

/** Where a finger or a screen reader finds the block. */
internal fun BlockSpec.touchArea(): BlockRect =
    touch ?: rowWidth?.let { BlockRect(rect.x, rect.y + rect.h / 2 - ROW_HEIGHT / 2, it, ROW_HEIGHT, 0f) } ?: rect.atLeast(MIN_TOUCH)

/** Behind every small block, whose score is a distance of at most half a touch target. */
private const val BIG = 1000f

private fun BlockRect.atLeast(size: Float): BlockRect {
    val width = max(w, size)
    val height = max(h, size)
    return BlockRect(x + w / 2 - width / 2, y + h / 2 - height / 2, width, height, 0f)
}

private fun BlockRect.distanceTo(px: Float, py: Float): Float {
    val dx = max(0f, max(x - px, px - (x + w)))
    val dy = max(0f, max(y - py, py - (y + h)))
    return hypot(dx, dy)
}
