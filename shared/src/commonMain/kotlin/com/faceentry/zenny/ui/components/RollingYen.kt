package com.faceentry.zenny.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import com.faceentry.zenny.ui.theme.InkMotion
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.inkTween
import kotlin.math.floor

/** The characters of an amount: ¥114,720. */
fun rollSlots(yen: Long): List<Char> = "¥${yen.groupedDigits()}".toList()

/** An amount whose digits roll to their new value. Places are counted from the right, so the ones stay the ones. */
@Composable
fun RollingYen(
    yen: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displayLarge,
    color: Color = ZennyTheme.graphite.ink,
    prefix: String = ""
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val glyphs = remember(measurer, style, density) {
        // Spacing is added between the slots here, not by the text engine.
        val plain = style.copy(letterSpacing = TextUnit.Unspecified)
        val cache = mutableMapOf<Char, TextLayoutResult>()
        ({ char: Char -> cache.getOrPut(char) { measurer.measure(char.toString(), plain, softWrap = false, density = density) } })
    }
    val spacing = with(density) {
        when {
            !style.letterSpacing.isSpecified -> 0f
            style.letterSpacing.isEm -> style.letterSpacing.value * style.fontSize.toPx()
            else -> style.letterSpacing.toPx()
        }
    }
    val slots = prefix.toList() + rollSlots(yen)
    val widths = slots.map { (if (it.isDigit()) glyphs('0') else glyphs(it)).size.width + spacing }
    val height = glyphs('0').size.height

    Box(
        modifier
            .size(with(density) { (widths.sum() - spacing.coerceAtMost(0f)).toDp() }, with(density) { height.toDp() })
            .clearAndSetSemantics { text = AnnotatedString(slots.joinToString("")) }
    ) {
        slots.forEachIndexed { i, char ->
            val place = slots.size - 1 - i
            key(if (char.isDigit() || char == ',') place else char) {
                Slot(char, widths.take(i).sum(), widths[i] - spacing, height, glyphs, color)
            }
        }
    }
}

@Composable
private fun Slot(char: Char, x: Float, width: Float, height: Int, glyphs: (Char) -> TextLayoutResult, color: Color) {
    val left by animateFloatAsState(x, inkTween(550, InkMotion.Roll))
    val value by animateFloatAsState(if (char.isDigit()) char.digitToInt().toFloat() else 0f, inkTween(550, InkMotion.Roll))
    val shown = remember { Animatable(0f) }
    val fade = inkTween<Float>(400, FastOutSlowInEasing)
    LaunchedEffect(Unit) { shown.animateTo(1f, fade) }
    val density = LocalDensity.current

    Spacer(
        Modifier
            .graphicsLayer { translationX = left; alpha = shown.value }
            .size(with(density) { width.toDp() }, with(density) { height.toDp() })
            .clipToBounds()
            .drawBehind {
                if (!char.isDigit()) {
                    drawText(glyphs(char), color)
                } else {
                    val upper = floor(value).toInt().coerceIn(0, 9)
                    for (digit in upper..minOf(upper + 1, 9)) {
                        val glyph = glyphs('0' + digit)
                        drawText(glyph, color, Offset((size.width - glyph.size.width) / 2, (digit - value) * height))
                    }
                }
            }
    )
}
