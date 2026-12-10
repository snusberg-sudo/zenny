package com.faceentry.zenny.ui.recurring

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.ui.components.EditLine
import com.faceentry.zenny.ui.components.EditPage
import com.faceentry.zenny.ui.components.TypeYen
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.dayMonth
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.components.quietClick
import com.faceentry.zenny.ui.figure.FigureKind
import com.faceentry.zenny.ui.figure.HairlineFigure
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.transaction.TextAction
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.bills_add
import zenny.shared.generated.resources.bills_amount
import zenny.shared.generated.resources.bills_bills
import zenny.shared.generated.resources.bills_empty
import zenny.shared.generated.resources.bills_hint
import zenny.shared.generated.resources.bills_income
import zenny.shared.generated.resources.bills_next
import zenny.shared.generated.resources.bills_paused
import zenny.shared.generated.resources.main_due
import zenny.shared.generated.resources.main_join
import zenny.shared.generated.resources.main_mark_paid
import zenny.shared.generated.resources.main_mark_received
import zenny.shared.generated.resources.settings_per_month

class BillsActions(
    val onClose: () -> Unit = {},
    /** Both get what was tapped, for the form to grow out of. */
    val onAdd: (LayoutCoordinates?) -> Unit = {},
    val onOpen: (String, LayoutCoordinates?) -> Unit = { _, _ -> },
    val onMark: (RecurringTransaction) -> Unit = {},
    val onAmount: (String, Long) -> Unit = { _, _ -> },
    val onRetry: () -> Unit = {}
)

@Composable
fun RecurringRoute(
    onClose: () -> Unit,
    onAdd: (LayoutCoordinates?) -> Unit,
    onOpen: (String, LayoutCoordinates?) -> Unit,
    onMark: (RecurringTransaction) -> Unit
) {
    val container = LocalAppContainer.current
    val vm = viewModel { RecurringViewModel(container.recurringRepository, container.paymentMethodRepository, container.undoCenter) }
    val state by vm.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    RecurringScreen(
        state,
        BillsActions(
            onClose, onAdd,
            // A tap doesn't end typing by itself, and an amount is only saved once that is over.
            onOpen = { id, at ->
                focus.clearFocus()
                onOpen(id, at)
            },
            onMark = {
                focus.clearFocus()
                onMark(it)
            },
            vm::setAmount, vm::retry
        )
    )
}

/** Bills and salary: amounts change in place, a name opens the form. */
@Composable
fun RecurringScreen(state: RecurringUiState, actions: BillsActions) {
    val colors = ZennyTheme.graphite
    val button = remember { arrayOfNulls<LayoutCoordinates>(1) }
    EditPage(
        title = stringResource(Res.string.settings_per_month, "¥" + state.monthlyYen.groupedDigits()),
        hint = stringResource(if (state.isEmpty && !state.loading && state.error == null) Res.string.bills_empty else Res.string.bills_hint),
        add = stringResource(Res.string.bills_add),
        onAdd = { actions.onAdd(button[0]) },
        onClose = actions.onClose,
        error = state.error.takeIf { state.isEmpty },
        onRetry = actions.onRetry,
        addModifier = Modifier.onGloballyPositioned { button[0] = it }
    ) {
        if (state.isEmpty && !state.loading && state.error == null) {
            HairlineFigure(FigureKind.Pegs, Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).width(200.dp))
        }
        listOf(Res.string.bills_bills to state.bills, Res.string.bills_income to state.income).forEachIndexed { index, (title, rows) ->
            if (rows.isNotEmpty()) {
                Text(
                    stringResource(title), Modifier.padding(top = if (index == 0) 0.dp else 24.dp, bottom = 2.dp).semantics { heading() },
                    colors.soft, style = MaterialTheme.typography.labelMedium
                )
                rows.forEach { row -> key(row.rule.id) { BillLine(row, actions) } }
            }
        }
    }
}

@Composable
private fun BillLine(row: BillRow, actions: BillsActions) {
    val colors = ZennyTheme.graphite
    val rule = row.rule
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val on = rule.nextDueOn.dayMonth(dateStyle())
    val about = when {
        !rule.isActive -> stringResource(Res.string.bills_paused)
        row.isDue -> stringResource(Res.string.main_due, on)
        else -> stringResource(Res.string.bills_next, on)
    }
    EditLine(Modifier.onGloballyPositioned { place[0] = it }) {
        Column(Modifier.weight(1f)) {
            Column(Modifier.heightIn(min = 60.dp).quietClick { actions.onOpen(rule.id, place[0]) }, Arrangement.Center) {
                Text(rule.name, color = if (rule.isActive) colors.ink else colors.soft, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    row.payment?.let { stringResource(Res.string.main_join, about, it.name) } ?: about,
                    color = colors.soft, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (row.isDue) {
                TextAction(
                    stringResource(if (rule.isIncome) Res.string.main_mark_received else Res.string.main_mark_paid),
                    { actions.onMark(rule) }, Modifier.offset(x = (-12).dp)
                )
            }
        }
        TypeYen(rule.amountYen, stringResource(Res.string.bills_amount, rule.name), { actions.onAmount(rule.id, it) }, Modifier.width(112.dp))
    }
}
