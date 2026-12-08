package com.faceentry.zenny.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer

@Composable
fun SignInRoute(
    onSignedIn: () -> Unit,
    onForgotPassword: () -> Unit,
    onCreateAccount: () -> Unit,
) {
    val container = LocalAppContainer.current
    val viewModel: SignInViewModel = viewModel { SignInViewModel(container.authRepository, container.settingsRepository) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        snapshotFlow { viewModel.email.text to viewModel.password.text }
            .collect { viewModel.onFieldEdited() }
    }

    LaunchedEffect(state.signedIn) {
        if (state.signedIn) {
            onSignedIn()
            viewModel.onSignedInHandled()
        }
    }

    SignInScreen(
        email = viewModel.email,
        password = viewModel.password,
        state = state,
        onTogglePasswordVisibility = viewModel::togglePasswordVisibility,
        onSubmit = viewModel::submit,
        onForgotPassword = onForgotPassword,
        onCreateAccount = onCreateAccount
    )

}