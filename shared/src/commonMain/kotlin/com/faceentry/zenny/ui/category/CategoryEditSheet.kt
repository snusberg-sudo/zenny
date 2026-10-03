package com.faceentry.zenny.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.ui.components.SheetActions
import com.faceentry.zenny.ui.components.SheetLabel
import com.faceentry.zenny.ui.components.SheetTextField
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.toArgbLong
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.category_colour_option
import zenny.shared.generated.resources.category_edit_colour
import zenny.shared.generated.resources.category_edit_icon
import zenny.shared.generated.resources.category_edit_name
import zenny.shared.generated.resources.category_edit_title
import zenny.shared.generated.resources.category_new_title
import zenny.shared.generated.resources.ic_check

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryEditSheet(
    name: TextFieldState,
    draft: CategoryDraft,
    saving: Boolean,
    error: StringResource?,
    onColorChange: (Long) -> Unit,
    onIconChange: (String) -> Unit,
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
    val draftColor = Color(draft.colorArgb)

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
                        .background(draftColor.categoryTint(colors.isDark), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(categoryIcon(draft.iconName)),
                        contentDescription = null,
                        tint = draftColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = stringResource(
                        if (draft.isNew) Res.string.category_new_title else Res.string.category_edit_title
                    ),
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                    color = colors.onSurface
                )
            }

            SheetTextField(
                caption = stringResource(Res.string.category_edit_name),
                state = name,
                error = error
            )

            SheetLabel(stringResource(Res.string.category_edit_colour))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CategorySwatches.all.forEachIndexed { swatchIndex, swatch ->
                    val argb = swatch.toArgbLong()
                    val selected = argb == draft.colorArgb
                    val swatchLabel = stringResource(Res.string.category_colour_option, swatchIndex + 1)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .then(
                                if (selected) Modifier.border(2.5.dp, colors.onSurface, RoundedCornerShape(13.dp))
                                else Modifier
                            )
                            .background(swatch, RoundedCornerShape(13.dp))
                            .clip(RoundedCornerShape(13.dp))
                            .semantics { contentDescription = swatchLabel }
                            .selectable(selected = selected, role = Role.RadioButton) { onColorChange(argb) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_check),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            SheetLabel(stringResource(Res.string.category_edit_icon))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                categoryIconOptions(draft.type).forEach { iconName ->
                    val selected = iconName == draft.iconName
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(
                                if (selected) colors.primarySoft else Color.Transparent,
                                RoundedCornerShape(14.dp)
                            )
                            .border(
                                width = 1.5.dp,
                                color = if (selected) colors.primary else colors.outline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .semantics { contentDescription = iconName.replace('_', ' ') }
                            .selectable(selected = selected, role = Role.RadioButton) { onIconChange(iconName) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(categoryIcon(iconName)),
                            contentDescription = null,
                            tint = if (selected) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            SheetActions(saving = saving, onCancel = onDismiss, onSave = onSave)
        }
    }
}
