package com.faceentry.zenny.ui.stage

import androidx.compose.ui.graphics.Color
import kotlin.math.max

/** One block on screen, whether it is staying, arriving or leaving. */
internal class Actor(val key: BlockKey, var spec: BlockSpec) {
    /** What it looked like before, whose icon or words fade out. */
    var was: BlockSpec? = null
    var changedAt = -1f

    /** The colour it had when it last changed; null when it needn't blend. */
    var fillFrom: Color? = null
    var outlineFrom = 0f

    /** As last drawn, so an interrupted change goes on from there. */
    var fillNow: Color? = null
    var outlineNow = 0f

    var alphaFrom = 1f
    var alphaTo = 1f
    var alphaAt = -1f
    var alphaTime = 0f

    /** Set on a block that isn't in the layout any more. */
    var leaving: MoveKind? = null

    fun alpha(clock: Float): Float = blend(alphaFrom, alphaTo, (clock - alphaAt) / alphaTime)

    /** 0 to 1 while one look turns into the next: mostly early, so the colour has turned before the block lands. */
    fun change(clock: Float): Float {
        val t = ((clock - changedAt) / LOOK_TIME).coerceIn(0f, 1f)
        val left = 1f - t
        return 1f - left * left * left
    }

    /** How much of [was]'s icon or words still shows: they fade as slowly as any other words. */
    fun oldContents(clock: Float): Float =
        if (was == null || changedAt < 0f) 0f else (1f - (clock - changedAt) / WORDS_OUT).coerceIn(0f, 1f)

    /** How much of its own icon or words shows: they come once the block is nearly there. */
    fun newContents(clock: Float): Float =
        if (changedAt < 0f) 1f else ((clock - changedAt - 0.16f) / 0.3f).coerceIn(0f, 1f)

    companion object {
        const val LOOK_TIME = 0.22f
        const val WORDS_OUT = 0.18f
    }
}

/** Words that arrive or leave together, blurring. */
internal class LabelGroup(
    val labels: List<LabelSpec>,
    /** Added to every label: old words keep their place on screen when the new scene starts at the top. */
    val shift: Float,
    /** Where the top of the screen was, in the content. */
    val top: Float,
    val startedAt: Float,
    val alphaFrom: Float,
    val arriving: Boolean
) {
    private fun progress(clock: Float) =
        if (arriving) ((clock - startedAt - WAIT) / ARRIVE).coerceIn(0f, 1f) else ((clock - startedAt) / LEAVE).coerceIn(0f, 1f)

    fun alpha(clock: Float): Float {
        val t = progress(clock)
        return if (arriving) blend(alphaFrom, 1f, 1 - (1 - t) * (1 - t)) else alphaFrom * (1 - t)
    }

    /**
     * In dp. Steps rather than slides: each new radius makes the phone blur again, and the fade hides the steps.
     * Arriving words start sharper than leaving ones end, so something always reads while a tab changes.
     */
    fun blur(clock: Float): Float {
        val t = progress(clock)
        if (arriving) return when {
            t < 0.3f -> 4f
            t < 0.6f -> 2f
            else -> 0f
        }
        val sharpness = 1 - t
        return when {
            sharpness < 0.3f -> 6f
            sharpness < 0.55f -> 4f
            sharpness < 0.8f -> 2f
            else -> 0f
        }
    }

    fun isDone(clock: Float): Boolean = progress(clock) >= 1f

    val endsAt: Float get() = startedAt + if (arriving) WAIT + ARRIVE else LEAVE

    private companion object {
        /** New words start as the old ones start to go. */
        const val WAIT = 0f
        const val ARRIVE = 0.36f
        const val LEAVE = 0.18f
    }
}

/**
 * Everything that moves on the stage. Plain state, changed by [show] when a new layout arrives and by [tick]
 * once per frame; nothing here recomposes.
 */
internal class StageEngine {
    val springs = Springs()
    var layout: StageLayout? = null
        private set

    /** Seconds of animation so far. It stands still when nothing moves. */
    var clock = 0f
        private set

    /** In drawing order. */
    var actors: List<Actor> = emptyList()
        private set
    private val byKey = mutableMapOf<BlockKey, Actor>()

    var staying: List<LabelSpec> = emptyList()
        private set
    var arriving: LabelGroup? = null
        private set
    var departing: LabelGroup? = null
        private set

    /** Goes up with every new layout. */
    var generation = 0
        private set

    /** Where the next new row comes from, such as the button that saved it. Used once. */
    var growFrom: BlockRect? = null
    var buttonFill: Color? = null

    /** Set to have the next layout's blocks all come out of one place, or the current ones all go into it. Used once. */
    var burstFrom: BlockRect? = null
    var gatherInto: BlockRect? = null

    private var scene: Any? = null
    private var busyUntil = 0f
    private var lastFrame = 0L

    operator fun get(key: BlockKey): Actor? = byKey[key]

    /** [oldScroll] and [newScroll] are how far down the screen was and will be, [viewport] its height; all dp. */
    fun show(next: StageLayout, sceneKey: Any, oldScroll: Float, newScroll: Float, viewport: Float, reducedMotion: Boolean) {
        val previous = layout
        if (next === previous && sceneKey == scene) return
        val sameScene = sceneKey == scene
        val shift = newScroll - oldScroll
        layout = next
        scene = sceneKey
        generation++

        val burst = burstFrom.also { burstFrom = null }
        val gather = gatherInto.also { gatherInto = null }
        if (reducedMotion) {
            settle(next)
            return
        }
        springs.shift(shift)
        if (burst != null) burst(next.blocks, burst, newScroll, viewport)
        else if (gather != null) gather(gather, newScroll, viewport)
        else moveBlocks(previous?.blocks.orEmpty(), next.blocks, oldScroll, newScroll, viewport)
        changeWords(next.labels, sameScene, shift, newScroll, viewport)
    }

    private fun settle(next: StageLayout) {
        byKey.keys.toList().forEach(::drop)
        next.blocks.forEach(::put)
        staying = next.labels
        arriving = null
        departing = null
        sortActors()
    }

    private fun moveBlocks(old: List<BlockSpec>, new: List<BlockSpec>, oldScroll: Float, newScroll: Float, viewport: Float) {
        val moves = planMoves(old, new, oldScroll, newScroll, viewport).associateBy { it.spec.key }
        val newKeys = new.mapTo(mutableSetOf()) { it.key }
        val made = growFrom?.let { moves.values.filter { it.kind == MoveKind.Grow && it.spec.key is BlockKey.Entry } }.orEmpty()

        // Where a group is right now, which mid-flight isn't where its layout had it.
        val groupsNow = moves.values.mapNotNull { it.group?.key }.associateWith { springs[it] }
        val fillsNow = groupsNow.keys.associateWith { byKey[it]?.fillNow }
        val gatheringInto = moves.values.mapNotNullTo(mutableSetOf()) { move ->
            move.group?.key?.takeIf { move.kind == MoveKind.Gather }
        }

        splitOut.clear()
        for (spec in new) {
            val move = moves[spec.key]
            if (move == null) put(spec)
            else arrive(move, newScroll, groupsNow[move.group?.key], fillsNow[move.group?.key], spec.key in gatheringInto)
        }
        // The last purchase out of each group is drawn over the others, all starting where the group was.
        splitOut.values.forEach { (actor, group) -> actor.was = group }
        made.singleOrNull()?.let { move ->
            springs.place(move.spec.key, growFrom!!)
            springs.aim(move.spec.key, move.to, BLOCK_RESPONSE, BLOCK_DAMPING, sizeBoost = TILE_SIZE_BOOST)
            byKey[move.spec.key]?.let { it.fillFrom = buttonFill; it.changedAt = clock }
        }
        if (made.isNotEmpty()) growFrom = null
        for (move in moves.values) {
            if (move.spec.key !in newKeys) leave(move)
        }
        for (key in byKey.keys.toList()) {
            if (key in newKeys || key in moves) continue
            val actor = byKey[key] ?: continue
            when (actor.leaving) {
                null -> drop(key)
                // A piece still gathering toward a superseded scene fades out instead of landing at the old spot.
                MoveKind.Gather -> {
                    val current = actor.alpha(clock)
                    if (current <= 0f) drop(key)
                    else {
                        actor.leaving = MoveKind.Fade
                        fade(actor, from = current, to = 0f, wait = 0f, time = ORPHAN_FADE)
                    }
                }
                else -> Unit
            }
        }
        sortActors()
    }

    private fun burst(blocks: List<BlockSpec>, from: BlockRect, scroll: Float, viewport: Float) {
        byKey.keys.toList().forEach(::drop)
        blocks.forEach { spec ->
            put(spec)
            if (!spec.rect.isSeen(scroll, viewport)) return@forEach
            springs.place(spec.key, from)
            springs.aim(spec.key, spec.rect, BLOCK_RESPONSE, BLOCK_DAMPING)
            byKey[spec.key]?.let { it.fillFrom = buttonFill; it.changedAt = clock }
        }
        busyFor(CONTENT_TIME)
        sortActors()
    }

    private fun gather(into: BlockRect, scroll: Float, viewport: Float) {
        byKey.values.toList().forEach { actor ->
            if (springs[actor.key]?.isSeen(scroll, viewport) != true) {
                drop(actor.key)
                return@forEach
            }
            actor.leaving = MoveKind.Gather
            change(actor, actor.spec.copy(look = BlockLook.Solid, shade = 0f, icon = null, label = null, amount = null))
            springs.aim(actor.key, into, response = 0.42f, damping = 0.9f)
        }
        sortActors()
    }

    private fun BlockRect.isSeen(scroll: Float, viewport: Float) = y + h > scroll && y < scroll + viewport

    private fun put(spec: BlockSpec) {
        byKey[spec.key] = Actor(spec.key, spec)
        springs.place(spec.key, spec.rect)
    }

    private fun drop(key: BlockKey) {
        byKey.remove(key)
        springs.remove(key)
    }

    /** Per group splitting now, the last purchase to come out of it and the group itself. */
    private val splitOut = mutableMapOf<BlockKey, Pair<Actor, BlockSpec>>()

    private fun arrive(move: BlockMove, newScroll: Float, groupNow: BlockRect?, groupFill: Color?, receivingGather: Boolean) {
        val spec = move.spec
        var actor = byKey[spec.key]
        if (actor == null) {
            actor = Actor(spec.key, spec)
            byKey[spec.key] = actor
            springs.place(spec.key, if (move.kind == MoveKind.Split) groupNow ?: move.from else move.from)
            when (move.kind) {
                MoveKind.Split -> {
                    actor.fillFrom = groupFill
                    actor.changedAt = clock
                    // The group itself goes at once; one of its purchases carries its words away, fading.
                    move.group?.let { splitOut[it.key] = actor to it }
                }
                // Wait for gathering purchases to land before revealing the target block over them.
                MoveKind.Fade -> if (receivingGather) {
                    fade(actor, from = 0f, to = 1f, wait = GATHER_WAIT, time = GATHER_FADE)
                } else {
                    fade(actor, from = 0f, to = 1f, wait = 0.12f, time = 0.2f)
                }
                else -> actor.changedAt = clock
            }
        } else if (move.kind == MoveKind.Fade && receivingGather) {
            actor.spec = spec
            actor.was = null
            actor.leaving = null
            springs.place(spec.key, move.to)
            fade(actor, from = 0f, to = 1f, wait = GATHER_WAIT, time = GATHER_FADE)
        } else {
            if (actor.leaving != null || !actor.spec.looksLike(spec)) change(actor, spec)
            actor.spec = spec
            actor.leaving = null
            if (actor.alphaTo < 1f || clock < actor.alphaAt) fade(actor, from = actor.alpha(clock), to = 1f, wait = 0f, time = 0.16f)
        }

        val tile = spec.look == BlockLook.Tile || spec.look == BlockLook.Outline
        springs.aim(
            key = spec.key,
            to = move.to,
            response = BLOCK_RESPONSE,
            damping = BLOCK_DAMPING,
            // Rows set off one after another, top first.
            delaySeconds = if (tile) ((move.to.y - newScroll) / ROW_HEIGHT * 0.009f).coerceIn(0f, 0.11f) else 0f,
            sizeBoost = if (tile) TILE_SIZE_BOOST else 1f
        )
        busyFor(Actor.LOOK_TIME)
    }

    private fun leave(move: BlockMove) {
        val key = move.spec.key
        val group = move.group
        val actor = byKey[key] ?: Actor(key, move.spec).also {
            // A piece of one group on its way to another starts where that group is.
            byKey[key] = it
            springs.place(key, move.from)
        }
        actor.leaving = move.kind
        when (move.kind) {
            MoveKind.Gather -> {
                val into = group ?: move.spec
                change(actor, actor.spec.copy(look = into.look, shade = into.shade, icon = null, label = null, amount = null))
                if (actor.alphaTo < 1f || clock < actor.alphaAt) fade(actor, from = actor.alpha(clock), to = 1f, wait = 0f, time = ORPHAN_FADE)
                springs.aim(key, move.to, BLOCK_RESPONSE, BLOCK_DAMPING)
                busyFor(GATHER_TIME)
            }
            MoveKind.Shrink -> springs.aim(key, move.to, response = 0.32f, damping = 1f)
            else -> {
                val current = actor.alpha(clock)
                if (current <= 0f) drop(key)
                else fade(actor, from = current, to = 0f, wait = 0f, time = 0.16f)
            }
        }
    }

    private fun change(actor: Actor, to: BlockSpec) {
        actor.was = actor.spec
        actor.spec = to
        actor.fillFrom = actor.fillNow
        actor.outlineFrom = actor.outlineNow
        actor.changedAt = clock
        busyFor(CONTENT_TIME)
    }

    private fun fade(actor: Actor, from: Float, to: Float, wait: Float, time: Float) {
        actor.alphaFrom = from
        actor.alphaTo = to
        actor.alphaAt = clock + wait
        actor.alphaTime = time
        busyFor(wait + time)
    }

    private fun BlockSpec.looksLike(other: BlockSpec) =
        look == other.look && shade == other.shade && icon == other.icon && label == other.label && amount == other.amount

    /** Purchases on their way out go under the groups, rows go over them. */
    private fun sortActors() {
        actors = byKey.values.sortedBy {
            when {
                it.leaving == MoveKind.Gather || it.leaving == MoveKind.Shrink || (it.leaving == MoveKind.Fade && it.key is BlockKey.Entry) -> 0
                it.key is BlockKey.Group -> 1
                else -> 2
            }
        }
    }

    private fun changeWords(next: List<LabelSpec>, sameScene: Boolean, shift: Float, newScroll: Float, viewport: Float) {
        fun LabelSpec.onScreen(by: Float = 0f) = y + by > newScroll - LABEL_REACH && y + by < newScroll + viewport

        val shown = staying + arriving?.labels.orEmpty()
        val kept = if (sameScene) shown.associateBy { it.id } else emptyMap()
        // A row's words ride with its tile, so it may keep them when it moves; any other words must stay put.
        val (same, fresh) = next.partition { label -> kept[label.id]?.let { it == label || label.rides != null && it.sameWords(label) } == true }
        val sameIds = same.mapTo(mutableSetOf()) { it.id }
        val (seen, unseen) = fresh.partition { it.onScreen() }

        val gone = shown.filter { it.id !in sameIds && it.onScreen(shift) }
        departing = gone.takeIf { it.isNotEmpty() }?.let {
            LabelGroup(it, shift, newScroll, clock, alphaFrom = arriving?.alpha(clock) ?: 1f, arriving = false)
        }
        arriving = seen.takeIf { it.isNotEmpty() }?.let { LabelGroup(it, 0f, newScroll, clock, alphaFrom = 0f, arriving = true) }
        staying = same + unseen
        listOfNotNull(departing, arriving).forEach { busyFor(it.endsAt - clock) }
    }

    /** One frame. False once there is nothing left to animate. */
    fun tick(nanos: Long): Boolean {
        // After a rest the gap since the last frame says nothing about this one.
        val seconds = (nanos - lastFrame) / 1e9f
        val dt = if (lastFrame == 0L || seconds > RESTED) 0f else seconds.coerceAtMost(Springs.LONGEST_FRAME)
        lastFrame = nanos
        clock += dt

        val moving = springs.step(dt)
        var removed = false
        byKey.values.filter { it.leaving != null && isGone(it) }.forEach {
            drop(it.key)
            removed = true
        }
        if (removed) actors = actors.filter { byKey[it.key] === it }

        if (departing?.isDone(clock) == true) departing = null
        arriving?.takeIf { it.isDone(clock) }?.let {
            staying = staying + it.labels
            arriving = null
        }
        return moving || clock < busyUntil || arriving != null || departing != null
    }

    private fun isGone(actor: Actor): Boolean = when (actor.leaving) {
        // Keep the gathering block alive until the target block has finished fading in over it.
        MoveKind.Gather -> clock - actor.changedAt >= GATHER_TIME
        MoveKind.Fade -> actor.alpha(clock) <= 0f
        else -> !springs.isMoving(actor.key)
    }

    private fun busyFor(seconds: Float) {
        busyUntil = max(busyUntil, clock + seconds)
    }

    private companion object {
        const val BLOCK_RESPONSE = 0.5f
        const val BLOCK_DAMPING = 0.86f
        const val TILE_SIZE_BOOST = 3.6f
        const val ROW_HEIGHT = 60f
        const val LABEL_REACH = 60f
        const val GATHER_WAIT = 0.40f
        const val GATHER_FADE = 0.06f
        const val GATHER_TIME = 0.48f
        const val ORPHAN_FADE = 0.12f
        const val CONTENT_TIME = 0.6f
        const val RESTED = 0.25f
    }
}

private fun LabelSpec.sameWords(other: LabelSpec) = text == other.text && sub == other.sub && amount == other.amount && w == other.w

internal fun blend(from: Float, to: Float, t: Float): Float = from + (to - from) * t.coerceIn(0f, 1f)
