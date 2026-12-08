package com.faceentry.zenny.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.faceentry.zenny.data.domain.AppLanguage

/** Nothing reads this; a static local redraws everything below it when it changes, and keeps its state. */
private val LocalLanguage = staticCompositionLocalOf<AppLanguage?> { null }

/** Shows [content] in [language]; null follows the phone. */
@Composable
fun InLanguage(language: AppLanguage?, content: @Composable () -> Unit) = PlatformLanguage(language?.tag) {
    CompositionLocalProvider(LocalLanguage provides language, content = content)
}

/** Makes `stringResource` and the platform's own widgets use [tag]. */
@Composable
internal expect fun PlatformLanguage(tag: String?, content: @Composable () -> Unit)
