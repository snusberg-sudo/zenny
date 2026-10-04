package com.faceentry.zenny.ui.recurring

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.faceentry.zenny.data.domain.Frequency
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.ui.components.AmountBlock
import com.faceentry.zenny.ui.components.CategoryTile
import com.faceentry.zenny.ui.components.DateRow
import com.faceentry.zenny.ui.components.FormHeader
import com.faceentry.zenny.ui.components.HeaderAction
import com.faceentry.zenny.ui.components.InlineError
import com.faceentry.zenny.ui.components.PaymentTile
import com.faceentry.zenny.ui.components.SaveBar
import com.faceentry.zenny.ui.components.SectionLabel
import com.faceentry.zenny.ui.components.Segment
import com.faceentry.zenny.ui.components.SegmentedControl
import com.faceentry.zenny.ui.components.SheetTextField
import com.faceentry.zenny.ui.components.TileGrid
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.fullDate
import com.faceentry.zenny.ui.components.transactionTypeSegments
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.transaction.AmountKey
import com.faceentry.zenny.ui.transaction.AmountKeypad
import com.faceentry.zenny.ui.transaction.KEYPAD_HEIGHT
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_cancel
import zenny.shared.generated.resources.action_delete
import zenny.shared.generated.resources.expense_category
import zenny.shared.generated.resources.expense_err_amount
import zenny.shared.generated.resources.expense_no_categories
import zenny.shared.generated.resources.expense_no_payment_methods
import zenny.shared.generated.resources.expense_payment_method
import zenny.shared.generated.resources.expense_save_changes
import zenny.shared.generated.resources.ic_account_balance
import zenny.shared.generated.resources.ic_autorenew
import zenny.shared.generated.resources.ic_delete
import zenny.shared.generated.resources.ic_notifications
import zenny.shared.generated.resources.ic_storefront
import zenny.shared.generated.resources.income_no_categories
import zenny.shared.generated.resources.income_received_in
import zenny.shared.generated.resources.recurring_active
import zenny.shared.generated.resources.recurring_active_desc
import zenny.shared.generated.resources.recurring_delete_body
import zenny.shared.generated.resources.recurring_delete_title
import zenny.shared.generated.resources.recurring_edit_title
import zenny.shared.generated.resources.recurring_first_charge
import zenny.shared.generated.resources.recurring_first_payment
import zenny.shared.generated.resources.recurring_frequency
import zenny.shared.generated.resources.recurring_name
import zenny.shared.generated.resources.recurring_name_placeholder_expense
import zenny.shared.generated.resources.recurring_name_placeholder_income
import zenny.shared.generated.resources.recurring_new_title
import zenny.shared.generated.resources.recurring_next_charge
import zenny.shared.generated.resources.recurring_next_payment
import zenny.shared.generated.resources.recurring_remind
import zenny.shared.generated.resources.recurring_remind_desc
import zenny.shared.generated.resources.recurring_save_expense
import zenny.shared.generated.resources.recurring_save_income

@Composable
fun RecurringEditScreen(
    state: RecurringEditUiState,
    name: TextFieldState,
    onClose: () -> Unit,
    onOpenKeypad: () -> Unit,
    onCloseKeypad: () -> Unit,
    onKey: (AmountKey) -> Unit,
    onSelectType: (TransactionType) -> Unit,
    onSelectFrequency: (Frequency) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectPaymentMethod: (String) -> Unit,
    onOpenDatePicker: () -> Unit,
    onRemindChange: (Boolean) -> Unit,
    onActiveChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.colors
    val focusManager = LocalFocusManager.current
    val closeKeypadOnFocus = Modifier.onFocusChanged { if (it.hasFocus) onCloseKeypad() }

    Box(modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            FormHeader(
                title = if (state.isEditing) Res.string.recurring_edit_title else Res.string.recurring_new_title,
                onClose = onClose,
                action = HeaderAction(Res.drawable.ic_delete, Res.string.action_delete, onDelete).takeIf { state.isEditing }
            )

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = if (state.keypadOpen) KEYPAD_HEIGHT else 24.dp)
            ) {
                if (!state.isEditing) {
                    SegmentedControl(
                        segments = transactionTypeSegments(),
                        selected = state.type,
                        onSelect = onSelectType,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 16.dp)
                    )
                }

                AmountBlock(
                    amountYen = state.amountYen,
                    isIncome = state.isIncome,
                    keypadOpen = state.keypadOpen,
                    hasError = state.saveError == Res.string.expense_err_amount,
                    onClick = {
                        focusManager.clearFocus()
                        onOpenKeypad()
                    }
                )

                SectionLabel(stringResource(Res.string.recurring_frequency))
                SegmentedControl(
                    segments = frequencySegments(state.frequency),
                    selected = state.frequency,
                    onSelect = onSelectFrequency,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SheetTextField(
                        caption = stringResource(Res.string.recurring_name),
                        state = name,
                        placeholder = stringResource(
                            if (state.isIncome) Res.string.recurring_name_placeholder_income
                            else Res.string.recurring_name_placeholder_expense
                        ),
                        leadingIcon = if (state.isIncome) Res.drawable.ic_account_balance else Res.drawable.ic_storefront,
                        modifier = closeKeypadOnFocus
                    )
                    DateRow(
                        caption = stringResource(
                            when {
                                state.isEditing -> if (state.isIncome) Res.string.recurring_next_payment else Res.string.recurring_next_charge
                                else -> if (state.isIncome) Res.string.recurring_first_payment else Res.string.recurring_first_charge
                            }
                        ),
                        label = state.date.fullDate(dateStyle()),
                        onClick = {
                            focusManager.clearFocus()
                            onOpenDatePicker()
                        }
                    )
                }

                SectionLabel(stringResource(Res.string.expense_category))
                TileGrid(
                    items = state.categories,
                    loading = state.categoriesLoading,
                    emptyText = (if (state.isIncome) Res.string.income_no_categories else Res.string.expense_no_categories)
                        .takeIf { state.loadError == null }
                ) { category, rowModifier ->
                    CategoryTile(category, category.id == state.categoryId, { onSelectCategory(category.id) }, rowModifier)
                }

                SectionLabel(stringResource(if (state.isIncome) Res.string.income_received_in else Res.string.expense_payment_method))
                TileGrid(
                    items = state.paymentMethods,
                    loading = state.paymentMethodsLoading,
                    emptyText = Res.string.expense_no_payment_methods.takeIf { state.loadError == null }
                ) { method, rowModifier ->
                    PaymentTile(method, method.id == state.paymentMethodId, { onSelectPaymentMethod(method.id) }, rowModifier)
                }

                if (state.loadError != null) {
                    InlineError(state.loadError, onRetry)
                }

                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SwitchRow(
                        icon = Res.drawable.ic_notifications,
                        title = stringResource(Res.string.recurring_remind),
                        subtitle = stringResource(Res.string.recurring_remind_desc).withJapaneseLineBreaks(),
                        checked = state.remind,
                        onCheckedChange = onRemindChange
                    )
                    if (state.isEditing) {
                        SwitchRow(
                            icon = Res.drawable.ic_autorenew,
                            title = stringResource(Res.string.recurring_active),
                            subtitle = stringResource(Res.string.recurring_active_desc).withJapaneseLineBreaks(),
                            checked = state.active,
                            onCheckedChange = onActiveChange
                        )
                    }
                }
            }

            if (!state.keypadOpen) {
                SaveBar(
                    label = when {
                        state.isEditing -> Res.string.expense_save_changes
                        state.isIncome -> Res.string.recurring_save_income
                        else -> Res.string.recurring_save_expense
                    },
                    saving = state.saving,
                    error = state.saveError,
                    onSave = onSave
                )
            }
        }

        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = state.keypadOpen,
            onBackCompleted = onCloseKeypad
        )

        AnimatedVisibility(
            visible = state.keypadOpen,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(220)) { it },
            exit = slideOutVertically(tween(180)) { it }
        ) {
            AmountKeypad(onKey = onKey, onDone = onCloseKeypad)
        }
    }

    if (state.deleteConfirmOpen) {
        AlertDialog(
            onDismissRequest = onDismissDelete,
            containerColor = colors.surface,
            title = {
                Text(
                    text = stringResource(Res.string.recurring_delete_title),
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                    color = colors.onSurface
                )
            },
            text = {
                Text(
                    text = stringResource(Res.string.recurring_delete_body).withJapaneseLineBreaks(),
                    style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmDelete) {
                    Text(stringResource(Res.string.action_delete), color = colors.error, fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDelete) {
                    Text(stringResource(Res.string.action_cancel), color = colors.onSurfaceVariant, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

/** Weekly, Monthly, Yearly as in the prototype; Daily only shows for one the backend already has. */
private fun frequencySegments(current: Frequency): List<Segment<Frequency>> =
    listOfNotNull(Frequency.Daily.takeIf { current == it }, Frequency.Weekly, Frequency.Monthly, Frequency.Yearly)
        .map { Segment(it, it.label) }

@Composable
private fun SwitchRow(
    icon: DrawableResource,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = ZennyTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ZennyTheme.shapes.Medium)
            .background(colors.surfaceVariant)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = colors.onSurfaceMuted,
            modifier = Modifier.size(21.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                color = colors.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onSurfaceMuted
            )
        }
        // The row handles the toggle, so the switch itself is display-only.
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary,
                uncheckedThumbColor = colors.onSurfaceMuted,
                uncheckedTrackColor = colors.surface,
                uncheckedBorderColor = colors.outline
            )
        )
    }
}
