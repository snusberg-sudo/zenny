package com.faceentry.zenny

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.faceentry.zenny.navigation.ZennyMotion
import com.faceentry.zenny.di.AppContainer
import com.faceentry.zenny.navigation.AddRecurring
import com.faceentry.zenny.navigation.AddTransaction
import com.faceentry.zenny.navigation.Categories
import com.faceentry.zenny.navigation.EditRecurring
import com.faceentry.zenny.navigation.EditTransaction
import com.faceentry.zenny.navigation.TransactionDetail
import com.faceentry.zenny.navigation.MainShell
import com.faceentry.zenny.navigation.PaymentMethods
import com.faceentry.zenny.navigation.Recurring
import com.faceentry.zenny.navigation.SignIn
import com.faceentry.zenny.navigation.ZennyNavConfig
import com.faceentry.zenny.ui.auth.SignInRoute
import com.faceentry.zenny.ui.category.CategoryRoute
import com.faceentry.zenny.ui.transaction.AddTransactionRoute
import com.faceentry.zenny.ui.transaction.TransactionDetailRoute
import com.faceentry.zenny.ui.main.MainRoute
import com.faceentry.zenny.ui.settings.SettingsRoute
import com.faceentry.zenny.ui.payment.PaymentMethodRoute
import com.faceentry.zenny.ui.recurring.RecurringEditRoute
import com.faceentry.zenny.ui.recurring.RecurringRoute
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.resolve
import com.faceentry.zenny.data.domain.ZennyThemeMode

val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("AppContainer not provided")
}

@Composable
fun App(
    container: AppContainer,
    /** Lets the platform match status-bar icons to the theme actually shown. */
    onDarkThemeChange: (Boolean) -> Unit = {}
) {
    val themeMode by container.settingsRepository.themeMode.collectAsStateWithLifecycle()
    val dark = themeMode.resolve() == ZennyThemeMode.Dark
    SideEffect { onDarkThemeChange(dark) }

    CompositionLocalProvider(LocalAppContainer provides container) {
        ZennyTheme(darkTheme = dark) {
            // The saved token decides where we start; until it has been read, show just the background.
            var start by remember { mutableStateOf<NavKey?>(null) }
            LaunchedEffect(container) {
                start = if (container.authRepository.hasSession()) MainShell else SignIn
            }

            start?.let { AppNavigation(container, it) }
                ?: Box(Modifier.fillMaxSize().background(ZennyTheme.colors.background))
        }
    }
}

@Composable
private fun AppNavigation(container: AppContainer, start: NavKey) {
    val backStack = rememberNavBackStack(ZennyNavConfig, start)

    // Sign-out and a rejected token (401) both land here.
    LaunchedEffect(container) {
        container.authRepository.sessionEnded.collect {
            backStack.apply { clear(); add(SignIn) }
        }
    }

    NavDisplay(
        backStack = backStack,
        // Behind the animating screens, so the window colour (system theme) never flashes through.
        modifier = Modifier.background(ZennyTheme.colors.background),
        // Each entry gets its own ViewModels, cleared when it is popped: Add transaction opens with a blank form.
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        // Sign-in <-> app is a change of context, not a step deeper: fade through.
        transitionSpec = { ZennyMotion.fadeThrough() },
        popTransitionSpec = { ZennyMotion.fadeThrough() },
        entryProvider = entryProvider {
            entry<SignIn> {
                SignInRoute(
                    onSignedIn = { backStack.apply { clear(); add(MainShell) } },
                    onForgotPassword = { },
                    onCreateAccount = { }
                )
            }
            entry<MainShell> {
                MainRoute(
                    onAdd = { backStack.add(AddTransaction) },
                    onOpen = { id -> backStack.add(TransactionDetail(id)) },
                    onBills = { backStack.add(Recurring) }
                ) {
                    SettingsRoute(
                        onManageCategories = { backStack.add(Categories) },
                        onManagePaymentMethods = { backStack.add(PaymentMethods) },
                        onRecurring = { backStack.add(Recurring) },
                        onExportCsv = { }
                    )
                }
            }
            entry<Categories>(
                // Opens on top of Settings, so it slides in and back out along the same axis.
                metadata = NavDisplay.transitionSpec { ZennyMotion.push() } +
                    NavDisplay.popTransitionSpec { ZennyMotion.pop() }
            ) {
                CategoryRoute(onBack = { backStack.removeLastOrNull() })
            }
            entry<PaymentMethods>(
                metadata = NavDisplay.transitionSpec { ZennyMotion.push() } +
                    NavDisplay.popTransitionSpec { ZennyMotion.pop() }
            ) {
                PaymentMethodRoute(onBack = { backStack.removeLastOrNull() })
            }
            entry<Recurring>(
                metadata = NavDisplay.transitionSpec { ZennyMotion.push() } +
                    NavDisplay.popTransitionSpec { ZennyMotion.pop() }
            ) {
                RecurringRoute(
                    onBack = { backStack.removeLastOrNull() },
                    onAdd = { backStack.add(AddRecurring) },
                    onOpen = { id -> backStack.add(EditRecurring(id)) }
                )
            }
            entry<AddRecurring>(
                metadata = NavDisplay.transitionSpec { ZennyMotion.push() } +
                    NavDisplay.popTransitionSpec { ZennyMotion.pop() }
            ) {
                RecurringEditRoute(onDone = { backStack.removeLastOrNull() })
            }
            entry<EditRecurring>(
                metadata = NavDisplay.transitionSpec { ZennyMotion.push() } +
                    NavDisplay.popTransitionSpec { ZennyMotion.pop() }
            ) { key ->
                RecurringEditRoute(onDone = { backStack.removeLastOrNull() }, recurringId = key.id)
            }
            entry<AddTransaction>(
                metadata = NavDisplay.transitionSpec { ZennyMotion.push() } +
                    NavDisplay.popTransitionSpec { ZennyMotion.pop() }
            ) {
                AddTransactionRoute(onDone = { backStack.removeLastOrNull() })
            }
            entry<TransactionDetail>(
                metadata = NavDisplay.transitionSpec { ZennyMotion.push() } +
                    NavDisplay.popTransitionSpec { ZennyMotion.pop() }
            ) { key ->
                TransactionDetailRoute(
                    transactionId = key.id,
                    onBack = { backStack.removeLastOrNull() },
                    onEdit = { backStack.add(EditTransaction(key.id)) }
                )
            }
            entry<EditTransaction>(
                metadata = NavDisplay.transitionSpec { ZennyMotion.push() } +
                    NavDisplay.popTransitionSpec { ZennyMotion.pop() }
            ) { key ->
                AddTransactionRoute(onDone = { backStack.removeLastOrNull() }, transactionId = key.id)
            }
        }
    )
}
