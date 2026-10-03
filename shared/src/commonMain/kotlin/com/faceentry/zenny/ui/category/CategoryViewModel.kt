package com.faceentry.zenny.ui.category

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.map
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.ui.theme.toArgbLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.category_err_name

/** The category being edited in the sheet. `id == null` means a new category. */
@Immutable
data class CategoryDraft(
    val id: String?,
    val type: TransactionType,
    val colorArgb: Long,
    val iconName: String
) {
    val isNew: Boolean get() = id == null
}

@Immutable
data class CategoriesUiState(
    /** Which list is shown; new categories get this type. */
    val type: TransactionType = TransactionType.Expense,
    /** Only [type]'s categories. */
    val categories: List<Category> = emptyList(),
    /** Transactions this month per category id. Empty until a transaction repository exists. */
    val usageCounts: Map<String, Int> = emptyMap(),
    val loading: Boolean = false,
    val error: StringResource? = null,
    val draft: CategoryDraft? = null,
    val saving: Boolean = false,
    val saveError: StringResource? = null
)

class CategoryViewModel(
    private val repository: CategoryRepository
) : ViewModel() {
    val draftName = TextFieldState()

    private val _state = MutableStateFlow(CategoriesUiState())
    val state: StateFlow<CategoriesUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.categories.collect { list ->
                _state.update { it.copy(categories = list.filter { c -> c.type == it.type }) }
            }
        }
        refresh(force = false)
    }

    fun retry() = refresh(force = true)

    private fun refresh(force: Boolean) {
        _state.update { it.copy(loading = repository.categories.value.isEmpty(), error = null) }
        viewModelScope.launch {
            val error = repository.refresh(force).errorOrNull()
            _state.update { it.copy(loading = false, error = error?.toMessage()) }
        }
    }

    fun selectType(type: TransactionType) = _state.update { state ->
        state.copy(type = type, categories = repository.categories.value.filter { it.type == type })
    }

    fun startEdit(category: Category) {
        draftName.setTextAndPlaceCursorAtEnd(category.name)
        _state.update {
            it.copy(
                draft = CategoryDraft(category.id, category.type, category.colorArgb, category.iconName),
                saveError = null
            )
        }
    }

    fun startNew() {
        draftName.clearText()
        _state.update {
            it.copy(
                draft = CategoryDraft(
                    id = null,
                    type = it.type,
                    colorArgb = CategorySwatches.all.first().toArgbLong(),
                    iconName = categoryIconOptions(it.type).first()
                ),
                saveError = null
            )
        }
    }

    fun setDraftColor(argb: Long) = _state.update { state ->
        state.copy(draft = state.draft?.copy(colorArgb = argb))
    }

    fun setDraftIcon(name: String) = _state.update { state ->
        state.copy(draft = state.draft?.copy(iconName = name))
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
            _state.update { it.copy(saveError = Res.string.category_err_name) }
            return
        }

        _state.update { it.copy(saving = true, saveError = null) }
        viewModelScope.launch {
            val result = if (draft.id == null) {
                repository.create(draft.type, name, draft.colorArgb, draft.iconName).map { }
            } else {
                repository.update(draft.id, name, draft.colorArgb, draft.iconName)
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
