package com.faceentry.zenny.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun SettingsRoute(
    onManageCategories: () -> Unit,
    onManagePaymentMethods: () -> Unit,
    onRecurring: () -> Unit,
    onExportCsv: () -> Unit,
    onSignedOut: () -> Unit,
    viewModel: SettingsViewModel = viewModel { SettingsViewModel() }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    SettingsScreen(
        state = state,
        onThemeChange = viewModel::setThemeMode,
        onManageCategories = onManageCategories,
        onManagePaymentMethods = onManagePaymentMethods,
        onRecurring = onRecurring,
        onExportCsv = onExportCsv,
        onSignOut = { viewModel.signOut(onSignedOut) }
    )
}