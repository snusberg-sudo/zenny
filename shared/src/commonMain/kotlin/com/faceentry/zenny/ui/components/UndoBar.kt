package com.faceentry.zenny.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.data.UndoMessage
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.focusIn
import com.faceentry.zenny.ui.theme.inkTween
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.main_undo

/** What just happened, and the way back. */
@Composable
fun UndoBar(message: UndoMessage?, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ZennyTheme.graphite
    val shown by animateFloatAsState(if (message == null) 0f else 1f, inkTween(if (message == null) 250 else 300, FastOutSlowInEasing))
    // Keeps its words while it fades.
    val last = remember { arrayOf<UndoMessage?>(null) }
    if (message != null) last[0] = message
    val words = last[0] ?: return
    if (message == null && shown == 0f) return

    Row(
        modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = (1 - shown) * 8 * density }
            .focusIn(6f) { shown }
            .background(colors.ink, RoundedCornerShape(16.dp))
            .heightIn(min = 52.dp)
            .padding(start = 18.dp, end = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        Arrangement.SpaceBetween,
        Alignment.CenterVertically
    ) {
        Text(
            stringResource(words.text, *words.args.toTypedArray()).withJapaneseLineBreaks(),
            Modifier.weight(1f).padding(vertical = 8.dp),
            colors.paper,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (words.canUndo) {
            Box(Modifier.heightIn(min = 44.dp).quietClick(enabled = message != null, onClick = onUndo).padding(horizontal = 14.dp), Alignment.Center) {
                Text(stringResource(Res.string.main_undo), color = colors.paper, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}
