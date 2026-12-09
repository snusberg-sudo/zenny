package com.faceentry.zenny.ui.stage

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.ui.theme.GraphiteColors
import kotlin.math.max

private const val ICON = 20f
private const val OUTLINE = 1.5f

/** Half a row minus where its words start: the middle of the two lines. */
private const val ROW_MIDDLE = 21f

/** Measures the stage's words. The measurer keeps its results, so coming back to a tab costs nothing. */
internal class StageText(private val measurer: TextMeasurer, family: FontFamily?) {
    private fun style(size: TextUnit, line: TextUnit, weight: Int, family: FontFamily?) = TextStyle(
        fontFamily = family, fontSize = size, lineHeight = line, fontWeight = FontWeight(weight), fontFeatureSettings = "tnum"
    )

    val title = style(15.sp, 21.sp, 600, family)
    val sub = style(13.sp, 18.sp, 500, family)
    val amount = style(15.sp, 21.sp, 650, family)
    val heading = style(15.sp, 21.sp, 700, family)
    val blockName = style(14.sp, 19.sp, 650, family)
    val blockAmount = style(14.sp, 19.sp, 500, family)
    val smallName = style(12.5.sp, 17.sp, 650, family)

    /** One line, ending in "…" when wider than [maxWidth] pixels. */
    fun line(text: String, style: TextStyle, maxWidth: Float = Float.MAX_VALUE): TextLayoutResult = measurer.measure(
        text = text,
        style = style,
        overflow = TextOverflow.Ellipsis,
        softWrap = false,
        maxLines = 1,
        constraints = if (maxWidth < 100_000f) Constraints(maxWidth = max(0f, maxWidth).toInt()) else Constraints()
    )
}

private fun BlockSpec.fill(colors: GraphiteColors): Color = when (look) {
    BlockLook.Tile -> colors.tile
    BlockLook.Outline -> colors.paper
    BlockLook.Solid -> lerp(colors.ink, colors.old, shade)
    BlockLook.Rest -> colors.rest
}

internal fun DrawScope.drawActors(
    engine: StageEngine,
    colors: GraphiteColors,
    text: StageText,
    icons: Map<String, Painter>,
    hidden: BlockKey?,
    window: ClosedFloatingPointRange<Float>
) {
    for (actor in engine.actors) {
        val rect = engine.springs[actor.key] ?: continue
        val change = actor.change(engine.clock)
        val fromFill = actor.fillFrom ?: actor.was?.fill(colors)
        val fill = if (fromFill == null || change >= 1f) actor.spec.fill(colors) else lerp(fromFill, actor.spec.fill(colors), change)
        val outline = blend(actor.outlineFrom, if (actor.spec.look == BlockLook.Outline) 1f else 0f, change)
        actor.fillNow = fill
        actor.outlineNow = outline

        if (actor.key == hidden || rect.y > window.endInclusive || rect.y + rect.h < window.start) continue
        if (rect.w <= 0f || rect.h <= 0f) continue
        val alpha = actor.alpha(engine.clock)
        if (alpha <= 0f) continue

        val topLeft = Offset((rect.x + STAGE_EDGE) * density, rect.y * density)
        val size = Size(rect.w * density, rect.h * density)
        drawRoundRect(fill, topLeft, size, CornerRadius(max(0f, rect.r) * density), alpha = alpha)
        if (outline > 0f) {
            val half = OUTLINE * density / 2
            drawRoundRect(
                color = colors.rest,
                topLeft = topLeft + Offset(half, half),
                size = Size(max(0f, size.width - half * 2), max(0f, size.height - half * 2)),
                cornerRadius = CornerRadius(max(0f, rect.r * density - half)),
                style = Stroke(half * 2),
                alpha = alpha * outline
            )
        }

        // Old contents go in a tenth of a second; new ones come once the block is nearly there.
        val since = engine.clock - actor.changedAt
        val was = actor.was
        if (was != null && since < 0.1f) drawContents(was, rect, topLeft, size, colors, text, icons, alpha * (1 - since / 0.1f))
        val arrived = if (actor.changedAt < 0f) 1f else ((since - 0.16f) / 0.3f).coerceIn(0f, 1f)
        if (arrived > 0f) drawContents(actor.spec, rect, topLeft, size, colors, text, icons, alpha * arrived)
    }
}

/** The icon of a tile; the name and amount of a solid block, or its icon when the name doesn't fit. */
private fun DrawScope.drawContents(
    spec: BlockSpec,
    rect: BlockRect,
    topLeft: Offset,
    size: Size,
    colors: GraphiteColors,
    text: StageText,
    icons: Map<String, Painter>,
    alpha: Float
) {
    val solid = spec.look == BlockLook.Solid
    if (solid && spec.label != null) {
        // What fits is decided by the block's own size, not by where its spring is.
        val room = spec.rect
        val small = room.w < 88f || room.h < 56f
        val left = if (small) 8f else 12f
        val top = if (small) 7f else 10f
        val name = text.line(spec.label, if (small) text.smallName else text.blockName)
        if (name.size.width <= (room.w - left - 4f) * density && name.size.height <= (room.h - top) * density) {
            val amount = spec.amount?.takeIf { !small }?.let { text.line(it, text.blockAmount) }
                ?.takeIf { it.size.width <= (room.w - left - 4f) * density }
            clipRect(topLeft.x, topLeft.y, topLeft.x + size.width, topLeft.y + size.height) {
                val at = topLeft + Offset(left * density, top * density)
                drawText(name, colors.paper, at, alpha)
                if (amount != null) drawText(amount, colors.paper, at + Offset(0f, name.size.height.toFloat()), alpha)
            }
            return
        }
        if (room.w < ICON + 4f || room.h < ICON + 4f) return
    }
    val icon = spec.icon?.let { icons[it] } ?: return
    // A tile still growing or shrinking doesn't have room for it yet.
    if (rect.w < ICON || rect.h < ICON) return
    val edge = ICON * density
    translate(topLeft.x + (size.width - edge) / 2, topLeft.y + (size.height - edge) / 2) {
        with(icon) { draw(Size(edge, edge), alpha, ColorFilter.tint(if (solid) colors.paper else colors.ink)) }
    }
}

/** [offset] is added to each label's y, in dp. */
internal inline fun DrawScope.drawLabels(
    labels: List<LabelSpec>,
    colors: GraphiteColors,
    text: StageText,
    window: ClosedFloatingPointRange<Float>,
    offset: (LabelSpec) -> Float
) {
    for (label in labels) {
        val y = label.y + offset(label)
        if (y < window.start || y > window.endInclusive) continue
        drawLabel(label, y, colors, text)
    }
}

internal fun DrawScope.drawLabel(label: LabelSpec, y: Float, colors: GraphiteColors, text: StageText) {
    val left = (label.x + STAGE_EDGE) * density
    val top = y * density
    val width = label.w * density
    if (label.style == LabelStyle.Rule) {
        drawRect(colors.line, Offset(left, top), Size(width, density))
        return
    }

    val quiet = label.style == LabelStyle.Quiet || label.style == LabelStyle.Centered
    val color = if (quiet) colors.soft else colors.ink
    val titleStyle = if (quiet) text.sub else if (label.style == LabelStyle.Heading) text.heading else text.title
    val amountStyle = if (quiet) text.sub else if (label.style == LabelStyle.Heading) text.heading else text.amount

    // The amount is never cut; the name gives way.
    val amount = label.amount?.let { text.line(it, amountStyle) }
    val room = width - (amount?.let { it.size.width + 12 * density } ?: 0f)
    val title = text.line(label.text, titleStyle, room)
    val sub = label.sub?.let { text.line(it, text.sub, room) }

    // Two lines stay centred on the row whatever the font size.
    val height = title.size.height + (sub?.size?.height ?: 0)
    val start = if (sub != null) top + ROW_MIDDLE * density - height / 2f else top
    val titleLeft = if (label.style == LabelStyle.Centered) left + (width - title.size.width) / 2 else left
    drawText(title, color, Offset(titleLeft, start))
    if (sub != null) drawText(sub, colors.soft, Offset(left, start + title.size.height))
    if (amount != null) drawText(amount, color, Offset(left + width - amount.size.width, start))
}
