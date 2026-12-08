package com.faceentry.zenny.ui.category

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.WaitingEdits
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.map
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/** The backend wants a color. The app is black and white, so new ones all get the same. */
private const val COLOR = 0xFFE4572E

@Immutable
data class CategoriesUiState(
    /** Which list is shown; new categories get this type. */
    val type: TransactionType = TransactionType.Expense,
    /** Only [type]'s categories. */
    val categories: List<Category> = emptyList(),
    val loading: Boolean = false,
    val error: StringResource? = null,
    /** The line for a new one is open. */
    val adding: Boolean = false,
    val saving: Boolean = false
)

class CategoryViewModel(private val repository: CategoryRepository, private val undo: UndoCenter) : ViewModel() {
    val newName = TextFieldState()

    private val _state = MutableStateFlow(CategoriesUiState())
    val state: StateFlow<CategoriesUiState> = _state.asStateFlow()

    private val edits = WaitingEdits<List<Category>>(undo) { _state.update { it.rebuilt() } }

    init {
        viewModelScope.launch { repository.categories.collect { _state.update { it.rebuilt() } } }
        refresh(force = false)
    }

    fun retry() = refresh(force = true)

    private fun refresh(force: Boolean) {
        _state.update { it.copy(loading = repository.categories.value.isEmpty(), error = null) }
        viewModelScope.launch {
            val error = repository.refresh(force).errorOrNull()
            _state.update { it.rebuilt().copy(loading = false, error = error?.toMessage()) }
        }
    }

    fun selectType(type: TransactionType) {
        if (type == _state.value.type) return
        _state.update { it.copy(type = type, adding = it.saving).rebuilt() }
    }

    fun rename(id: String, name: String) {
        val text = name.trim()
        if (text.isNotEmpty()) edit(id) { it.copy(name = text) }
    }

    fun setIcon(id: String, icon: String) = edit(id) { it.copy(iconName = icon) }

    private fun edit(id: String, change: (Category) -> Category) {
        val shown = _state.value.categories.firstOrNull { it.id == id } ?: return
        if (change(shown) == shown) return
        edits.send({ list -> list.map { if (it.id == id) change(it) else it } }) {
            val after = repository.categories.value.firstOrNull { it.id == id }?.let(change)
            if (after == null) ApiResult.Success(Unit) else repository.update(id, after.name, after.colorArgb, after.iconName)
        }
    }

    fun startNew() {
        if (_state.value.adding) return
        newName.clearText()
        _state.update { it.copy(adding = true) }
    }

    /** A blank [name] puts the line away. If it can't be saved the line stays, to try again. */
    fun add(name: String) {
        val current = _state.value
        if (!current.adding || current.saving) return
        val text = name.trim()
        if (text.isEmpty()) {
            _state.update { it.copy(adding = false) }
            return
        }
        _state.update { it.copy(saving = true) }
        undo.work {
            val result = repository.create(current.type, text, COLOR, categoryIconOptions(current.type).first())
            _state.update { it.rebuilt().copy(saving = false, adding = result is ApiResult.Failure) }
            result.map { }
        }
    }

    private fun CategoriesUiState.rebuilt(): CategoriesUiState = copy(categories = edits.on(repository.categories.value).filter { it.type == type })
}
