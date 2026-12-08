package com.faceentry.zenny.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.lifecycle.compose.LifecycleStartEffect
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.inkTween

/** A 60 dp line of a list that is edited in place. The rule under it darkens while something on it is typed in. */
@Composable
fun EditLine(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val colors = ZennyTheme.graphite
    var focused by remember { mutableStateOf(false) }
    val rule by animateColorAsState(if (focused) colors.ink else colors.line, inkTween(200, LinearOutSlowInEasing))
    Box(modifier.fillMaxWidth().onFocusChanged { focused = it.hasFocus }) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically, content = content)
        Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.dp).background(rule))
    }
}

private val LineText = InputTransformation.maxLength(60)
private val Words = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done)

/**
 * Shows [value] as text that can be typed over. [onCommit] gets what was typed once that is over, however it ended:
 * Done, a tap elsewhere, the screen closing or the app leaving. Where it was left empty, [value] comes back unless [mayBeEmpty].
 */
@Composable
fun TypeOver(
    value: String,
    label: String,
    onCommit: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = label,
    mayBeEmpty: Boolean = false,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    state: TextFieldState = remember { TextFieldState(value) }
) {
    LaunchedEffect(value) { if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value) }
    TypeField(state, label, placeholder, LineText, Words, style, modifier) {
        val typed = state.text.toString()
        if (typed.isBlank() && !mayBeEmpty) state.setTextAndPlaceCursorAtEnd(value) else if (typed != value) onCommit(typed)
    }
}

/** Like [TypeOver], for the name of something that doesn't exist yet: [onCommit] also gets a blank one. */
@Composable
fun TypeNew(state: TextFieldState, label: String, onCommit: (String) -> Unit, modifier: Modifier = Modifier) =
    TypeField(state, label, label, LineText, Words, MaterialTheme.typography.titleMedium, modifier) { onCommit(state.text.toString()) }

/** Like [TypeOver], for an amount. Zero or nothing brings [yen] back. */
@Composable
fun TypeYen(yen: Long, label: String, onCommit: (Long) -> Unit, modifier: Modifier = Modifier) {
    val state = remember { TextFieldState(yen.toString()) }
    LaunchedEffect(yen) { if (state.text.toString() != yen.toString()) state.setTextAndPlaceCursorAtEnd(yen.toString()) }
    TypeField(
        state, label, "¥0", YenInput, KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.End), modifier, YenOutput, selects = true
    ) {
        val typed = state.text.toString().toLongOrNull() ?: 0L
        if (typed <= 0) state.setTextAndPlaceCursorAtEnd(yen.toString()) else if (typed != yen) onCommit(typed)
    }
}

/** 12345 is shown as ¥12,345. */
val YenOutput = OutputTransformation {
    for (at in length - 3 downTo 1 step 3) insert(at, ",")
    if (length > 0) insert(0, "¥")
}

@Composable
private fun TypeField(
    state: TextFieldState,
    label: String,
    placeholder: String,
    input: InputTransformation,
    keyboard: KeyboardOptions,
    style: TextStyle,
    modifier: Modifier,
    output: OutputTransformation? = null,
    selects: Boolean = false,
    onEnd: () -> Unit
) {
    val colors = ZennyTheme.graphite
    val focus = LocalFocusManager.current
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val end by rememberUpdatedState(onEnd)
    // Not a state: nothing is drawn from it.
    val typing = remember { booleanArrayOf(false) }
    if (selects) LaunchedEffect(focused) { if (focused) state.edit { selectAll() } }
    LifecycleStartEffect(Unit) { onStopOrDispose { if (typing[0]) end() } }
    BasicTextField(
        state,
        modifier
            .onFocusChanged {
                if (typing[0] && !it.isFocused) end()
                typing[0] = it.isFocused
            }
            .semantics { contentDescription = label },
        inputTransformation = input,
        textStyle = style.copy(color = colors.ink),
        keyboardOptions = keyboard,
        onKeyboardAction = { focus.clearFocus() },
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = source,
        cursorBrush = SolidColor(colors.ink),
        outputTransformation = output,
        decorator = { inner ->
            Box(Modifier.heightIn(min = 48.dp), if (style.textAlign == TextAlign.End) Alignment.CenterEnd else Alignment.CenterStart) {
                if (state.text.isEmpty()) Text(placeholder, color = colors.soft, style = style, maxLines = 1)
                inner()
            }
        }
    )
}

/** Reaches [by] past both sides, so a sideways scrolling row runs to the edge of the screen. */
fun Modifier.bleed(by: Dp = 20.dp) = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = extra * 2))
    layout(constraints.constrainWidth(placeable.width - extra * 2), constraints.constrainHeight(placeable.height)) { placeable.place(-extra, 0) }
}
