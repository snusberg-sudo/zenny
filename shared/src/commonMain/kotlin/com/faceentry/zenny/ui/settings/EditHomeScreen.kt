package com.faceentry.zenny.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.faceentry.zenny.data.domain.HomeConfig
import com.faceentry.zenny.data.domain.HomeSection
import com.faceentry.zenny.ui.components.InkSwitch
import com.faceentry.zenny.ui.components.OverlayPage
import com.faceentry.zenny.ui.components.PageTitle
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.InkMotion
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.inkTween
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.home_hint
import zenny.shared.generated.resources.home_left
import zenny.shared.generated.resources.home_move_down
import zenny.shared.generated.resources.home_move_up
import zenny.shared.generated.resources.ic_line_grip
import zenny.shared.generated.resources.main_bills
import zenny.shared.generated.resources.main_by_day
import zenny.shared.generated.resources.main_edit_home
import zenny.shared.generated.resources.main_everyday
import zenny.shared.generated.resources.main_latest
import kotlin.math.roundToInt

private const val LINE = 60

/** Home changes behind it as it is edited; there is nothing to save. */
@Composable
fun EditHomeScreen(config: HomeConfig, onChange: (HomeConfig) -> Unit, onClose: () -> Unit) = OverlayPage(onClose) {
    PageTitle(stringResource(Res.string.main_edit_home))
    Text(
        stringResource(Res.string.home_hint).withJapaneseLineBreaks(), Modifier.padding(bottom = 14.dp),
        ZennyTheme.graphite.soft, style = MaterialTheme.typography.bodyLarge
    )
    Line(stringResource(Res.string.home_left), config.showLeft, { onChange(config.copy(showLeft = it)) })
    Box(Modifier.fillMaxWidth().height((LINE * config.order.size).dp)) {
        // The same order in the tree whatever the order on screen, so a row keeps its drag while it moves.
        HomeSection.entries.forEach { section -> key(section) { MovingLine(section, config, onChange) } }
    }
}

@Composable
private fun MovingLine(section: HomeSection, config: HomeConfig, onChange: (HomeConfig) -> Unit) {
    val current by rememberUpdatedState(config)
    val change by rememberUpdatedState(onChange)
    val haptics = LocalHapticFeedback.current
    val place = config.order.indexOf(section)
    var dragging by remember { mutableStateOf(false) }
    var dragY by remember { mutableFloatStateOf(0f) }
    // Follows the finger at once, and slides into place when let go.
    val y by animateFloatAsState(
        if (dragging) dragY else (place * LINE).toFloat(),
        if (dragging) inkTween(0, InkMotion.Slide) else inkTween(420, InkMotion.Slide)
    )
    val up = stringResource(Res.string.home_move_up)
    val down = stringResource(Res.string.home_move_down)

    Line(
        stringResource(
            when (section) {
                HomeSection.Everyday -> Res.string.main_everyday
                HomeSection.Bills -> Res.string.main_bills
                HomeSection.Latest -> Res.string.main_latest
                HomeSection.Days -> Res.string.main_by_day
            }
        ),
        section !in config.hidden,
        { on -> onChange(config.copy(hidden = if (on) config.hidden - section else config.hidden + section)) },
        Modifier
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer { translationY = y * density }
            .semantics {
                customActions = listOfNotNull(
                    if (place > 0) CustomAccessibilityAction(up) { change(current.moved(section, place - 1)); true } else null,
                    if (place < config.order.lastIndex) CustomAccessibilityAction(down) { change(current.moved(section, place + 1)); true } else null
                )
            },
        held = dragging
    ) {
        Box(
            Modifier.offset(x = (-12).dp).size(44.dp).pointerInput(section) {
                detectVerticalDragGestures(
                    onDragStart = {
                        dragY = (current.order.indexOf(section) * LINE).toFloat()
                        dragging = true
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false }
                ) { event, amount ->
                    event.consume()
                    dragY = (dragY + amount / density).coerceIn(-12f, (current.order.lastIndex * LINE + 12).toFloat())
                    val to = (dragY / LINE).roundToInt()
                    if (to != current.order.indexOf(section)) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        change(current.moved(section, to))
                    }
                }
            },
            Alignment.Center
        ) { Icon(painterResource(Res.drawable.ic_line_grip), null, Modifier.size(20.dp), ZennyTheme.graphite.soft) }
    }
}

@Composable
private fun Line(
    text: String,
    on: Boolean,
    onSwitch: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    held: Boolean = false,
    grip: @Composable () -> Unit = {}
) {
    val colors = ZennyTheme.graphite
    Row(
        modifier
            .fillMaxWidth()
            .height(LINE.dp)
            .background(colors.paper)
            .drawWithContent {
                drawContent()
                val color = if (held) colors.ink else colors.line
                drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                if (held) drawLine(color, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        grip()
        Text(text, Modifier.weight(1f), colors.ink, style = MaterialTheme.typography.titleMedium)
        InkSwitch(on, text, onSwitch)
    }
}
