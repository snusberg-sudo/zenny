package com.faceentry.zenny.ui.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.domain.ZennyThemeMode
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.repository.AuthRepository
import com.faceentry.zenny.data.repository.CategoryRepository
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
    /** `null` until the list has loaded, so the row shows no subtitle rather than a wrong "0". */
    val categoryCount: Int? = null,
    val paymentMethodsSummary: String = "",
    val recurringSummary: String = "",
    val currencyCode: String = "JPY",
    val monthStartLabel: String = "1st",
    val appVersion: String = "1.0"
)

class SettingsViewModel(
    private val authRepository: AuthRepository,
    private val categoryRepository: CategoryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.themeMode.collect { mode ->
                _state.update { it.copy(themeMode = mode) }
            }
        }
        viewModelScope.launch {
            if (categoryRepository.refresh() is ApiResult.Success) {
                categoryRepository.categories.collect { list ->
                    _state.update { it.copy(categoryCount = list.size) }
                }
            }
        }
    }

    fun setThemeMode(mode: ZennyThemeMode) = settingsRepository.setThemeMode(mode)

    /** Navigation back to Sign In is driven by `AuthRepository.sessionEnded`, collected in `App`. */
    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }
}
