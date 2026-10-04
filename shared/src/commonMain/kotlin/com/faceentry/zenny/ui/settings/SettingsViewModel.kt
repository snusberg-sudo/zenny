package com.faceentry.zenny.ui.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.domain.ZennyThemeMode
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.repository.AuthRepository
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.data.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class SettingsUiState(
    /** `null` while following the system setting. */
    val themeMode: ZennyThemeMode? = null,
    val email: String = "",
    /** True until the first load finishes. The row shows a skeleton meanwhile. */
    val categoriesLoading: Boolean = true,
    /** `null` if the list couldn't be loaded, so the row shows no subtitle rather than a wrong "0". */
    val categoryCount: Int? = null,
    val paymentMethodsLoading: Boolean = true,
    /** Names in list order; `null` if they couldn't be loaded, like [categoryCount]. */
    val paymentMethodNames: List<String>? = null,
    val recurringLoading: Boolean = true,
    /** Active bills and what they cost a month; `null` if the list couldn't be loaded or is empty. */
    val recurringCount: Int? = null,
    val recurringMonthlyYen: Long = 0,
    /** Nothing set up yet: the row says so instead of "0 active". */
    val recurringNone: Boolean = false,
    val currencyCode: String = "JPY",
    val monthStartLabel: String = "1st",
    val appVersion: String = "1.0"
)

class SettingsViewModel(
    private val authRepository: AuthRepository,
    private val categoryRepository: CategoryRepository,
    private val paymentMethodRepository: PaymentMethodRepository,
    private val settingsRepository: SettingsRepository,
    private val recurringRepository: RecurringRepository
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.themeMode.collect { mode ->
                _state.update { it.copy(themeMode = mode) }
            }
        }
        // A cached list comes back without suspending, before the first frame, so no skeleton flashes.
        viewModelScope.launch {
            if (categoryRepository.refresh() is ApiResult.Success) {
                categoryRepository.categories.collect { list ->
                    _state.update { it.copy(categoriesLoading = false, categoryCount = list.size) }
                }
            } else {
                _state.update { it.copy(categoriesLoading = false) }
            }
        }
        viewModelScope.launch {
            if (paymentMethodRepository.refresh() is ApiResult.Success) {
                paymentMethodRepository.paymentMethods.collect { list ->
                    _state.update {
                        it.copy(paymentMethodsLoading = false, paymentMethodNames = list.map { method -> method.name })
                    }
                }
            } else {
                _state.update { it.copy(paymentMethodsLoading = false) }
            }
        }
        viewModelScope.launch {
            if (recurringRepository.refresh() is ApiResult.Success) {
                recurringRepository.recurring.collect { list ->
                    // Bills only, as on the Recurring screen's monthly figure.
                    val bills = list.filter { rule -> rule.isActive && !rule.isIncome }
                    _state.update {
                        it.copy(
                            recurringLoading = false,
                            recurringNone = list.isEmpty(),
                            recurringCount = bills.size,
                            recurringMonthlyYen = bills.sumOf { rule -> rule.monthlyYen }
                        )
                    }
                }
            } else {
                _state.update { it.copy(recurringLoading = false) }
            }
        }
    }

    fun setThemeMode(mode: ZennyThemeMode) = settingsRepository.setThemeMode(mode)

    /** Navigation back to Sign In is driven by `AuthRepository.sessionEnded`, collected in `App`. */
    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }
}
