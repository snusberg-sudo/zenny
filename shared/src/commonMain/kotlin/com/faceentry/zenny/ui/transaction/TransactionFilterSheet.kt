package com.faceentry.zenny.ui.transaction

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.ui.category.composeColor
import com.faceentry.zenny.ui.category.ink
import com.faceentry.zenny.ui.category.tint
import com.faceentry.zenny.ui.components.SheetLabel
import com.faceentry.zenny.ui.payment.icon
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_cancel
import zenny.shared.generated.resources.action_ok
import zenny.shared.generated.resources.filter_amount
import zenny.shared.generated.resources.filter_category
import zenny.shared.generated.resources.filter_date
import zenny.shared.generated.resources.filter_max
import zenny.shared.generated.resources.filter_min
import zenny.shared.generated.resources.filter_payment
import zenny.shared.generated.resources.filter_range_3months
import zenny.shared.generated.resources.filter_range_all
import zenny.shared.generated.resources.filter_range_custom
import zenny.shared.generated.resources.filter_range_month
import zenny.shared.generated.resources.filter_range_pick
import zenny.shared.generated.resources.filter_reset
import zenny.shared.generated.resources.filter_show_many
import zenny.shared.generated.resources.filter_show_one
import zenny.shared.generated.resources.filter_title

/** Digits only, and no more than the Add transaction keypad allows. */
private val AmountInput = InputTransformation.maxLength(8).then {
    if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
}

/** Changes apply as they're made, so the button shows the live count and just closes the sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFilterSheet(
    filter: TransactionFilter,
    categories: List<Category>,
    paymentMethods: List<PaymentMethod>,
    minAmount: TextFieldState,
    maxAmount: TextFieldState,
    shownCount: Int,
    onToggleCategory: (String) -> Unit,
    onTogglePaymentMethod: (String) -> Unit,
    onSelectRange: (DateRange) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ZennyTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = ZennyTheme.shapes.Sheet
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.filter_title),
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(Res.string.filter_reset),
                    style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (filter.isActive) colors.primary else colors.onSurfaceMuted,
                    modifier = Modifier
                        .clip(ZennyTheme.shapes.Small)
                        .clickable(enabled = filter.isActive, role = Role.Button, onClick = onReset)
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
            }

            if (categories.isNotEmpty()) {
                SheetLabel(stringResource(Res.string.filter_category))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { category ->
                        CategoryFilterChip(category, category.id in filter.categoryIds) { onToggleCategory(category.id) }
                    }
                }
            }

            if (paymentMethods.isNotEmpty()) {
                SheetLabel(stringResource(Res.string.filter_payment))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    paymentMethods.forEach { method ->
                        PaymentFilterChip(method, method.id in filter.paymentMethodIds) { onTogglePaymentMethod(method.id) }
                    }
                }
            }

            SheetLabel(stringResource(Res.string.filter_date))
            RangeSelector(filter.range, onSelectRange)

            SheetLabel(stringResource(Res.string.filter_amount))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AmountBox(minAmount, stringResource(Res.string.filter_min), Modifier.weight(1f))
                Box(Modifier.width(12.dp).height(2.dp).background(colors.outline, RoundedCornerShape(1.dp)))
                AmountBox(maxAmount, stringResource(Res.string.filter_max), Modifier.weight(1f))
            }

            Box(
                modifier = Modifier
                    .padding(top = 22.dp)
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(ZennyTheme.shapes.Pill)
                    .background(colors.primary)
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (shownCount == 1) stringResource(Res.string.filter_show_one)
                    else stringResource(Res.string.filter_show_many, shownCount),
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
                    color = colors.onPrimary
                )
            }
        }
    }
}

@Composable
private fun CategoryFilterChip(category: Category, selected: Boolean, onToggle: () -> Unit) {
    val colors = ZennyTheme.colors

    FilterChipBox(
        selected = selected,
        selectedBackground = category.composeColor.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
        onToggle = onToggle
    ) {
        Box(Modifier.size(7.dp).background(category.composeColor, RoundedCornerShape(4.dp)))
        Text(
            text = category.name,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = if (selected) category.ink(colors.isDark) else colors.onSurfaceVariant
        )
    }
}

@Composable
private fun PaymentFilterChip(method: PaymentMethod, selected: Boolean, onToggle: () -> Unit) {
    val colors = ZennyTheme.colors
    val foreground = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant

    FilterChipBox(selected = selected, selectedBackground = colors.primaryContainer, onToggle = onToggle) {
        Icon(
            painter = painterResource(method.type.icon),
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = method.name,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = foreground
        )
    }
}

@Composable
private fun FilterChipBox(
    selected: Boolean,
    selectedBackground: Color,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = ZennyTheme.colors
    val shape = RoundedCornerShape(10.dp)

    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(if (selected) selectedBackground else Color.Transparent, shape)
            .border(1.dp, if (selected) Color.Transparent else colors.outline, shape)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        content()
    }
}

@Composable
private fun RangeSelector(selected: DateRange, onSelect: (DateRange) -> Unit) {
    val colors = ZennyTheme.colors
    val options: List<Pair<DateRange, StringResource>> = listOf(
        DateRange.AllTime to Res.string.filter_range_all,
        DateRange.ThisMonth to Res.string.filter_range_month,
        DateRange.LastThreeMonths to Res.string.filter_range_3months,
        DateRange.Custom to Res.string.filter_range_custom
    )

    Row(
        Modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant, ZennyTheme.shapes.Pill)
            .padding(4.dp)
    ) {
        options.forEach { (range, label) ->
            val isSelected = range == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(ZennyTheme.shapes.Pill)
                    .background(if (isSelected) colors.surface else Color.Transparent)
                    // Custom stays tappable while selected, to pick different dates.
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(range) }),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(label),
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AmountBox(state: TextFieldState, placeholder: String, modifier: Modifier) {
    val colors = ZennyTheme.colors
    val textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)

    BasicTextField(
        state = state,
        inputTransformation = AmountInput,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = textStyle,
        cursorBrush = SolidColor(colors.primary),
        modifier = modifier
            .height(50.dp)
            .background(colors.surfaceVariant, RoundedCornerShape(14.dp))
            .semantics { contentDescription = placeholder },
        decorator = { field ->
            Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (state.text.isEmpty()) {
                    Text(placeholder, style = textStyle.copy(color = colors.onSurfaceMuted))
                }
                field()
            }
        }
    )
}

/** Both ends inclusive; the future is off limits, as when adding a transaction. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionRangePicker(
    start: LocalDate?,
    end: LocalDate?,
    today: LocalDate,
    onPick: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ZennyTheme.colors
    val todayMillis = today.toPickerMillis()
    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = start?.toPickerMillis(),
        initialSelectedEndDateMillis = end?.toPickerMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
            override fun isSelectableYear(year: Int) = year <= today.year
        }
    )
    val pickerColors = DatePickerDefaults.colors(
        containerColor = colors.surface,
        selectedDayContainerColor = colors.primary,
        selectedDayContentColor = colors.onPrimary,
        dayInSelectionRangeContainerColor = colors.primaryContainer,
        dayInSelectionRangeContentColor = colors.onPrimaryContainer,
        todayDateBorderColor = colors.primary,
        todayContentColor = colors.primary
    )
    val startMillis = pickerState.selectedStartDateMillis
    // A single tapped day is a one-day range.
    val endMillis = pickerState.selectedEndDateMillis ?: startMillis

    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = pickerColors,
        confirmButton = {
            TextButton(
                enabled = startMillis != null,
                onClick = {
                    if (startMillis != null && endMillis != null) {
                        onPick(startMillis.pickerMillisToDate(), endMillis.pickerMillisToDate())
                    }
                }
            ) {
                Text(stringResource(Res.string.action_ok), color = colors.primary, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_cancel), color = colors.onSurfaceVariant, fontWeight = FontWeight.Bold)
            }
        }
    ) {
        DateRangePicker(
            state = pickerState,
            colors = pickerColors,
            title = {
                Text(
                    text = stringResource(Res.string.filter_range_pick),
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                )
            },
            modifier = Modifier.weight(1f)
        )
    }
}
