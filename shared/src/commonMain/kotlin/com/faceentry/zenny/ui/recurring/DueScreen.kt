package com.faceentry.zenny.ui.recurring

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import com.faceentry.zenny.ui.category.categoryIcon
import com.faceentry.zenny.ui.components.FactRow
import com.faceentry.zenny.ui.components.MainButton
import com.faceentry.zenny.ui.components.MarkTile
import com.faceentry.zenny.ui.components.OverlayPage
import com.faceentry.zenny.ui.components.RollingYen
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.dayMonth
import com.faceentry.zenny.ui.components.fullDate
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.main_category
import zenny.shared.generated.resources.main_due
import zenny.shared.generated.resources.main_due_label
import zenny.shared.generated.resources.main_mark_paid
import zenny.shared.generated.resources.main_mark_received
import zenny.shared.generated.resources.main_other
import zenny.shared.generated.resources.main_paid
import zenny.shared.generated.resources.main_paid_into
import zenny.shared.generated.resources.main_paid_with
import zenny.shared.generated.resources.main_received
import kotlin.time.Duration.Companion.milliseconds

/** [onDone] gets the id of the entry it became. */
@Composable
fun DueRoute(ruleId: String, on: LocalDate, onClose: () -> Unit, onDone: (String?) -> Unit) {
    val container = LocalAppContainer.current
    val vm = viewModel {
        DueViewModel(
            ruleId, on, container.recurringRepository, container.categoryRepository, container.paymentMethodRepository, container.undoCenter
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val still = ZennyTheme.reducedMotion
    LaunchedEffect(state.done) {
        if (!state.done) return@LaunchedEffect
        // Already saved; this only lets the tile be seen filling in. × closes sooner.
        if (!still) delay(520.milliseconds)
        onDone(state.loggedId)
    }
    DueScreen(state, on, onClose, vm::mark)
}

@Composable
fun DueScreen(state: DueUiState, on: LocalDate, onClose: () -> Unit, onMark: () -> Unit) {
    val rule = state.rule
    val style = dateStyle()
    OverlayPage(
        onClose,
        bottom = {
            if (state.error != null) {
                Text(
                    stringResource(state.error).withJapaneseLineBreaks(),
                    Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    ZennyTheme.graphite.ink,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            if (rule != null) {
                val text = when {
                    state.done -> stringResource(if (rule.isIncome) Res.string.main_received else Res.string.main_paid)
                    !state.canMark -> stringResource(Res.string.main_due, on.dayMonth(style))
                    else -> stringResource(if (rule.isIncome) Res.string.main_mark_received else Res.string.main_mark_paid)
                }
                MainButton(text, onMark, enabled = state.canMark || state.done, busy = state.busy)
            }
        }
    ) {
        if (rule == null) return@OverlayPage
        val other = stringResource(Res.string.main_other)
        MarkTile(categoryIcon(state.category?.iconName.orEmpty()), outlined = true, filled = state.done)
        Text(rule.name, color = ZennyTheme.graphite.soft, style = MaterialTheme.typography.titleLarge)
        RollingYen(rule.amountYen, Modifier.padding(bottom = 22.dp), prefix = if (rule.isIncome) "+" else "")
        FactRow(stringResource(Res.string.main_category), state.category?.name ?: other)
        FactRow(stringResource(if (rule.isIncome) Res.string.main_paid_into else Res.string.main_paid_with), state.payment?.name ?: other)
        FactRow(stringResource(Res.string.main_due_label), on.fullDate(style))
    }
}
