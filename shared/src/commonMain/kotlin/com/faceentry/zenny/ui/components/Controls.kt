package com.faceentry.zenny.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.faceentry.zenny.ui.theme.InkMotion
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.inkTween

/** A tap with no ripple: things here answer by moving. */
@Composable
fun Modifier.quietClick(label: String? = null, enabled: Boolean = true, onClick: () -> Unit): Modifier =
    clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick)

/** Like [quietClick], and shrinks a little while held down. */
@Composable
fun Modifier.pressClick(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .96f else 1f, inkTween(300, InkMotion.Press))
    return graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/** Two or three options in a track; the raised one slides to the pick. */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val colors = ZennyTheme.graphite
    val place by animateFloatAsState(options.indexOfFirst { it.first == selected }.coerceAtLeast(0).toFloat(), inkTween(420, InkMotion.Slide))
    Box(modifier.height(44.dp).background(colors.tile, RoundedCornerShape(12.dp)).padding(3.dp)) {
        Spacer(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(1f / options.size)
                .graphicsLayer { translationX = place * size.width }
                .background(colors.raised, RoundedCornerShape(9.dp))
        )
        Row(Modifier.fillMaxSize().selectableGroup()) {
            options.forEach { (value, label) ->
                val color by animateColorAsState(if (value == selected) colors.ink else colors.soft, inkTween(200, LinearOutSlowInEasing))
                Box(
                    Modifier.weight(1f).fillMaxHeight().selectable(
                        selected = value == selected,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(value) }
                    ),
                    Alignment.Center
                ) {
                    Text(label, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/**
 * Where a [ChipRow]'s ink is going, and where it was last drawn. [from] and [to] are state so that setting them
 * redraws the row; only the drawing reads them, so nothing recomposes. [drawn] is written while drawing: plain.
 */
private class Ink {
    var from by mutableStateOf<Span?>(null)
    var to by mutableStateOf<Span?>(null)
    var drawn: Span? = null
    /** The options of the last pick: new ones (Purchase to Income) make the ink jump rather than stretch. */
    var options: List<*>? = null
}

/**
 * A row of options that scrolls sideways. Give it the full screen width: [edge] keeps it in line with the rest.
 * The ink under the pick stretches over to a new one ([inkAt]).
 */
@Composable
fun <T> ChipRow(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    edge: PaddingValues = PaddingValues(horizontal = 20.dp)
) {
    val colors = ZennyTheme.graphite
    val still = ZennyTheme.reducedMotion
    val scroll = rememberScrollState()
    val side = with(LocalDensity.current) { edge.calculateStartPadding(LocalLayoutDirection.current).roundToPx() }
    // Where each chip sits, in px inside the padding.
    val spans = remember { mutableStateMapOf<T, Span>() }
    val target = selected?.let { spans[it] }
    val ink = remember { Ink() }
    val progress = remember { Animatable(1f) }
    // Read while composing the pick, before the effect below records it: will the ink travel, or jump?
    val stretching = !still && ink.drawn != null && ink.options == options

    LaunchedEffect(target) {
        val to = target
        if (to == null) {
            ink.from = null
            ink.to = null
            ink.drawn = null
            return@LaunchedEffect
        }
        val jump = still || ink.drawn == null || ink.options != options
        ink.options = options
        ink.to = to
        if (jump) {
            ink.from = to
            progress.snapTo(1f)
        } else {
            ink.from = ink.drawn
            progress.snapTo(0f)
            progress.animateTo(1f, tween(INK_MILLIS, easing = LinearEasing))
        }
    }
    // A pick made elsewhere is brought into view.
    LaunchedEffect(target) {
        val (left, right) = target ?: return@LaunchedEffect
        val x = left.toInt()
        val width = (right - left).toInt()
        // Measured inside the padding, so x is also where the chip starts once [side] has scrolled away.
        if (x < scroll.value || x + width + 2 * side > scroll.value + scroll.viewportSize) {
            val to = (x + side - (scroll.viewportSize - width) / 2).coerceAtLeast(0)
            if (still) scroll.scrollTo(to) else scroll.animateScrollTo(to)
        }
    }
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .padding(edge)
            .selectableGroup()
            // Drawn, not composed: the ink moves every frame, and only the drawing needs to follow it.
            .drawBehind {
                val from = ink.from
                val to = ink.to
                if (selected == null || from == null || to == null) return@drawBehind
                val now = inkAt(from, to, progress.value)
                ink.drawn = now
                drawRoundRect(colors.ink, Offset(now.left, 0f), Size(now.right - now.left, size.height), CornerRadius(12.dp.toPx()))
            },
        Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { (value, label) ->
            val chosen = value == selected
            // A new pick's words turn light once the ink has reached them, never on bare paper.
            val front by animateColorAsState(
                if (chosen) colors.paper else colors.soft,
                inkTween(200, LinearOutSlowInEasing, delay = if (chosen && stretching) INK_WORDS_WAIT else 0)
            )
            Box(
                Modifier
                    .height(44.dp)
                    .onPlaced { spans[value] = Span(it.positionInParent().x, it.positionInParent().x + it.size.width) }
                    .selectable(
                        selected = chosen,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(value) }
                    )
                    .padding(horizontal = 15.dp),
                Alignment.Center
            ) {
                Text(label, color = front, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

/** About when a stretching ink covers most of its new chip. */
private const val INK_WORDS_WAIT = INK_MILLIS * 2 / 5

/** The one thing a screen is for. */
@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false) {
    val colors = ZennyTheme.graphite
    val alpha by animateFloatAsState(if (!enabled) .3f else if (busy) .6f else 1f, inkTween(280, LinearOutSlowInEasing))
    WideButton(text, colors.ink, colors.paper, enabled && !busy, onClick, modifier.graphicsLayer { this.alpha = alpha })
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = ZennyTheme.graphite
    WideButton(text, colors.tile, colors.ink, enabled, onClick, modifier)
}

@Composable
private fun WideButton(text: String, back: Color, front: Color, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(54.dp)
            .pressClick(enabled, onClick)
            .background(back, RoundedCornerShape(16.dp)),
        Alignment.Center
    ) {
        Text(text, Modifier.padding(horizontal = 16.dp), front, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** [label] is what a screen reader says; the row beside it shows the same words. */
@Composable
fun InkSwitch(on: Boolean, label: String, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = ZennyTheme.graphite
    val track by animateColorAsState(if (on) colors.ink else colors.rest, inkTween(250, LinearOutSlowInEasing))
    val place by animateFloatAsState(if (on) 1f else 0f, inkTween(400, InkMotion.Press))
    Box(
        modifier
            .size(48.dp, 44.dp)
            .toggleable(on, remember { MutableInteractionSource() }, indication = null, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = label },
        Alignment.Center
    ) {
        Box(Modifier.size(46.dp, 28.dp).background(track, RoundedCornerShape(14.dp)), Alignment.Center) {
            Spacer(
                Modifier
                    .graphicsLayer { translationX = (place * 18 - 9) * density }
                    .size(22.dp)
                    .background(colors.paper, RoundedCornerShape(11.dp))
            )
        }
    }
}

/** A labelled text field on a tile, with its problem written underneath. [password] makes it one, shown as dots or not. */
@Composable
fun InkField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    error: String? = null,
    password: TextObfuscationMode? = null,
    /** What the phone may fill in. */
    autofill: ContentType? = null,
    enabled: Boolean = true,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    onDone: KeyboardActionHandler? = null,
    input: InputTransformation? = null,
    output: OutputTransformation? = null,
    trailing: @Composable () -> Unit = {}
) {
    val colors = ZennyTheme.graphite
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val style = MaterialTheme.typography.bodyLarge.copy(color = colors.ink, fontSize = 16.sp)
    val decorator = TextFieldDecorator { inner ->
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                if (state.text.isEmpty()) Text(placeholder, color = colors.soft, style = style, maxLines = 1)
                inner()
            }
            trailing()
        }
    }
    val shape = RoundedCornerShape(14.dp)
    val box = Modifier
        .fillMaxWidth()
        .height(52.dp)
        .background(colors.tile, shape)
        .then(if (focused) Modifier.border(1.5.dp, colors.ink, shape) else Modifier)
        .semantics {
            contentDescription = label
            if (autofill != null) contentType = autofill
        }

    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        Text(label, Modifier.clearAndSetSemantics {}, colors.ink, style = MaterialTheme.typography.labelMedium)
        if (password != null) {
            BasicSecureTextField(
                state, box, enabled,
                textStyle = style, keyboardOptions = keyboard, onKeyboardAction = onDone, textObfuscationMode = password,
                interactionSource = source, cursorBrush = SolidColor(colors.ink), decorator = decorator
            )
        } else {
            BasicTextField(
                state, box, enabled, inputTransformation = input, outputTransformation = output,
                textStyle = style, keyboardOptions = keyboard, onKeyboardAction = onDone, lineLimits = TextFieldLineLimits.SingleLine,
                interactionSource = source, cursorBrush = SolidColor(colors.ink), decorator = decorator
            )
        }
        if (error != null) {
            Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, colors.ink, style = MaterialTheme.typography.titleMedium)
        }
    }
}
