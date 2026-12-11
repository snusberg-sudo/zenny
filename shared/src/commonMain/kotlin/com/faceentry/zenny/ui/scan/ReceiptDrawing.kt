package com.faceentry.zenny.ui.scan

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.receipt.ScannedReceipt
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.fullDate
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.inkTween
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.receipt_total

internal const val SHOP = "shop"
internal const val DATE = "date"
internal const val TOTAL = "total"
internal fun itemLine(index: Int) = "item$index"

private const val ITEM_LINES = 7

/** How wide each unread line looks, as a share of the paper. */
private val Unread = listOf(.6f, .44f, 0f, .82f, .7f, .88f, .64f, .76f, 0f, .9f, .52f)

/**
 * A drawn receipt, not a photo. Blank with a line sweeping over it while [receipt] is null, then showing only
 * what was really read. [places] collects where each of those lines is.
 */
@Composable
fun ReceiptDrawing(receipt: ScannedReceipt?, sweeping: Boolean, places: MutableMap<String, Rect>, modifier: Modifier = Modifier) {
    val colors = ZennyTheme.graphite
    val still = ZennyTheme.reducedMotion
    // Paper is light in both themes.
    val dark = colors.paper.luminance() < .5f
    val paper = if (dark) colors.ink else colors.paper
    val print = if (dark) colors.paper else colors.ink
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(sweeping, still) {
        if (sweeping && !still) sweep.animateTo(1f, infiniteRepeatable(tween(1450, easing = LinearEasing), RepeatMode.Restart))
    }

    Box(
        modifier
            .size(226.dp, 352.dp)
            .drawBehind {
                val tooth = size.width / 16
                val shape = Path().apply {
                    lineTo(size.width, 0f)
                    lineTo(size.width, size.height - tooth)
                    for (i in 15 downTo 0) lineTo(i * tooth, if (i % 2 == 1) size.height else size.height - tooth)
                    close()
                }
                drawPath(shape, paper)
                if (!dark) drawPath(shape, print.copy(alpha = .14f), style = Stroke(1.dp.toPx()))
            }
            .drawWithContent {
                drawContent()
                if (sweeping && !still) {
                    drawRect(print, Offset(-14.dp.toPx(), sweep.value * size.height), Size(size.width + 28.dp.toPx(), 2.dp.toPx()))
                }
            }
            .padding(horizontal = 14.dp, vertical = 16.dp)
    ) {
        if (receipt == null) {
            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(19.dp)) {
                Unread.forEach { width ->
                    Spacer(Modifier.fillMaxWidth(width).height(8.dp).background(print.copy(alpha = .12f), RoundedCornerShape(4.dp)))
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(4.dp)) {
                val style = dateStyle()
                val total = stringResource(Res.string.receipt_total)
                val lines = buildList {
                    receipt.merchant?.let { add(Line(SHOP, it, "", true)) }
                    receipt.date?.let { add(Line(DATE, it.fullDate(style), "", false)) }
                    receipt.items.take(ITEM_LINES).forEachIndexed { i, item -> add(Line(itemLine(i), item.name, "¥" + item.lineTotalYen.groupedDigits(), false)) }
                    receipt.totalYen?.let { add(Line(TOTAL, total, "¥" + it.groupedDigits(), true)) }
                }
                lines.forEachIndexed { order, line ->
                    if (line.key == itemLine(0) || line.key == TOTAL) Spacer(Modifier.height(8.dp))
                    ReadLine(line, order, Modifier.onGloballyPositioned { places[line.key] = it.boundsInRoot() })
                }
            }
        }
    }
}

private class Line(val key: String, val name: String, val amount: String, val big: Boolean)

@Composable
private fun ReadLine(line: Line, order: Int, modifier: Modifier) {
    val colors = ZennyTheme.graphite
    val print = if (colors.paper.luminance() < .5f) colors.paper else colors.ink
    val shown = remember { Animatable(0f) }
    val spec = inkTween<Float>(250, LinearEasing, order * 45)
    LaunchedEffect(Unit) { shown.animateTo(1f, spec) }
    val style = MaterialTheme.typography.bodySmall.copy(fontSize = if (line.big) 15.sp else 12.sp, fontWeight = if (line.big) FontWeight.Bold else FontWeight.Medium)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 22.dp)
            .graphicsLayer { alpha = shown.value }
            .background(print.copy(alpha = .09f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        Arrangement.spacedBy(8.dp)
    ) {
        Text(line.name, Modifier.weight(1f), print, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(line.amount, color = print, style = style, maxLines = 1)
    }
}
