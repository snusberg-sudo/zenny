package com.faceentry.zenny.ui.stage

import androidx.compose.runtime.Immutable
import com.faceentry.zenny.ui.figure.FigureKind

/** What a block stands for. The same key in two layouts is the same block, so it travels between them. */
sealed interface BlockKey {
    /** One transaction. */
    data class Entry(val id: String) : BlockKey

    /** "cat:3", "pay:2", "day:2026-12-08", "month:2026-12", "bills", "due:<ruleId>:<date>", "set:<page>". */
    data class Group(val id: String) : BlockKey
}

/** In dp, from the top left of the stage's content. [r] is the corner radius. */
@Immutable
data class BlockRect(val x: Float, val y: Float, val w: Float, val h: Float, val r: Float) {
    val area: Float get() = w * h

    fun contains(px: Float, py: Float): Boolean = px >= x && px <= x + w && py >= y && py <= y + h

    /** Nothing, in its own middle: where a new block grows from and a removed one shrinks to. */
    fun middle(): BlockRect = BlockRect(x + w / 2, y + h / 2, 0f, 0f, 0f)
}

enum class BlockLook {
    /** A quiet icon tile at the start of a row. */
    Tile,

    /** A tile with only an outline: a bill not paid yet. */
    Outline,

    /** Filled, between ink and old by [BlockSpec.shade]. */
    Solid,

    /** A bar that isn't the chosen one. */
    Rest
}

@Immutable
data class BlockSpec(
    val key: BlockKey,
    val rect: BlockRect,
    val look: BlockLook,
    /** [BlockLook.Solid] only: 0 is ink, 1 is old. */
    val shade: Float = 0f,
    /** A `categoryIcon` name. */
    val icon: String? = null,
    val label: String? = null,
    val amount: String? = null,
    /** What a screen reader says. */
    val spoken: String,
    /** The transactions a group stands for; they fly out of it and back into it. */
    val members: List<String> = emptyList(),
    /** What each of [members] counts for, in the same order: a piece between two groups is as big as its share. Empty counts each the same. */
    val weights: List<Long> = emptyList(),
    /** Set for rows: the whole row is the touch target. */
    val rowWidth: Float? = null,
    /** An exact touch area, for bars too thin to hit. */
    val touch: BlockRect? = null
)

enum class LabelStyle {
    Row, Heading, Quiet, Rule, Centered,

    /** A line figure, [w] wide; the stage composes it rather than drawing it. */
    Figure
}

/** Words on the stage, or a figure. They never move between places; they blur out and in. */
@Immutable
data class LabelSpec(
    val id: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val text: String = "",
    val sub: String? = null,
    val amount: String? = null,
    val style: LabelStyle = LabelStyle.Row,
    /** The row tile these words belong to. They follow it when rows shift within a scene. */
    val rides: BlockKey? = null,
    /** Set only with [LabelStyle.Figure]. */
    val figure: FigureKind? = null
)

@Immutable
data class StageLayout(val blocks: List<BlockSpec>, val labels: List<LabelSpec>, val height: Float)
