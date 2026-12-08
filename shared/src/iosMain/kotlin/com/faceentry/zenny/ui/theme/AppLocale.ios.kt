package com.faceentry.zenny.ui.theme

import androidx.compose.runtime.Composable
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

@Composable
internal actual fun PlatformLanguage(tag: String?, content: @Composable () -> Unit) {
    // Here rather than in an effect: the strings below are read in this same pass.
    if (tag != null && (NSLocale.preferredLanguages.firstOrNull() as? String)?.startsWith(tag) != true) {
        NSUserDefaults.standardUserDefaults.setObject(listOf(tag), "AppleLanguages")
    }
    content()
}
