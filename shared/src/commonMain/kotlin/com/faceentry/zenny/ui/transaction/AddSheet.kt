package com.faceentry.zenny.ui.transaction

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.ui.components.CloseButton
import com.faceentry.zenny.ui.components.MainButton
import com.faceentry.zenny.ui.components.RollingYen
import com.faceentry.zenny.ui.components.Segments
import com.faceentry.zenny.ui.components.Swap
import com.faceentry.zenny.ui.components.SwapText
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.components.quietClick
import com.faceentry.zenny.ui.components.weekdayDayMonth
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.InkMotion
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.expense_amount_edit
import zenny.shared.generated.resources.expense_err_amount
import zenny.shared.generated.resources.expense_save_changes
import zenny.shared.generated.resources.ic_line_scan
import zenny.shared.generated.resources.main_add_details
import zenny.shared.generated.resources.main_add_yen
import zenny.shared.generated.resources.main_adding
import zenny.shared.generated.resources.main_close_details
import zenny.shared.generated.resources.main_edit_income
import zenny.shared.generated.resources.main_edit_purchase
import zenny.shared.generated.resources.main_income
import zenny.shared.generated.resources.main_items_many
import zenny.shared.generated.resources.main_items_one
import zenny.shared.generated.resources.main_join
import zenny.shared.generated.resources.main_purchase
import zenny.shared.generated.resources.main_saving
import zenny.shared.generated.resources.main_scan
import zenny.shared.generated.resources.main_yesterday

class AddActions(
    val onClose: () -> Unit = {},
    /** Gets where its button is. */
    val onScan: (LayoutCoordinates) -> Unit = {},
    val onType: (TransactionType) -> Unit = {},
    val onKey: (AmountKey) -> Unit = {},
    val onAmount: () -> Unit = {},
    val onDetails: () -> Unit = {},
    val onCategory: (String) -> Unit = {},
    val onPayment: (String) -> Unit = {},
    val onDate: () -> Unit = {},
    val onAddItem: () -> Unit = {},
    val onRemoveItem: (Long) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onSave: () -> Unit = {},
    /** Where the button is: a new row grows out of it. */
    val onButtonPlaced: (LayoutCoordinates) -> Unit = {}
)

/** Adds or edits a purchase or income. Everything between the amount and the button scrolls when there is no room. */
@Composable
fun AddSheet(
    state: AddTransactionUiState,
    today: LocalDate,
    counterparty: TextFieldState,
    memo: TextFieldState,
    items: List<ItemFields>,
    actions: AddActions
) = Column(
    Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom).union(WindowInsets(bottom = 22.dp)))
        .padding(top = 14.dp)
) {
    val colors = ZennyTheme.graphite
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        if (state.isEditing) {
            Text(
                stringResource(if (state.isIncome) Res.string.main_edit_income else Res.string.main_edit_purchase),
                Modifier.weight(1f).semantics { heading() }, colors.ink, style = MaterialTheme.typography.titleLarge
            )
        } else {
            // Large text on a narrow phone takes from this, not from the buttons beside it.
            Box(Modifier.weight(1f)) {
                Segments(
                    listOf(TransactionType.Expense to stringResource(Res.string.main_purchase), TransactionType.Income to stringResource(Res.string.main_income)),
                    state.type, actions.onType, Modifier.widthIn(max = 188.dp).fillMaxWidth()
                )
            }
        }
        // Receipts are expenses; income has nothing to scan.
        if (!state.isIncome && !state.isEditing) {
            val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
            Row(Modifier.onGloballyPositioned { place[0] = it }.height(44.dp).quietClick { place[0]?.let(actions.onScan) }.padding(horizontal = 10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                Icon(painterResource(Res.drawable.ic_line_scan), null, Modifier.size(20.dp), colors.ink)
                Text(stringResource(Res.string.main_scan), color = colors.ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
        CloseButton(actions.onClose, Modifier.offset(x = 12.dp))
    }
    Box(
        Modifier.fillMaxWidth().quietClick(stringResource(Res.string.expense_amount_edit), onClick = actions.onAmount).padding(top = 8.dp, bottom = 14.dp),
        Alignment.Center
    ) { RollingYen(state.amountYen, prefix = if (state.isIncome) "+" else "") }

    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
        PickRows(state, actions.onCategory, actions.onPayment, actions.onRetry)
        Box(Modifier.fillMaxWidth().height(44.dp).quietClick(onClick = actions.onDetails).padding(horizontal = 20.dp), Alignment.CenterStart) {
            SwapText(
                if (state.detailsOpen) stringResource(Res.string.main_close_details) else detailsSummary(state, today, counterparty, memo, items),
                style = MaterialTheme.typography.labelMedium, color = colors.ink
            )
        }
        Swap(
            state.detailsOpen,
            Modifier.fillMaxWidth().animateContentSize(if (ZennyTheme.reducedMotion) snap() else tween(420, easing = InkMotion.Slide)),
            Alignment.TopCenter
        ) { details ->
            if (details) DetailsFields(state, counterparty, memo, items, actions.onDate, actions.onAddItem, actions.onRemoveItem, Modifier.padding(top = 6.dp, bottom = 12.dp))
            else AmountKeys(actions.onKey, actions.onSave, Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp))
        }
    }

    SaveButton(state, actions.onSave, Modifier.padding(horizontal = 20.dp).onGloballyPositioned(actions.onButtonPlaced))
}

/** Says what is wrong above itself. */
@Composable
fun SaveButton(state: AddTransactionUiState, onSave: () -> Unit, modifier: Modifier = Modifier) {
    val missing = state.amountYen == 0L
    if (state.saveError != null && !(missing && state.saveError == Res.string.expense_err_amount)) {
        Text(
            stringResource(state.saveError).withJapaneseLineBreaks(),
            Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            ZennyTheme.graphite.ink,
            style = MaterialTheme.typography.titleMedium
        )
    }
    val busy = state.saving || state.savedId != null
    val text = when {
        busy -> stringResource(if (state.isEditing) Res.string.main_saving else Res.string.main_adding)
        missing -> stringResource(Res.string.expense_err_amount)
        state.isEditing -> stringResource(Res.string.expense_save_changes)
        else -> stringResource(Res.string.main_add_yen, "¥" + state.amountYen.groupedDigits())
    }
    MainButton(text, onSave, modifier, enabled = !missing, busy = busy)
}

/** What has been filled in, such as "Doutor, yesterday"; otherwise the offer to. */
@Composable
private fun detailsSummary(state: AddTransactionUiState, today: LocalDate, counterparty: TextFieldState, memo: TextFieldState, items: List<ItemFields>): String {
    val count = if (state.isIncome) 0 else items.count { !it.isBlank }
    val parts = listOfNotNull(
        counterparty.text.trim().ifEmpty { memo.text.trim() }.toString().ifEmpty { null },
        when (state.occurredOn) {
            today -> null
            today.minus(1, DateTimeUnit.DAY) -> stringResource(Res.string.main_yesterday)
            else -> state.occurredOn.weekdayDayMonth(today, dateStyle())
        },
        when (count) {
            0 -> null
            1 -> stringResource(Res.string.main_items_one)
            else -> stringResource(Res.string.main_items_many, count.toString())
        }
    )
    var text = parts.firstOrNull() ?: return stringResource(Res.string.main_add_details)
    for (part in parts.drop(1)) text = stringResource(Res.string.main_join, text, part)
    return text
}
