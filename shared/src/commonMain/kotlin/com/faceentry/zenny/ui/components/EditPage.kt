package com.faceentry.zenny.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.theme.InkMotion
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.transaction.TextAction
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_retry

/** A list that is edited in place: categories, payment methods, bills. [error] is for when there is nothing to show. */
@Composable
fun EditPage(
    title: String,
    hint: String,
    add: String,
    onAdd: () -> Unit,
    onClose: () -> Unit,
    error: StringResource?,
    onRetry: () -> Unit,
    addModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    // While something is typed the button would only take room above the keyboard.
    var typing by remember { mutableStateOf(false) }
    OverlayPage(onClose, bottom = { if (!typing) MainButton(add, onAdd, addModifier) }) {
        val colors = ZennyTheme.graphite
        PageTitle(title)
        Text(hint.withJapaneseLineBreaks(), Modifier.padding(bottom = 14.dp), colors.soft, style = MaterialTheme.typography.bodyLarge)
        if (error != null) {
            Text(
                stringResource(error).withJapaneseLineBreaks(), Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                colors.ink, style = MaterialTheme.typography.titleMedium
            )
            TextAction(stringResource(Res.string.action_retry), onRetry, Modifier.offset(x = (-12).dp))
        }
        Column(Modifier.fillMaxWidth().onFocusChanged { typing = it.hasFocus }, content = content)
    }
}

/** More about the line above it, unfolded in place. */
@Composable
fun ColumnScope.OpenBelow(open: Boolean, content: @Composable () -> Unit) {
    val still = ZennyTheme.reducedMotion
    AnimatedVisibility(
        open,
        enter = expandVertically(if (still) snap() else tween(420, easing = InkMotion.Slide), Alignment.Top) + fadeIn(if (still) snap() else tween(280, 100)),
        exit = shrinkVertically(if (still) snap() else tween(320, easing = InkMotion.Slide), Alignment.Top) + fadeOut(if (still) snap() else tween(140))
    ) { content() }
}
