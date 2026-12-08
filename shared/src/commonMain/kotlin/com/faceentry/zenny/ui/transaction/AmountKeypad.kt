package com.faceentry.zenny.ui.transaction

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.inkTween
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.ic_backspace
import zenny.shared.generated.resources.keypad_backspace
import zenny.shared.generated.resources.keypad_done

/** Roughly the keypad's height, so the form can scroll clear of it. */
internal val KEYPAD_HEIGHT = 330.dp

private val KeypadRows = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf("00", "0", null) // null = backspace
)

/** A hardware key's meaning on the keypad: digits and Backspace. Enter and Escape are handled as Done. */
internal fun amountKeyFor(key: Key): AmountKey? = when (key) {
    Key.Zero, Key.NumPad0 -> AmountKey.Digits("0")
    Key.One, Key.NumPad1 -> AmountKey.Digits("1")
    Key.Two, Key.NumPad2 -> AmountKey.Digits("2")
    Key.Three, Key.NumPad3 -> AmountKey.Digits("3")
    Key.Four, Key.NumPad4 -> AmountKey.Digits("4")
    Key.Five, Key.NumPad5 -> AmountKey.Digits("5")
    Key.Six, Key.NumPad6 -> AmountKey.Digits("6")
    Key.Seven, Key.NumPad7 -> AmountKey.Digits("7")
    Key.Eight, Key.NumPad8 -> AmountKey.Digits("8")
    Key.Nine, Key.NumPad9 -> AmountKey.Digits("9")
    Key.Backspace -> AmountKey.Backspace
    else -> null
}

private val DoneKeys = setOf(Key.Enter, Key.NumPadEnter, Key.Escape)

@Composable
fun AmountKeypad(onKey: (AmountKey) -> Unit, onDone: () -> Unit) {
    val colors = ZennyTheme.colors
    val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    val haptics = LocalHapticFeedback.current
    // The keypad takes focus while it's up, so a hardware keyboard (iPad, Bluetooth, emulator) can type
    // the amount. Text fields take focus back when tapped, which also closes the keypad.
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(
        Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val key = amountKeyFor(event.key)
                when {
                    key != null -> { onKey(key); true }
                    event.key in DoneKeys -> { onDone(); true }
                    else -> false
                }
            }
            .focusable()
            .shadow(ZennyTheme.elevation.sheet, shape)
            .background(colors.surface, shape)
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 14.dp)
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 8.dp)
                .size(width = 34.dp, height = 4.dp)
                .background(colors.outline, RoundedCornerShape(2.dp))
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KeypadRows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { label ->
                        val backspace = label == null
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(ZennyTheme.shapes.Medium)
                                .background(if (backspace) colors.surfaceContainer else colors.surfaceVariant)
                                .clickable(role = Role.Button) {
                                    haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                    onKey(if (label == null) AmountKey.Backspace else AmountKey.Digits(label))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (label == null) {
                                Icon(
                                    painter = painterResource(Res.drawable.ic_backspace),
                                    contentDescription = stringResource(Res.string.keypad_backspace),
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp)
                                )
                            } else {
                                Text(
                                    text = label,
                                    style = TextStyle(
                                        fontSize = if (label == "00") 18.sp else 22.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = colors.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .padding(top = 9.dp)
                .fillMaxWidth()
                .height(48.dp)
                .clip(ZennyTheme.shapes.Pill)
                .background(colors.primary)
                .clickable(role = Role.Button, onClick = onDone),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(Res.string.keypad_done),
                style = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.onPrimary
            )
        }
    }
}

/** Digits for an amount. A hardware keyboard types into it too, and its Enter is [onEnter]. */
@Composable
fun AmountKeys(onKey: (AmountKey) -> Unit, onEnter: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ZennyTheme.graphite
    val haptics = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val height = with(LocalDensity.current) { (LocalWindowInfo.current.containerSize.height * .064f).toDp() }.coerceIn(44.dp, 56.dp)

    Column(
        modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onKeyEvent { event ->
                val key = amountKeyFor(event.key)
                when {
                    event.type != KeyEventType.KeyDown -> false
                    key != null -> { onKey(key); true }
                    event.key == Key.Enter || event.key == Key.NumPadEnter -> { onEnter(); true }
                    else -> false
                }
            }
            .focusable()
    ) {
        KeypadRows.forEach { row ->
            Row {
                row.forEach { label ->
                    val source = remember { MutableInteractionSource() }
                    val pressed by source.collectIsPressedAsState()
                    // Lights up at once and fades after.
                    val back by animateColorAsState(if (pressed) colors.tile else colors.tile.copy(alpha = 0f), inkTween(if (pressed) 0 else 250, LinearOutSlowInEasing))
                    Box(
                        Modifier
                            .weight(1f)
                            .height(height)
                            .drawBehind { drawRoundRect(back, cornerRadius = CornerRadius(14.dp.toPx())) }
                            .clickable(source, indication = null, role = Role.Button) {
                                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                onKey(if (label == null) AmountKey.Backspace else AmountKey.Digits(label))
                            },
                        Alignment.Center
                    ) {
                        if (label == null) Icon(painterResource(Res.drawable.ic_backspace), stringResource(Res.string.keypad_backspace), Modifier.size(24.dp), colors.ink)
                        else Text(label, color = colors.ink, style = MaterialTheme.typography.titleLarge.copy(fontSize = 23.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }
    }
}
