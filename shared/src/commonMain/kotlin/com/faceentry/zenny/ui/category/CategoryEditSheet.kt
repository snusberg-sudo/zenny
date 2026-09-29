package com.faceentry.zenny.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.toArgbLong
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_cancel
import zenny.shared.generated.resources.action_save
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(colors.surfaceVariant, RoundedCornerShape(16.dp))
                    .then(if (error != null) Modifier.border(1.5.dp, colors.error, RoundedCornerShape(16.dp)) else Modifier)
                .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.category_edit_name),
                        style = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                        color = colors.onSurfaceMuted
                    )
                    Spacer(Modifier.height(1.dp))
                    BasicTextField(
                        state = name,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = TextStyle(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        ),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (error != null) {
                Text(
                    text = stringResource(error),
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.error,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                )
            }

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
                CategoryIconOptions.forEach { iconName ->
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

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SheetButton(
                    label = stringResource(Res.string.action_cancel),
                    background = colors.surfaceVariant,
                    foreground = colors.onSurface,
                    onClick = onDismiss,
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
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(
        text = text,
        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
        color = ZennyTheme.colors.onSurfaceVariant,
        modifier = Modifier.padding(top = 20.dp, bottom = 10.dp)
    )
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