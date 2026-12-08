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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.unit.sp

/** When [target] changes, the old content blurs away and the new comes into focus, both in place. */
@Composable
fun <T> Swap(
    target: T,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.CenterStart,
    blurDp: Float = 6f,
    content: @Composable (T) -> Unit
) {
    val still = ZennyTheme.reducedMotion
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        // The fade and blur are ours; this only keeps the old content around long enough.
        transitionSpec = { EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished using null },
        contentAlignment = alignment
    ) { shownTarget ->
        val shown by transition.animateFloat(
            transitionSpec = {
                when {
                    still -> snap()
                    targetState == EnterExitState.Visible -> tween(340, 80, FastOutSlowInEasing)
                    else -> tween(180, easing = FastOutSlowInEasing)
                }
            }
        ) { if (it == EnterExitState.Visible) 1f else 0f }
        Box(Modifier.focusIn(blurDp) { shown }) { content(shownTarget) }
    }
}

/** One line of text that swaps its words in place. */
@Composable
fun SwapText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = ZennyTheme.graphite.soft,
    alignment: Alignment = Alignment.CenterStart,
    /** For a line with an amount in it: it gets smaller rather than lose its end. */
    fit: Boolean = false
) = Swap(text, modifier, alignment) {
    val size = if (fit) TextAutoSize.StepBased(10.sp, style.fontSize, .5.sp) else null
    Text(it, color = color, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = size)
}
