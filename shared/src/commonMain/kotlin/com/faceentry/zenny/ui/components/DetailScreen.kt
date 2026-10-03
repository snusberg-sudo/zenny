package com.faceentry.zenny.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_back
import zenny.shared.generated.resources.action_retry
import zenny.shared.generated.resources.ic_add
import zenny.shared.generated.resources.ic_arrow_back

/** Top bar of a screen opened on top of Settings: back, title, add. */
@Composable
fun DetailHeader(
    title: String,
    addDescription: String,
    onBack: () -> Unit,
    onAdd: () -> Unit
) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        HeaderIconButton(Res.drawable.ic_arrow_back, stringResource(Res.string.action_back), colors.onSurface, onBack)

        Text(
            text = title,
            style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold),
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )

        HeaderIconButton(Res.drawable.ic_add, addDescription, colors.onSurfaceVariant, onAdd)
    }
}

@Composable
private fun HeaderIconButton(
    icon: DrawableResource,
    description: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
}

/** Full-screen "couldn't load" message with a Retry pill. */
@Composable
fun LoadError(message: StringResource, onRetry: () -> Unit) {
    val colors = ZennyTheme.colors

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 34.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(message).withJapaneseLineBreaks(),
            style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .height(44.dp)
                .clip(ZennyTheme.shapes.Pill)
                .background(colors.primarySoft)
                .clickable(role = Role.Button, onClick = onRetry)
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(Res.string.action_retry),
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                color = colors.primary
            )
        }
    }
}
