package com.faceentry.zenny.ui.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import com.faceentry.zenny.data.domain.Frequency
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.ui.components.ChipRow
import com.faceentry.zenny.ui.components.InkField
import com.faceentry.zenny.ui.components.InkSwitch
import com.faceentry.zenny.ui.components.MainButton
import com.faceentry.zenny.ui.components.OverlayPage
import com.faceentry.zenny.ui.components.PageTitle
import com.faceentry.zenny.ui.components.QuietButton
import com.faceentry.zenny.ui.components.Segments
import com.faceentry.zenny.ui.components.YenInput
import com.faceentry.zenny.ui.components.YenOutput
import com.faceentry.zenny.ui.components.bleed
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.transaction.DateField
import com.faceentry.zenny.ui.transaction.TextAction
import com.faceentry.zenny.ui.transaction.TransactionDatePicker
import kotlinx.coroutines.flow.drop
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.action_retry
import zenny.shared.generated.resources.bill_amount
import zenny.shared.generated.resources.bill_bill
import zenny.shared.generated.resources.bill_delete
import zenny.shared.generated.resources.bill_edit
import zenny.shared.generated.resources.bill_edit_income
import zenny.shared.generated.resources.bill_first
import zenny.shared.generated.resources.bill_name
import zenny.shared.generated.resources.bill_new
import zenny.shared.generated.resources.bill_new_income
import zenny.shared.generated.resources.bill_next
import zenny.shared.generated.resources.bill_often
import zenny.shared.generated.resources.bill_pause
import zenny.shared.generated.resources.expense_no_categories
import zenny.shared.generated.resources.expense_no_payment_methods
import zenny.shared.generated.resources.expense_save_changes
import zenny.shared.generated.resources.income_no_categories
import zenny.shared.generated.resources.main_adding
import zenny.shared.generated.resources.main_category
import zenny.shared.generated.resources.main_income
import zenny.shared.generated.resources.main_mark_paid
import zenny.shared.generated.resources.main_mark_received
import zenny.shared.generated.resources.main_paid_into
import zenny.shared.generated.resources.main_paid_with
import zenny.shared.generated.resources.main_saving
import zenny.shared.generated.resources.bill_add
import zenny.shared.generated.resources.recurring_freq_daily
import zenny.shared.generated.resources.recurring_freq_monthly
import zenny.shared.generated.resources.recurring_freq_weekly
import zenny.shared.generated.resources.recurring_freq_yearly
import zenny.shared.generated.resources.recurring_name_placeholder_expense
import zenny.shared.generated.resources.recurring_name_placeholder_income
import kotlin.time.Clock

class BillActions(
    val onClose: () -> Unit = {},
    val onType: (TransactionType) -> Unit = {},
    val onCategory: (String) -> Unit = {},
    val onPayment: (String) -> Unit = {},
    val onFrequency: (Frequency) -> Unit = {},
    val onDate: () -> Unit = {},
    val onActive: (Boolean) -> Unit = {},
    val onMark: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onSave: () -> Unit = {}
)

/** With [id] the form edits that bill or salary. [onMark] gets the date that can be marked as paid or received. */
@Composable
fun RecurringEditRoute(id: String?, income: Boolean, onClose: () -> Unit, onMark: (String, LocalDate) -> Unit) {
    val container = LocalAppContainer.current
    val vm = viewModel {
        RecurringEditViewModel(
            container.recurringRepository, container.categoryRepository, container.paymentMethodRepository, container.undoCenter, id, income
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val focus = LocalFocusManager.current

    LaunchedEffect(state.saved) {
        val due = state.opensDue
        if (state.saved) if (id != null && due != null) onMark(id, due) else onClose()
    }
    LaunchedEffect(vm) { snapshotFlow { vm.name.text.toString() to vm.amount.text.toString() }.drop(1).collect { vm.onTyped() } }

    RecurringEditScreen(
        state, vm.name, vm.amount,
        BillActions(
            onClose, vm::selectType, vm::selectCategory, vm::selectPaymentMethod, vm::selectFrequency,
            onDate = {
                focus.clearFocus()
                vm.openDatePicker()
            },
            onActive = vm::setActive,
            onMark = {
                focus.clearFocus()
                vm.mark()
            },
            onDelete = vm::delete,
            onRetry = vm::retry,
            onSave = {
                focus.clearFocus()
                vm.save()
            }
        )
    )
    if (state.datePickerOpen) TransactionDatePicker(state.date, today, vm::setDate, vm::dismissDatePicker, allowFuture = true)
}

@Composable
fun RecurringEditScreen(state: RecurringEditUiState, name: TextFieldState, amount: TextFieldState, actions: BillActions) = OverlayPage(
    actions.onClose,
    bottom = {
        val error = state.saveError ?: state.loadError
        if (error != null) {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(error).withJapaneseLineBreaks(), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    ZennyTheme.graphite.ink, style = MaterialTheme.typography.titleMedium
                )
                if (state.saveError == null) TextAction(stringResource(Res.string.action_retry), actions.onRetry)
            }
        }
        val busy = state.saving || state.saved
        val text = when {
            state.isEditing -> if (busy) Res.string.main_saving else Res.string.expense_save_changes
            else -> if (busy) Res.string.main_adding else Res.string.bill_add
        }
        MainButton(stringResource(text), actions.onSave, enabled = !state.isEditing || state.prefilled, busy = busy)
    }
) {
    val colors = ZennyTheme.graphite
    PageTitle(
        stringResource(
            when {
                state.isEditing -> if (state.isIncome) Res.string.bill_edit_income else Res.string.bill_edit
                else -> if (state.isIncome) Res.string.bill_new_income else Res.string.bill_new
            }
        )
    )
    Column(Modifier.padding(top = 14.dp), Arrangement.spacedBy(16.dp)) {
        if (!state.isEditing) {
            Segments(
                listOf(TransactionType.Expense to stringResource(Res.string.bill_bill), TransactionType.Income to stringResource(Res.string.main_income)),
                state.type, actions.onType, Modifier.fillMaxWidth()
            )
        }
        InkField(
            name, stringResource(Res.string.bill_name),
            placeholder = stringResource(if (state.isIncome) Res.string.recurring_name_placeholder_income else Res.string.recurring_name_placeholder_expense),
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)
        )
        InkField(
            amount, stringResource(Res.string.bill_amount), placeholder = "¥0",
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done), input = YenInput, output = YenOutput
        )
        Pick(
            stringResource(Res.string.main_category), state.categories.map { it.id to it.name }, state.categoryId, actions.onCategory,
            if (state.categoriesLoading || state.loadError != null) "" else stringResource(if (state.isIncome) Res.string.income_no_categories else Res.string.expense_no_categories)
        )
        Pick(
            stringResource(if (state.isIncome) Res.string.main_paid_into else Res.string.main_paid_with),
            state.paymentMethods.map { it.id to it.name }, state.paymentMethodId, actions.onPayment,
            if (state.paymentMethodsLoading || state.loadError != null) "" else stringResource(Res.string.expense_no_payment_methods)
        )
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.bill_often), color = colors.ink, style = MaterialTheme.typography.labelMedium)
            val often = listOf(
                Frequency.Daily to stringResource(Res.string.recurring_freq_daily),
                Frequency.Weekly to stringResource(Res.string.recurring_freq_weekly),
                Frequency.Monthly to stringResource(Res.string.recurring_freq_monthly),
                Frequency.Yearly to stringResource(Res.string.recurring_freq_yearly)
            )
            // Nothing is billed daily, but the server may hold one that is.
            Segments(if (state.frequency == Frequency.Daily) often else often.drop(1), state.frequency, actions.onFrequency, Modifier.fillMaxWidth())
        }
        DateField(stringResource(if (state.isEditing) Res.string.bill_next else Res.string.bill_first), state.date, actions.onDate)
        if (state.isEditing) {
            Column {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    val pause = stringResource(Res.string.bill_pause)
                    Text(pause, color = colors.ink, style = MaterialTheme.typography.labelMedium)
                    InkSwitch(!state.active, pause, { actions.onActive(!it) })
                }
                if (state.markOn != null) {
                    QuietButton(
                        stringResource(if (state.isIncome) Res.string.main_mark_received else Res.string.main_mark_paid),
                        actions.onMark, Modifier.padding(top = 12.dp)
                    )
                }
                TextAction(stringResource(Res.string.bill_delete), actions.onDelete, Modifier.offset(x = (-12).dp).padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun Pick(label: String, options: List<Pair<String, String>>, selected: String?, onSelect: (String) -> Unit, none: String) =
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        val colors = ZennyTheme.graphite
        Text(label, color = colors.ink, style = MaterialTheme.typography.labelMedium)
        if (options.isEmpty()) Text(none.withJapaneseLineBreaks(), color = colors.soft, style = MaterialTheme.typography.bodySmall)
        else ChipRow(options, selected, onSelect, Modifier.bleed().semantics { contentDescription = label })
    }
