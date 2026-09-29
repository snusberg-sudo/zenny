package com.faceentry.zenny.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun AuthField(
    caption: String,
    leadingIcon: DrawableResource,
    hasError: Boolean,
    endPadding: Dp,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    field: @Composable () -> Unit
) {
    val colors = ZennyTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ZennyTheme.spacing.fieldHeight)
            .background(colors.surface, ZennyTheme.shapes.Field)
            .border(
                width = 1.5.dp,
                color = if (hasError) colors.error else colors.outline,
                shape = ZennyTheme.shapes.Field
            )
            .padding(start = 16.dp, end = endPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Icon(
            painter = painterResource(leadingIcon),
            contentDescription = null,
            tint = colors.onSurfaceMuted,
            modifier = Modifier.size(21.dp)
        )

        Column(Modifier.weight(1f)) {
            Text(
                text = caption.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceMuted
            )
            Spacer(Modifier.height(2.dp))
            field()
        }

        trailing?.invoke()
    }
}