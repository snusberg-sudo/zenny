package com.faceentry.zenny.ui.payment

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.WaitingEdits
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

@Immutable
data class PaymentMethodsUiState(
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val loading: Boolean = false,
    val error: StringResource? = null,
    /** The line for a new one is open. */
    val adding: Boolean = false,
    val saving: Boolean = false
)

class PaymentMethodViewModel(private val repository: PaymentMethodRepository, private val undo: UndoCenter) : ViewModel() {
    val newName = TextFieldState()

    private val _state = MutableStateFlow(PaymentMethodsUiState())
    val state: StateFlow<PaymentMethodsUiState> = _state.asStateFlow()

    private val edits = WaitingEdits<List<PaymentMethod>>(undo) { _state.update { it.rebuilt() } }

    init {
        viewModelScope.launch { repository.paymentMethods.collect { _state.update { it.rebuilt() } } }
        refresh(force = false)
    }

    fun retry() = refresh(force = true)

    private fun refresh(force: Boolean) {
        _state.update { it.copy(loading = repository.paymentMethods.value.isEmpty(), error = null) }
        viewModelScope.launch {
            val error = repository.refresh(force).errorOrNull()
            _state.update { it.rebuilt().copy(loading = false, error = error?.toMessage()) }
        }
    }

    fun rename(id: String, name: String) {
        val text = name.trim()
        if (text.isNotEmpty()) edit(id) { it.copy(name = text) }
    }

    /** The default can only be handed to another method, so false leaves it as it is. */
    fun setDetails(id: String, type: PaymentType, note: String?, makeDefault: Boolean) =
        edit(id) { it.copy(type = type, note = note?.trim()?.ifEmpty { null }, isDefault = it.isDefault || makeDefault) }

    private fun edit(id: String, change: (PaymentMethod) -> PaymentMethod) {
        val shown = _state.value.paymentMethods.firstOrNull { it.id == id } ?: return
        val changed = change(shown)
        if (changed == shown) return
        val takesDefault = changed.isDefault && !shown.isDefault
        edits.send({ list ->
            list.map { if (it.id == id) change(it) else if (takesDefault) it.copy(isDefault = false) else it }
        }) {
            val after = repository.paymentMethods.value.firstOrNull { it.id == id }?.let(change)
            if (after == null) ApiResult.Success(Unit) else repository.update(id, after.name, after.type, after.note, after.isDefault)
        }
    }

    fun startNew() {
        if (_state.value.adding) return
        newName.clearText()
        _state.update { it.copy(adding = true) }
    }

    /** A blank [name] puts the line away. If it can't be saved the line stays, to try again. */
    fun add(name: String, type: PaymentType) {
        val current = _state.value
        if (!current.adding || current.saving) return
        val text = name.trim()
        if (text.isEmpty()) {
            _state.update { it.copy(adding = false) }
            return
        }
        _state.update { it.copy(saving = true) }
        undo.work {
            // The first one becomes the default, so a new purchase always has one to start with.
            val result = repository.create(text, type, note = null, makeDefault = current.paymentMethods.none { it.isDefault })
            _state.update { it.rebuilt().copy(saving = false, adding = result is ApiResult.Failure) }
            result.map { }
        }
    }

    private fun PaymentMethodsUiState.rebuilt(): PaymentMethodsUiState = copy(paymentMethods = edits.on(repository.paymentMethods.value))
}
