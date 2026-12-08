package com.faceentry.zenny.ui.theme

import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

@Composable
internal actual fun PlatformLanguage(tag: String?, content: @Composable () -> Unit) {
    val phone = LocalConfiguration.current
    val resources = LocalContext.current.resources
    val chosen = remember(phone, tag) {
        if (tag == null) phone else Configuration(phone).apply { setLocale(Locale.forLanguageTag(tag)) }
    }
    // Here rather than in an effect: the strings below are read in this same pass. Turning the phone puts its own language back.
    if (tag != null) {
        if (Locale.getDefault().language != tag) Locale.setDefault(Locale.forLanguageTag(tag))
        useFor(resources, chosen)
    }
    // One path for both cases: a first choice must not rebuild the screen it was made on.
    CompositionLocalProvider(LocalConfiguration provides chosen, content = content)
}

// The replacement, createConfigurationContext, would hide the Activity from everything below.
@Suppress("DEPRECATION")
private fun useFor(resources: Resources, chosen: Configuration) {
    if (resources.configuration.locales[0] != chosen.locales[0]) resources.updateConfiguration(chosen, resources.displayMetrics)
}
