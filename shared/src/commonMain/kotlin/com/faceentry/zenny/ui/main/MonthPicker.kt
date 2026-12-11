package com.faceentry.zenny.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.faceentry.zenny.ui.components.SwapText
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.monthYear
import com.faceentry.zenny.ui.components.quietClick
import com.faceentry.zenny.ui.components.shortMonthName
import com.faceentry.zenny.ui.components.yearLabel
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.transaction.TextAction
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_cancel
import zenny.shared.generated.resources.ic_line_back
import zenny.shared.generated.resources.ic_line_forward
import zenny.shared.generated.resources.main_next_year
import zenny.shared.generated.resources.main_previous_year
import zenny.shared.generated.resources.main_this_month

/** Quiet month-and-year grid bounded to [firstMonth]..[currentMonth]. */
@Composable
internal fun MonthPickerDialog(
    selected: LocalDate,
    firstMonth: LocalDate,
    currentMonth: LocalDate,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ZennyTheme.graphite
    val style = dateStyle()
    var year by remember(selected) { mutableIntStateOf(selected.year) }
    val shape = RoundedCornerShape(20.dp)
    val cellShape = RoundedCornerShape(12.dp)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(colors.paper)
                .border(1.dp, colors.line, shape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                YearArrow(
                    icon = Res.drawable.ic_line_back,
                    label = stringResource(Res.string.main_previous_year),
                    enabled = year > firstMonth.year,
                    onClick = { year -= 1 }
                )
                Box(Modifier.weight(1f), Alignment.Center) {
                    SwapText(
                        yearLabel(year, style),
                        Modifier.semantics { heading() },
                        MaterialTheme.typography.titleLarge,
                        colors.ink,
                        alignment = Alignment.Center
                    )
                }
                YearArrow(
                    icon = Res.drawable.ic_line_forward,
                    label = stringResource(Res.string.main_next_year),
                    enabled = year < currentMonth.year,
                    onClick = { year += 1 }
                )
            }

            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in 0 until 4) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (col in 0 until 3) {
                            val monthNumber = row * 3 + col + 1
                            val cellMonth = LocalDate(year, monthNumber, 1)
                            val enabled = cellMonth in firstMonth..currentMonth
                            val isSelected = cellMonth == selected
                            val isCurrent = cellMonth == currentMonth
                            val announcement = cellMonth.monthYear(style)
                            val bg = when {
                                isSelected -> colors.ink
                                enabled -> colors.tile
                                else -> Color.Transparent
                            }
                            val fg = when {
                                isSelected -> colors.paper
                                enabled -> colors.ink
                                else -> colors.soft.copy(alpha = 0.35f)
                            }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(cellShape)
                                    .background(bg)
                                    .then(if (isCurrent && !isSelected) Modifier.border(1.5.dp, colors.ink, cellShape) else Modifier)
                                    .semantics { contentDescription = announcement }
                                    .selectable(
                                        selected = isSelected,
                                        enabled = enabled,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        role = Role.RadioButton,
                                        onClick = { onPick(cellMonth) }
                                    ),
                                Alignment.Center
                            ) {
                                Text(
                                    cellMonth.shortMonthName(style),
                                    color = fg,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (isSelected || isCurrent) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (selected != currentMonth) {
                    TextAction(stringResource(Res.string.main_this_month), { onPick(currentMonth) })
                }
                Spacer(Modifier.weight(1f))
                TextAction(stringResource(Res.string.action_cancel), onDismiss)
            }
        }
    }
}

@Composable
private fun YearArrow(icon: DrawableResource, label: String, enabled: Boolean, onClick: () -> Unit) = Box(
    Modifier.size(44.dp).quietClick(enabled = enabled, onClick = onClick),
    Alignment.Center
) {
    Icon(painterResource(icon), label, Modifier.size(18.dp).alpha(if (enabled) 1f else .25f), ZennyTheme.graphite.ink)
}
