package com.faceentry.zenny.ui.auth

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.ZennyError
import com.faceentry.zenny.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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

class SignInViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {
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
            _state.update {
                it.copy(error = error)
            }
            return
        }

        _state.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            when (val result = authRepository.signIn(emailText, passwordText)) {
                is ApiResult.Success ->
                    _state.update { it.copy(submitting = false, signedIn = true) }
                is ApiResult.Failure ->
                    _state.update { it.copy(submitting = false, error = result.error.toSignInError()) }
            }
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

private fun ZennyError.toSignInError() = SignInError(
    field = SignInField.password,
    message = when (this) {
        ZennyError.Unauthorized -> Res.string.login_err_email
        else -> Res.string.login_err_email
    }
)