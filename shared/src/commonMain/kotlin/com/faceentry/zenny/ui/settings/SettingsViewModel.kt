package com.faceentry.zenny.ui.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.ui.theme.ZennyAccent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ZennyThemeMode { Light, Dark }

@Immutable
data class SettingsUiState(
    val themeMode: ZennyThemeMode = ZennyThemeMode.Light,
    val email: String = "",
    val categoriesSummary: String = "",
    val paymentMethodsSummary: String = "",
    val recurringSummary: String = "",
    val currencyCode: String = "JPY",
    val monthStartLabel: String = "1st",
    val appVersion: String = "1.0"
)

class SettingsViewModel: ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    fun setThemeMode(mode: ZennyThemeMode) = _state.update { it.copy(themeMode = mode) }

    fun signOut(onDone: () -> Unit) {
        viewModelScope.launch {
            // TODO: authRepository.signOut()
            onDone()
        }
    }
}