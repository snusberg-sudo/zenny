package com.faceentry.zenny.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_cancel
import zenny.shared.generated.resources.action_save

/** Filled single-line field used in edit sheets: small caption above the text, error shown below. */
@Composable
fun SheetTextField(
    caption: String,
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: StringResource? = null,
    leadingIcon: DrawableResource? = null
) {
    val colors = ZennyTheme.colors

    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(colors.surfaceVariant, RoundedCornerShape(16.dp))
                .then(if (error != null) Modifier.border(1.5.dp, colors.error, RoundedCornerShape(16.dp)) else Modifier)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    painter = painterResource(leadingIcon),
                    contentDescription = null,
                    tint = colors.onSurfaceMuted,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = caption,
                    style = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                    color = colors.onSurfaceMuted
                )
                Spacer(Modifier.height(1.dp))
                val textStyle = TextStyle(fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                BasicTextField(
                    state = state,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier.fillMaxWidth(),
                    decorator = { field ->
                        if (placeholder != null && state.text.isEmpty()) {
                            Text(placeholder, style = textStyle.copy(color = colors.onSurfaceMuted))
                        }
                        field()
                    }
                )
            }
        }

        if (error != null) {
            Text(
                text = stringResource(error).withJapaneseLineBreaks(),
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = colors.error,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )
        }
    }
}

@Composable
fun SheetLabel(text: String) {
    Text(
        text = text,
        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
        color = ZennyTheme.colors.onSurfaceVariant,
        modifier = Modifier.padding(top = 20.dp, bottom = 10.dp)
    )
}

/** Cancel + Save row at the bottom of an edit sheet. Save is disabled while [saving]. */
@Composable
fun SheetActions(saving: Boolean, onCancel: () -> Unit, onSave: () -> Unit) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SheetButton(
            label = stringResource(Res.string.action_cancel),
            background = colors.surfaceVariant,
            foreground = colors.onSurface,
            onClick = onCancel,
            modifier = Modifier.weight(1f)
        )
        SheetButton(
            label = stringResource(Res.string.action_save),
            background = colors.primary,
            foreground = colors.onPrimary,
            onClick = onSave,
            enabled = !saving,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SheetButton(
    label: String,
    background: Color,
    foreground: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .alpha(if (enabled) 1f else 0.6f)
            .background(background, ZennyTheme.shapes.Pill)
            .clip(ZennyTheme.shapes.Pill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
            color = foreground
        )
    }
}
