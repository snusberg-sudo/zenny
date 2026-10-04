package com.faceentry.zenny.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer

@Composable
fun SettingsRoute(
    onManageCategories: () -> Unit,
    onManagePaymentMethods: () -> Unit,
    onRecurring: () -> Unit,
    onExportCsv: () -> Unit,
    viewModel: SettingsViewModel = LocalAppContainer.current.let { container ->
        viewModel {
            SettingsViewModel(
                container.authRepository,
                container.categoryRepository,
                container.paymentMethodRepository,
                container.settingsRepository,
                container.recurringRepository
            )
        }
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    SettingsScreen(
        state = state,
        onThemeChange = viewModel::setThemeMode,
        onManageCategories = onManageCategories,
        onManagePaymentMethods = onManagePaymentMethods,
        onRecurring = onRecurring,
        onExportCsv = onExportCsv,
        onSignOut = viewModel::signOut
    )
}