package com.faceentry.zenny.ui.auth

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyError
import com.faceentry.zenny.data.repository.AuthRepository
import com.faceentry.zenny.data.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import zenny.shared.generated.resources.err_offline
import zenny.shared.generated.resources.err_server
import zenny.shared.generated.resources.err_timeout
import zenny.shared.generated.resources.login_err_credentials
import zenny.shared.generated.resources.login_err_email
import zenny.shared.generated.resources.login_err_locked
import zenny.shared.generated.resources.login_err_password

enum class SignInField { Email, Password }

@Immutable
data class SignInError(
    /** `null` when it is about neither: shown above the button. */
    val field: SignInField?,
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
    private val authRepository: AuthRepository,
    private val settings: SettingsRepository
) : ViewModel() {
    val email = TextFieldState()
    val password = TextFieldState()

    private val _state = MutableStateFlow(SignInUiState())
    val state: StateFlow<SignInUiState> = _state.asStateFlow()

    fun togglePasswordVisibility() {
        _state.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun submit() {
        if (_state.value.submitting) return
        val emailText = email.text.toString().trim()
        val passwordText = password.text.toString()

        val error = when {
            !EMAIL_PATTERN.matches(emailText) ->
                SignInError(SignInField.Email, Res.string.login_err_email)

            passwordText.length < MIN_PASSWORD_LENGTH ->
                SignInError(SignInField.Password, Res.string.login_err_password)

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
                is ApiResult.Success -> {
                    settings.setAccountEmail(emailText)
                    _state.update { it.copy(submitting = false, signedIn = true) }
                }
                is ApiResult.Failure -> {
                    _state.update { it.copy(submitting = false, error = result.error.toSignInError()) }
                }
            }
        }
    }

    /**
     * This ViewModel outlives the sign-in screen, so once navigation has happened the event
     * is consumed and the password dropped; otherwise signing out would bounce straight back in.
     */
    fun onSignedInHandled() {
        password.clearText()
        _state.update { it.copy(signedIn = false, passwordVisible = false) }
    }

    fun onFieldEdited() {
        _state.update { if (it.error != null) it.copy(error = null) else it }
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 8
        val EMAIL_PATTERN = Regex("""[^@\s]+@[^@\s]+\.[^@\s]+""")
    }
}

private fun ZennyError.toSignInError() = SignInError(
    field = null,
    message = when (this) {
        ZennyError.Unauthorized -> Res.string.login_err_credentials
        ZennyError.Offline -> Res.string.err_offline
        ZennyError.Timeout -> Res.string.err_timeout
        is ZennyError.Http -> if (status == 429) Res.string.login_err_locked else Res.string.err_server
        is ZennyError.Unexpected -> Res.string.err_generic
    }
)