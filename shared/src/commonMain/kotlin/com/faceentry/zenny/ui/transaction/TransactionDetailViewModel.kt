package com.faceentry.zenny.ui.transaction

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.transaction_not_found

@Immutable
data class TransactionDetailUiState(
    val transaction: Transaction? = null,
    /** Null if it has since been removed. */
    val category: Category? = null,
    val paymentMethod: PaymentMethod? = null,
    val loading: Boolean = false,
    /** The transaction couldn't be shown: the load failed, or it no longer exists. */
    val error: StringResource? = null,
    val confirmingDelete: Boolean = false,
    val deleting: Boolean = false,
    val deleteError: StringResource? = null,
    /** One-shot: the route leaves the screen and calls [TransactionDetailViewModel.onDeletedHandled]. */
    val deleted: Boolean = false
)

class TransactionDetailViewModel(
    private val id: String,
    private val transactions: TransactionRepository,
    private val categories: CategoryRepository,
    private val paymentMethods: PaymentMethodRepository
) : ViewModel() {
    /** Set once the delete succeeds; unlike `deleted` it is never reset. */
    private var removed = false

    private val _state = MutableStateFlow(TransactionDetailUiState().rebuilt())
    val state: StateFlow<TransactionDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            merge(transactions.transactions, categories.categories, paymentMethods.paymentMethods)
                .collect { _state.update { it.rebuilt() } }
        }
        load(force = false)
    }

    fun retry() = load(force = true)

    /** Coming from the list everything is cached and this costs nothing; after a restore it loads. */
    private fun load(force: Boolean) {
        if (_state.value.loading) return

        _state.update { it.copy(loading = it.transaction == null, error = null) }
        viewModelScope.launch {
            val error = listOf(
                async { transactions.refresh(force) },
                async { categories.refresh(force) },
                async { paymentMethods.refresh(force) }
            ).awaitAll().firstNotNullOfOrNull { it.errorOrNull() }
            _state.update {
                val rebuilt = it.rebuilt()
                rebuilt.copy(
                    loading = false,
                    error = if (rebuilt.transaction != null) null else error?.toMessage() ?: Res.string.transaction_not_found
                )
            }
        }
    }

    fun requestDelete() = _state.update { it.copy(confirmingDelete = true, deleteError = null) }

    fun dismissDelete() = _state.update { it.copy(confirmingDelete = false) }

    fun confirmDelete() {
        val current = _state.value
        if (current.deleting || current.deleted || current.transaction == null) return

        _state.update { it.copy(confirmingDelete = false, deleting = true, deleteError = null) }
        viewModelScope.launch {
            val result = transactions.delete(id)
            _state.update {
                when (result) {
                    is ApiResult.Success -> {
                        removed = true
                        it.copy(deleting = false, deleted = true)
                    }
                    is ApiResult.Failure -> it.copy(deleting = false, deleteError = result.error.toMessage())
                }
            }
        }
    }

    fun onDeletedHandled() = _state.update { it.copy(deleted = false) }

    private fun TransactionDetailUiState.rebuilt(): TransactionDetailUiState {
        // Once deleted it leaves the cache; keep showing it while the screen animates away.
        val found = transactions.transactions.value.firstOrNull { it.id == id }
            ?: transaction.takeIf { deleting || removed }
        return copy(
            transaction = found,
            category = found?.let { e -> categories.categories.value.firstOrNull { it.id == e.categoryId } },
            paymentMethod = found?.let { e -> paymentMethods.paymentMethods.value.firstOrNull { it.id == e.paymentMethodId } }
        )
    }
}
