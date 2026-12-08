package com.faceentry.zenny.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_close
import zenny.shared.generated.resources.ic_line_close

/** A full screen opened over the tabs: a × at the top, [content] that scrolls, and [bottom] that stays. */
@Composable
fun OverlayPage(onClose: () -> Unit, bottom: @Composable ColumnScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets(bottom = 24.dp)))
        .padding(horizontal = 20.dp)
) {
    Row(Modifier.fillMaxWidth().height(44.dp), Arrangement.End) { CloseButton(onClose, Modifier.offset(x = 12.dp)) }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp), content = content)
    bottom()
}

@Composable
fun CloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) = Box(modifier.size(44.dp).quietClick(onClick = onClick), Alignment.Center) {
    Icon(painterResource(Res.drawable.ic_line_close), stringResource(Res.string.action_close), Modifier.size(20.dp), ZennyTheme.graphite.ink)
}

/** The tile at the top of a purchase or bill. [outlined] while it is unpaid; [filled] once it just has been. */
@Composable
fun MarkTile(icon: DrawableResource, outlined: Boolean = false, filled: Boolean = false) {
    val colors = ZennyTheme.graphite
    val shape = RoundedCornerShape(16.dp)
    Swap(filled, Modifier.padding(top = 14.dp, bottom = 18.dp), blurDp = 0f) { ink ->
        Box(
            Modifier
                .size(56.dp)
                .background(if (ink) colors.ink else if (outlined) colors.paper else colors.tile, shape)
                .then(if (outlined && !ink) Modifier.border(1.5.dp, colors.rest, shape) else Modifier),
            Alignment.Center
        ) { Icon(painterResource(icon), null, Modifier.size(26.dp), if (ink) colors.paper else colors.ink) }
    }
}

@Composable
fun PageTitle(text: String) = Text(
    text,
    Modifier.padding(top = 8.dp, bottom = 2.dp).semantics { heading() },
    ZennyTheme.graphite.ink,
    style = MaterialTheme.typography.headlineMedium
)

/** A line across, then a name on the left and its value on the right. */
@Composable
fun FactRow(label: String, value: String) = Column {
    val colors = ZennyTheme.graphite
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    Row(
        Modifier.fillMaxWidth().padding(vertical = 13.dp).semantics(mergeDescendants = true) { },
        Arrangement.spacedBy(20.dp)
    ) {
        Text(label, color = colors.soft, style = MaterialTheme.typography.bodyLarge)
        Text(
            value, Modifier.weight(1f), colors.ink,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight(650)), textAlign = TextAlign.End
        )
    }
}
