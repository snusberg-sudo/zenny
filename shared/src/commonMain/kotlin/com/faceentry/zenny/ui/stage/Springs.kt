package com.faceentry.zenny.ui.stage

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

/** Position and size of every block, each on its own spring. A new target keeps the speed a block already has. */
class Springs {
    private class Body(val at: FloatArray) {
        val speed = FloatArray(CHANNELS)
        var target = at.copyOf()
        var moving = false
        var wait = 0f
        var stiffness = 0f
        var friction = 0f

        /** How much stiffer size and corners are than position. */
        var sizeBoost = 1f
    }

    private val bodies = mutableMapOf<BlockKey, Body>()

    /** Jumps there and stays. */
    fun place(key: BlockKey, at: BlockRect) {
        bodies[key] = Body(at.channels())
    }

    /**
     * Sends a block to [to]. [response] is roughly the seconds one swing would take and [damping] 1 means no
     * overshoot. [delaySeconds] only holds back a block at rest: one already moving never freezes.
     */
    fun aim(
        key: BlockKey,
        to: BlockRect,
        response: Float,
        damping: Float,
        delaySeconds: Float = 0f,
        sizeBoost: Float = 1f
    ) {
        val body = bodies[key] ?: return place(key, to)
        val frequency = (2 * PI / response).toFloat()
        if (!body.moving) body.wait = delaySeconds
        body.target = to.channels()
        body.stiffness = frequency * frequency
        body.friction = 2 * damping * frequency
        body.sizeBoost = sizeBoost
        body.moving = true
    }

    /** Moves everything [dy] down, targets included: the content under the blocks was scrolled. */
    fun shift(dy: Float) {
        if (dy == 0f) return
        bodies.values.forEach {
            it.at[Y] += dy
            it.target[Y] += dy
        }
    }

    /** False once everything rests. A long pause counts as two slow frames, so nothing flies off. */
    fun step(seconds: Float): Boolean {
        val time = seconds.coerceIn(0f, LONGEST_FRAME)
        val steps = ceil(time / SUBSTEP).toInt().coerceAtLeast(1)
        val dt = time / steps
        var busy = false
        for (body in bodies.values) {
            if (!body.moving) continue
            if (body.wait > 0f) {
                body.wait -= time
                busy = true
                continue
            }
            body.moving = advance(body, dt, steps)
            busy = busy || body.moving
        }
        return busy
    }

    private fun advance(body: Body, dt: Float, steps: Int): Boolean {
        var moving = false
        for (i in 0 until CHANNELS) {
            val boost = if (i < SIZES) 1f else body.sizeBoost
            val stiffness = body.stiffness * boost
            val friction = body.friction * sqrt(boost)
            val target = body.target[i]
            var at = body.at[i]
            var speed = body.speed[i]
            repeat(steps) {
                speed += (-stiffness * (at - target) - friction * speed) * dt
                at += speed * dt
            }
            if (abs(at - target) < REST_DISTANCE && abs(speed) < REST_SPEED) {
                at = target
                speed = 0f
            } else {
                moving = true
            }
            body.at[i] = at
            body.speed[i] = speed
        }
        return moving
    }

    operator fun get(key: BlockKey): BlockRect? = bodies[key]?.at?.let { BlockRect(it[0], it[1], it[2], it[3], it[4]) }

    fun isMoving(key: BlockKey): Boolean = bodies[key]?.moving == true

    fun remove(key: BlockKey) {
        bodies.remove(key)
    }

    private fun BlockRect.channels() = floatArrayOf(x, y, w, h, r)

    companion object {
        /** The most time one frame may stand for. */
        const val LONGEST_FRAME = 0.034f
        private const val SUBSTEP = 0.006f
        private const val CHANNELS = 5
        private const val Y = 1

        /** Width, height and corner come after x and y. */
        private const val SIZES = 2
        private const val REST_DISTANCE = 0.08f
        private const val REST_SPEED = 3f
    }
}
