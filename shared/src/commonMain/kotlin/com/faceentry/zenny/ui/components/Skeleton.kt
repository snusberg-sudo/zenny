package com.faceentry.zenny.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.theme.ZennyTheme

/**
 * A pulsing bar standing in for one line of text that hasn't loaded yet.
 *
 * It lays out an invisible [widthHint] in [style], so the bar is exactly as tall as the real line and
 * the layout doesn't shift when the text arrives. Hidden from screen readers.
 */
@Composable
fun TextSkeleton(
    style: TextStyle,
    modifier: Modifier = Modifier,
    widthHint: String = "00 items · loading text"
) {
    Text(
        text = widthHint,
        style = style,
        color = Color.Transparent,
        maxLines = 1,
        modifier = modifier
            .clearAndSetSemantics { }
            .skeleton(RoundedCornerShape(6.dp))
    )
}

/** A pulsing block standing in for a tile or card that hasn't loaded yet. Size it with [modifier]. */
@Composable
fun BoxSkeleton(modifier: Modifier, shape: Shape = ZennyTheme.shapes.Field) {
    Box(modifier.clearAndSetSemantics { }.skeleton(shape))
}

@Composable
private fun Modifier.skeleton(shape: Shape): Modifier {
    val alpha by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse),
        label = "skeletonAlpha"
    )
    // Alpha in the layer, so the pulse redraws without recomposing.
    return graphicsLayer { this.alpha = alpha }
        .clip(shape)
        .background(ZennyTheme.colors.surfaceContainer)
}
