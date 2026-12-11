package com.faceentry.zenny.ui.payment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.ui.category.IconSpot
import com.faceentry.zenny.ui.components.ChipRow
import com.faceentry.zenny.ui.components.EditLine
import com.faceentry.zenny.ui.components.EditPage
import com.faceentry.zenny.ui.components.InkSwitch
import com.faceentry.zenny.ui.components.OpenBelow
import com.faceentry.zenny.ui.components.TypeNew
import com.faceentry.zenny.ui.components.TypeOver
import com.faceentry.zenny.ui.components.bleed
import com.faceentry.zenny.ui.components.quietClick
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.edit_name_hint
import zenny.shared.generated.resources.main_note
import zenny.shared.generated.resources.pays_add
import zenny.shared.generated.resources.pays_default
import zenny.shared.generated.resources.pays_details
import zenny.shared.generated.resources.pays_name
import zenny.shared.generated.resources.pays_use_default
import zenny.shared.generated.resources.settings_payments

class PaymentActions(
    val onClose: () -> Unit = {},
    val onRename: (String, String) -> Unit = { _, _ -> },
    val onDetails: (id: String, type: PaymentType, note: String?, makeDefault: Boolean) -> Unit = { _, _, _, _ -> },
    val onNew: () -> Unit = {},
    val onAdd: (String, PaymentType) -> Unit = { _, _ -> },
    val onRetry: () -> Unit = {}
)

@Composable
fun PaymentMethodRoute(onClose: () -> Unit) {
    val container = LocalAppContainer.current
    val vm = viewModel { PaymentMethodViewModel(container.paymentMethodRepository, container.undoCenter) }
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = remember(vm, onClose) { PaymentActions(onClose, vm::rename, vm::setDetails, vm::startNew, vm::add, vm::retry) }
    PaymentMethodScreen(state, vm.newName, actions)
}

@Composable
fun PaymentMethodScreen(state: PaymentMethodsUiState, newName: TextFieldState, actions: PaymentActions) {
    val focus = LocalFocusManager.current
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    EditPage(
        title = stringResource(Res.string.settings_payments),
        hint = stringResource(Res.string.edit_name_hint),
        add = stringResource(Res.string.pays_add),
        onAdd = {
            // What is being typed is saved first.
            focus.clearFocus()
            actions.onNew()
        },
        onClose = actions.onClose,
        error = state.error.takeIf { state.paymentMethods.isEmpty() },
        onRetry = actions.onRetry
    ) {
        state.paymentMethods.forEach { method ->
            key(method.id) { PaymentLine(method, openId == method.id, { openId = method.id.takeIf { it != openId } }, actions) }
        }
        if (state.adding) {
            var type by rememberSaveable { mutableStateOf(PaymentType.Cash) }
            val here = remember { FocusRequester() }
            LaunchedEffect(Unit) { here.requestFocus() }
            EditLine {
                IconSpot { Icon(painterResource(type.icon), null, Modifier.size(20.dp), ZennyTheme.graphite.soft) }
                TypeNew(newName, stringResource(Res.string.pays_name), { actions.onAdd(it, type) }, Modifier.weight(1f).focusRequester(here))
            }
            TypeChips(type) { type = it }
        }
    }
}

@Composable
private fun PaymentLine(method: PaymentMethod, open: Boolean, onOpen: () -> Unit, actions: PaymentActions) = Column {
    val colors = ZennyTheme.graphite
    EditLine {
        IconSpot(Modifier.quietClick(onClick = onOpen)) {
            Icon(painterResource(method.type.icon), stringResource(Res.string.pays_details, method.name), Modifier.size(20.dp), colors.ink)
        }
        TypeOver(method.name, stringResource(Res.string.pays_name), { actions.onRename(method.id, it) }, Modifier.weight(1f))
        if (method.isDefault) Text(stringResource(Res.string.pays_default), Modifier.padding(start = 12.dp), colors.soft, style = MaterialTheme.typography.bodyLarge)
    }
    OpenBelow(open) {
        Column(Modifier.padding(bottom = 12.dp)) {
            TypeChips(method.type) { actions.onDetails(method.id, it, method.note, false) }
            EditLine {
                TypeOver(
                    method.note.orEmpty(), stringResource(Res.string.main_note), { actions.onDetails(method.id, method.type, it, false) },
                    Modifier.weight(1f), mayBeEmpty = true, style = MaterialTheme.typography.bodyLarge
                )
            }
            // The default can only be handed on, so the one that has it gets no switch.
            if (!method.isDefault) {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    val label = stringResource(Res.string.pays_use_default)
                    Text(label, color = colors.ink, style = MaterialTheme.typography.bodyLarge)
                    InkSwitch(false, label, { actions.onDetails(method.id, method.type, method.note, true) })
                }
            }
        }
    }
}

@Composable
private fun TypeChips(type: PaymentType, onPick: (PaymentType) -> Unit) =
    ChipRow(PaymentType.entries.map { it to stringResource(it.label) }, type, onPick, Modifier.bleed().padding(vertical = 8.dp))
