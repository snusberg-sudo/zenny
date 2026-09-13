package com.faceentry.zenny.ui.auth

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.jetbrains.compose.resources.StringResource

enum class SignInField { email, password }

@Immutable
data class SignInError(
    val field: SignInField,
    val message: StringResource
)

@Immutable
data class SignInUiState(
    val passwordVisible: Boolean = false,
    val submitting: Boolean = false,
    val error: SignInError? = null,
    val signedIn: Boolean = false
)

class SignInViewModel: ViewModel() {
    val email = TextFieldState()
    val password = TextFieldState()

    private val _state = MutableStateFlow(SignInUiState())
    val state: StateFlow<SignInUiState> = _state.asStateFlow()

    fun togglePasswordVisibility() {
        _state.value = _state.value.copy(passwordVisible = !_state.value.passwordVisible)
    }

    fun onFieldEdited() {
        if (_state.value.error != null) {
            _state.value = _state.value.copy(error = null)
        }
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 8
        val EMAIL_PATTERN = Regex("""[^@\s]+@[^@\s]+\.[^@\s]+""")
    }
}