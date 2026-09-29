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
import androidx.navigation3.ui.NavDisplay
import com.faceentry.zenny.di.AppContainer
import com.faceentry.zenny.navigation.MainShell
import com.faceentry.zenny.navigation.SignIn
import com.faceentry.zenny.navigation.ZennyNavConfig
import com.faceentry.zenny.ui.auth.SignInRoute
import com.faceentry.zenny.ui.components.MainShellPortal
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
        entryProvider = entryProvider {
            entry<SignIn> {
                SignInRoute(
                    onSignedIn = { backStack.apply { clear(); add(MainShell) } },
                    onForgotPassword = { },
                    onCreateAccount = { }
                )
            }
            entry<MainShell> {
                MainShellPortal(
                    rootBackStack = backStack,
                    onAddExpense = {}
                )
            }
        }
    )
}
