package com.faceentry.zenny.ui.auth

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.login_err_email
import zenny.shared.generated.resources.login_err_password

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

class SignInViewModel : ViewModel() {
    val email = TextFieldState()
    val password = TextFieldState()

    private val _state = MutableStateFlow(SignInUiState())
    val state: StateFlow<SignInUiState> = _state.asStateFlow()

    fun togglePasswordVisibility() {
        _state.value = _state.value.copy(passwordVisible = !_state.value.passwordVisible)
    }

    fun submit() {
        if (_state.value.submitting) return
        val emailText = email.text.toString().trim()
        val passwordText = password.text.toString()

        val error = when {
            !EMAIL_PATTERN.matches(emailText) ->
                SignInError(SignInField.email, Res.string.login_err_email)

            passwordText.length < MIN_PASSWORD_LENGTH ->
                SignInError(SignInField.password, Res.string.login_err_password)

            else -> null
        }

        if (error != null) {
            _state.value = _state.value.copy(error = error)
            return
        }

        _state.value = _state.value.copy(submitting = true, error = null)
        viewModelScope.launch {
            _state.value = _state.value.copy(submitting = false, signedIn = true)
        }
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