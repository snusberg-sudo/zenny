package com.faceentry.zenny.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.focusIn

/** One line of text. When the words change, the old ones blur away and the new ones come into focus. */
@Composable
fun SwapText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = ZennyTheme.graphite.soft,
    alignment: Alignment = Alignment.CenterStart
) {
    val still = ZennyTheme.reducedMotion
    AnimatedContent(
        targetState = text,
        modifier = modifier,
        // The fade and blur are ours; this only keeps the old words around long enough.
        transitionSpec = { EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished using null },
        contentAlignment = alignment
    ) { words ->
        val shown by transition.animateFloat(
            transitionSpec = {
                when {
                    still -> snap()
                    targetState == EnterExitState.Visible -> tween(340, 80, FastOutSlowInEasing)
                    else -> tween(180, easing = FastOutSlowInEasing)
                }
            }
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        Text(words, Modifier.focusIn(6f) { shown }, color, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
