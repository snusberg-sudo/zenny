package com.faceentry.zenny.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.theme.InkMotion
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.inkTween
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_add_transaction
import zenny.shared.generated.resources.tab_activity
import zenny.shared.generated.resources.tab_home
import zenny.shared.generated.resources.tab_settings
import zenny.shared.generated.resources.tab_stats

enum class MainTab { Home, Activity, Stats, Settings }

/** Four tabs and the + button, which turns into a × while the add sheet is open. */
@Composable
fun BottomBar(tab: MainTab, adding: Boolean, onTab: (MainTab) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ZennyTheme.graphite
    Column(modifier.fillMaxWidth().background(colors.paper)) {
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = 18.dp)))
                .padding(start = 8.dp, top = 10.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(Modifier.weight(1f).selectableGroup()) {
                MainTab.entries.forEach { Tab(it, it == tab, { onTab(it) }, Modifier.weight(1f)) }
            }
            Spacer(Modifier.width(8.dp))
            val turn by animateFloatAsState(if (adding) 135f else 0f, inkTween(600, InkMotion.Spring))
            val add = stringResource(Res.string.action_add_transaction)
            Box(
                Modifier
                    .size(52.dp)
                    .pressClick(onClick = onAdd)
                    .background(colors.ink, RoundedCornerShape(16.dp))
                    .semantics { contentDescription = add },
                Alignment.Center
            ) {
                Canvas(Modifier.size(24.dp)) {
                    icon { rotate(turn, Offset(12f, 12f)) { line(colors.paper, 2.2f, 12f, 5f, 12f, 19f); line(colors.paper, 2.2f, 5f, 12f, 19f, 12f) } }
                }
            }
        }
    }
}

@Composable
private fun Tab(tab: MainTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = ZennyTheme.graphite
    val still = ZennyTheme.reducedMotion
    val color by animateColorAsState(if (selected) colors.ink else colors.soft, inkTween(200, LinearOutSlowInEasing))
    val weight by animateFloatAsState(if (selected) 2.2f else 1.7f, inkTween(250, LinearOutSlowInEasing))
    // The open door and the moved sliders stay that way while the tab is chosen.
    val held by animateFloatAsState(
        if (selected) 1f else 0f,
        if (selected) inkTween(600, InkMotion.Spring, 60) else inkTween(250, FastOutSlowInEasing)
    )
    // Milliseconds into the icon's little scene, which plays on every choice and again when tapped twice.
    val clock = remember { Animatable(SCENE) }
    var taps by remember { mutableIntStateOf(0) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(selected, taps) {
        val opening = first[0]
        first[0] = false
        if (!selected || still || opening) clock.snapTo(SCENE) else {
            clock.snapTo(0f)
            clock.animateTo(SCENE, tween(SCENE.toInt(), easing = LinearEasing))
        }
    }

    Column(
        modifier
            .height(52.dp)
            .selectable(selected, remember { MutableInteractionSource() }, indication = null, role = Role.Tab) {
                if (selected) taps++
                onClick()
            },
        Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.size(22.dp)) {
            icon {
                when (tab) {
                    MainTab.Home -> home(color, weight, clock.value, held)
                    MainTab.Activity -> rows(color, weight, clock.value)
                    MainTab.Stats -> bars(color, weight, clock.value)
                    MainTab.Settings -> sliders(color, colors.paper, weight, held)
                }
            }
        }
        val name = when (tab) {
            MainTab.Home -> Res.string.tab_home
            MainTab.Activity -> Res.string.tab_activity
            MainTab.Stats -> Res.string.tab_stats
            MainTab.Settings -> Res.string.tab_settings
        }
        Text(stringResource(name), color = color, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/** Longest of the scenes below: the third bar, 140 ms late and 650 ms long. */
private const val SCENE = 790f

private val write = CubicBezierEasing(.3f, .9f, .3f, 1f)

/** Draw in the icons' own 24 by 24 square. */
private fun DrawScope.icon(draw: DrawScope.() -> Unit) = scale(size.minDimension / 24f, Offset.Zero, draw)

private fun DrawScope.line(color: Color, weight: Float, x1: Float, y1: Float, x2: Float, y2: Float) =
    drawLine(color, Offset(x1, y1), Offset(x2, y2), weight, StrokeCap.Round)

private fun part(clock: Float, delay: Float, length: Float) = ((clock - delay) / length).coerceIn(0f, 1f)

/** The house hops and its door opens. */
private fun DrawScope.home(color: Color, weight: Float, clock: Float, door: Float) {
    val at = part(clock, 0f, 600f)
    val i = hopStops.indexOfLast { it <= at }.coerceIn(0, hopStops.size - 2)
    val t = FastOutSlowInEasing.transform((at - hopStops[i]) / (hopStops[i + 1] - hopStops[i]))
    fun value(of: FloatArray) = of[i] + (of[i + 1] - of[i]) * t
    withTransform({
        translate(0f, value(hopY))
        scale(value(hopWide), value(hopTall), Offset(12f, 20f))
    }) {
        drawPath(house, color, style = Stroke(weight, cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (door > 0f) drawRect(color, Offset(10f, 20f - 5.5f * door), Size(4f, 5.5f * door))
    }
}

private val hopStops = floatArrayOf(0f, .22f, .5f, .76f, 1f)
private val hopWide = floatArrayOf(1f, 1.1f, .96f, 1.03f, 1f)
private val hopTall = floatArrayOf(1f, .84f, 1.06f, .96f, 1f)
private val hopY = floatArrayOf(0f, 0f, -2.5f, 0f, 0f)

private val house = Path().apply {
    moveTo(4f, 11f); lineTo(12f, 4f); lineTo(20f, 11f); lineTo(20f, 20f); lineTo(4f, 20f); close()
}

/** Three lines get written one after the other. */
private fun DrawScope.rows(color: Color, weight: Float, clock: Float) {
    floatArrayOf(16f, 16f, 10f).forEachIndexed { i, length ->
        val drawn = write.transform(part(clock, i * 80f, 500f))
        if (drawn > 0f) line(color, weight, 4f, 6f + i * 6, 4f + length * drawn, 6f + i * 6)
    }
}

/** Three bars grow. */
private fun DrawScope.bars(color: Color, weight: Float, clock: Float) {
    floatArrayOf(7f, 16f, 11f).forEachIndexed { i, height ->
        val grown = .1f + .9f * InkMotion.Spring.transform(part(clock, i * 70f, 650f))
        line(color, weight, 5f + i * 7, 20f, 5f + i * 7, 20f - height * grown)
    }
}

/** Two sliders trade places. */
private fun DrawScope.sliders(color: Color, paper: Color, weight: Float, moved: Float) {
    line(color, weight, 3.5f, 7.5f, 20.5f, 7.5f)
    line(color, weight, 3.5f, 16.5f, 20.5f, 16.5f)
    for (knob in listOf(Offset(15.5f - 7 * moved, 7.5f), Offset(8.5f + 7 * moved, 16.5f))) {
        drawCircle(paper, 3f, knob)
        drawCircle(color, 3f, knob, style = Stroke(weight))
    }
}
