package com.faceentry.zenny.ui.main

import com.faceentry.zenny.ui.stage.BlockKey

/**
 * How far a screen has grown out of its row before it stands in for it. Below this the screen is see-through and
 * the real row, icon and all, shows under it; so opening never starts, and closing never ends, on an empty tile.
 */
internal const val HANDOVER = 0.15f

/** How opaque a screen growing out of a row is, [grown] going from 0 (the row) to 1 (the whole screen). */
internal fun windowAlpha(grown: Float): Float = (grown / HANDOVER).coerceIn(0f, 1f)

/** Whether a screen has grown enough to hide its row. */
internal fun covers(grown: Float): Boolean = grown >= HANDOVER

/** The row to hide: the lowest of [rows] whose screen (same place in [keys]) is [covering] it. */
internal fun hiddenRow(rows: List<BlockKey?>, covering: Set<Long>, keys: List<Long>): BlockKey? =
    rows.indices.firstNotNullOfOrNull { i -> rows[i]?.takeIf { keys[i] in covering } }
