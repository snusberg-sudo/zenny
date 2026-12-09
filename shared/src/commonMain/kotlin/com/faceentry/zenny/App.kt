package com.faceentry.zenny

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.faceentry.zenny.di.AppContainer
import com.faceentry.zenny.ui.main.AppFrame
import com.faceentry.zenny.ui.theme.InLanguage
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.resolve
import com.faceentry.zenny.data.domain.ZennyThemeMode

val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("AppContainer not provided")
}

@Composable
fun App(
    container: AppContainer,
    /** Lets the platform match its status bar to the theme shown; `follows` is true while that is the phone's own. */
    onThemeChange: (dark: Boolean, follows: Boolean) -> Unit = { _, _ -> }
) {
    val themeMode by container.settingsRepository.themeMode.collectAsStateWithLifecycle()
    val dark = themeMode.resolve() == ZennyThemeMode.Dark
    val language by container.settingsRepository.language.collectAsStateWithLifecycle()
    val animations by container.settingsRepository.animations.collectAsStateWithLifecycle()
    SideEffect { onThemeChange(dark, themeMode == null) }

    CompositionLocalProvider(LocalAppContainer provides container) { InLanguage(language) {
        ZennyTheme(darkTheme = dark, animations = animations) { AppFrame() }
    } }
}
