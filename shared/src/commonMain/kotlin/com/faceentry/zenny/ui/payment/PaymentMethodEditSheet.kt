package com.faceentry.zenny.ui.payment

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.ui.components.SheetActions
import com.faceentry.zenny.ui.components.SheetLabel
import com.faceentry.zenny.ui.components.SheetTextField
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.payment_method_edit_name
import zenny.shared.generated.resources.payment_method_edit_note
import zenny.shared.generated.resources.payment_method_edit_title
import zenny.shared.generated.resources.payment_method_edit_type
import zenny.shared.generated.resources.payment_method_make_default
import zenny.shared.generated.resources.payment_method_make_default_desc
import zenny.shared.generated.resources.payment_method_new_title
import zenny.shared.generated.resources.payment_method_note_placeholder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentMethodEditSheet(
    name: TextFieldState,
    note: TextFieldState,
    draft: PaymentMethodDraft,
    saving: Boolean,
    error: StringResource?,
    onTypeChange: (PaymentType) -> Unit,
    onDefaultChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val colors = ZennyTheme.colors
    // While a save is in flight the sheet can't be swiped away; the ViewModel ignores dismissals too.
    val currentSaving by rememberUpdatedState(saving)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !currentSaving }
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = ZennyTheme.shapes.Sheet
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp),
                modifier = Modifier.padding(bottom = 18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(colors.surfaceVariant, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(draft.type.icon),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = stringResource(
                        if (draft.isNew) Res.string.payment_method_new_title else Res.string.payment_method_edit_title
                    ),
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                    color = colors.onSurface
                )
            }

            SheetTextField(
                caption = stringResource(Res.string.payment_method_edit_name),
                state = name,
                error = error
            )
            Spacer(Modifier.height(10.dp))
            SheetTextField(
                caption = stringResource(Res.string.payment_method_edit_note),
                state = note,
                placeholder = stringResource(Res.string.payment_method_note_placeholder)
            )

            SheetLabel(stringResource(Res.string.payment_method_edit_type))
            // Six types: two rows of three keeps each label on one line.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentType.entries.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { type ->
                            TypeOption(
                                type = type,
                                selected = type == draft.type,
                                onSelect = { onTypeChange(type) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            DefaultToggle(
                checked = draft.makeDefault,
                // The current default can't be switched off, only handed to another method.
                enabled = !draft.lockedDefault,
                onCheckedChange = onDefaultChange
            )

            SheetActions(saving = saving, onCancel = onDismiss, onSave = onSave)
        }
    }
}

@Composable
private fun TypeOption(
    type: PaymentType,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors

    Column(
        modifier = modifier
            .height(64.dp)
            .background(if (selected) colors.primarySoft else Color.Transparent, ZennyTheme.shapes.Tile)
            .border(1.5.dp, if (selected) colors.primary else colors.outline, ZennyTheme.shapes.Tile)
            .clip(ZennyTheme.shapes.Tile)
            // The label below is the accessible name, so no separate contentDescription.
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        Icon(
            painter = painterResource(type.icon),
            contentDescription = null,
            tint = if (selected) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = stringResource(type.label),
            style = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DefaultToggle(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier
            .padding(top = 20.dp)
            .fillMaxWidth()
            .clip(ZennyTheme.shapes.Medium)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.payment_method_make_default),
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(Res.string.payment_method_make_default_desc).withJapaneseLineBreaks(),
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurfaceMuted
            )
        }
        // The row handles the toggle, so the switch itself is display-only.
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary,
                uncheckedThumbColor = colors.onSurfaceMuted,
                uncheckedTrackColor = colors.surfaceVariant,
                uncheckedBorderColor = colors.outline,
                disabledCheckedThumbColor = colors.onPrimary,
                disabledCheckedTrackColor = colors.primary.copy(alpha = 0.5f)
            )
        )
    }
}
