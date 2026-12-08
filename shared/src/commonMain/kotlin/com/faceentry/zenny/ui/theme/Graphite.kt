package com.faceentry.zenny.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The whole palette: soft graphite on white, or the reverse. No accent and no error red. */
@Immutable
data class GraphiteColors(
    val paper: Color,
    /** Text, main buttons, the biggest block. */
    val ink: Color,
    /** The smallest block; the rest step between ink and this. */
    val old: Color,
    /** Secondary text. */
    val soft: Color,
    /** Icon tiles, fields, quiet buttons. */
    val tile: Color,
    /** Unselected bars, outlines of unpaid bills. */
    val rest: Color,
    val line: Color,
    /** The picked option of a [com.faceentry.zenny.ui.components.Segments]. */
    val raised: Color,
    /** Over the screen while a sheet is open. */
    val dim: Color
)

object Graphite {
    val light = GraphiteColors(
        paper = Color(0xFFFFFFFF),
        ink = Color(0xFF36373A),
        old = Color(0xFF707277),
        soft = Color(0xFF696B70),
        tile = Color(0xFFEFF0F1),
        rest = Color(0xFFB9BBBF),
        line = Color(0xFFE2E3E5),
        raised = Color(0xFFFFFFFF),
        dim = Color(0x4736373A)
    )
    val dark = GraphiteColors(
        paper = Color(0xFF161618),
        ink = Color(0xFFE9E9EB),
        old = Color(0xFF8E9095),
        soft = Color(0xFF9B9DA2),
        tile = Color(0xFF28292C),
        rest = Color(0xFF55575C),
        line = Color(0xFF333437),
        raised = Color(0xFF48494D),
        dim = Color(0x8C000000)
    )
}
