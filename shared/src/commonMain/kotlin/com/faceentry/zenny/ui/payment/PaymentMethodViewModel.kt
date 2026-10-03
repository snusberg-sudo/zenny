package com.faceentry.zenny.ui.payment

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.map
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.payment_method_err_name

/**
 * The payment method being edited in the sheet. `id == null` means a new one.
 * [lockedDefault] is true when editing the current default: it can only be handed to another method.
 */
@Immutable
data class PaymentMethodDraft(
    val id: String?,
    val type: PaymentType,
    val makeDefault: Boolean,
    val lockedDefault: Boolean = false
) {
    val isNew: Boolean get() = id == null
}

@Immutable
data class PaymentMethodsUiState(
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val loading: Boolean = false,
    val error: StringResource? = null,
    val draft: PaymentMethodDraft? = null,
    val saving: Boolean = false,
    val saveError: StringResource? = null
)

class PaymentMethodViewModel(
    private val repository: PaymentMethodRepository
) : ViewModel() {
    val draftName = TextFieldState()
    val draftNote = TextFieldState()

    private val _state = MutableStateFlow(PaymentMethodsUiState())
    val state: StateFlow<PaymentMethodsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.paymentMethods.collect { list ->
                _state.update { it.copy(paymentMethods = list) }
            }
        }
        refresh(force = false)
    }

    fun retry() = refresh(force = true)

    private fun refresh(force: Boolean) {
        _state.update { it.copy(loading = repository.paymentMethods.value.isEmpty(), error = null) }
        viewModelScope.launch {
            val error = repository.refresh(force).errorOrNull()
            _state.update { it.copy(loading = false, error = error?.toMessage()) }
        }
    }

    fun startEdit(method: PaymentMethod) {
        draftName.setTextAndPlaceCursorAtEnd(method.name)
        draftNote.setTextAndPlaceCursorAtEnd(method.note.orEmpty())
        _state.update {
            it.copy(
                draft = PaymentMethodDraft(
                    id = method.id,
                    type = method.type,
                    makeDefault = method.isDefault,
                    lockedDefault = method.isDefault
                ),
                saveError = null
            )
        }
    }

    fun startNew() {
        draftName.clearText()
        draftNote.clearText()
        _state.update {
            it.copy(
                // The first method becomes the default, so new transactions always have one to pre-select.
                draft = PaymentMethodDraft(
                    id = null,
                    type = PaymentType.Cash,
                    makeDefault = it.paymentMethods.none { method -> method.isDefault }
                ),
                saveError = null
            )
        }
    }

    fun setDraftType(type: PaymentType) = _state.update { state ->
        state.copy(draft = state.draft?.copy(type = type))
    }

    fun setDraftDefault(makeDefault: Boolean) = _state.update { state ->
        val draft = state.draft
        if (draft == null || draft.lockedDefault) state
        else state.copy(draft = draft.copy(makeDefault = makeDefault))
    }

    fun onNameEdited() {
        if (_state.value.saveError != null) _state.update { it.copy(saveError = null) }
    }

    fun dismissDraft() {
        if (_state.value.saving) return
        _state.update { it.copy(draft = null, saveError = null) }
    }

    fun save() {
        val current = _state.value
        val draft = current.draft ?: return
        if (current.saving) return

        val name = draftName.text.toString().trim()
        if (name.isEmpty()) {
            _state.update { it.copy(saveError = Res.string.payment_method_err_name) }
            return
        }
        val note = draftNote.text.toString().trim().ifEmpty { null }

        _state.update { it.copy(saving = true, saveError = null) }
        viewModelScope.launch {
            val result = if (draft.id == null) {
                repository.create(name, draft.type, note, draft.makeDefault).map { }
            } else {
                repository.update(draft.id, name, draft.type, note, draft.makeDefault)
            }
            _state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(saving = false, draft = null)
                    is ApiResult.Failure -> it.copy(saving = false, saveError = result.error.toMessage())
                }
            }
        }
    }
}
