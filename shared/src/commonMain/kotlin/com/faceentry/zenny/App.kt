package com.faceentry.zenny

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.faceentry.zenny.di.AppContainer
import com.faceentry.zenny.navigation.Home
import com.faceentry.zenny.navigation.MainShell
import com.faceentry.zenny.navigation.SignIn
import com.faceentry.zenny.navigation.ZennyNavConfig
import com.faceentry.zenny.ui.auth.SignInRoute
import com.faceentry.zenny.ui.components.MainShellPortal
import com.faceentry.zenny.ui.home.HomeRoute
import com.faceentry.zenny.ui.theme.ZennyTheme

val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("AppContainer not provided")
}

@Composable
fun App(container: AppContainer) {
    CompositionLocalProvider(LocalAppContainer provides container) {
        ZennyTheme {
            val backStack = rememberNavBackStack(ZennyNavConfig, SignIn)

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
                            onAddExpense = {},
                            onSignedOut = {}
                        )
                    }
                }
            )
        }
    }
}