package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.AppLanguage
import com.faceentry.zenny.data.domain.HomeConfig
import com.faceentry.zenny.data.domain.HomeSection
import com.faceentry.zenny.data.domain.ZennyThemeMode
import com.faceentry.zenny.data.local.PreferencesStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepository(private val preferences: PreferencesStore) {
    private val _themeMode = MutableStateFlow(
        preferences.getString(KEY_THEME_MODE)
            ?.let { saved -> ZennyThemeMode.entries.firstOrNull { it.name == saved } }
    )

    /** `null` until the user picks one; the UI then follows the system setting. */
    val themeMode: StateFlow<ZennyThemeMode?> = _themeMode.asStateFlow()

    /** `null` goes back to following the system. */
    fun setThemeMode(mode: ZennyThemeMode?) {
        preferences.putString(KEY_THEME_MODE, mode?.name.orEmpty())
        _themeMode.value = mode
    }

    private val _language = MutableStateFlow(preferences.getString(KEY_LANGUAGE)?.let { saved -> AppLanguage.entries.firstOrNull { it.tag == saved } })

    /** `null` until one is picked; the app then follows the phone. */
    val language: StateFlow<AppLanguage?> = _language.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        preferences.putString(KEY_LANGUAGE, language.tag)
        _language.value = language
    }

    private val _accountEmail = MutableStateFlow(preferences.getString(KEY_EMAIL)?.ifEmpty { null })

    /** Who is signed in, for Settings. `null` when signed out, or signed in before this was kept. */
    val accountEmail: StateFlow<String?> = _accountEmail.asStateFlow()

    fun setAccountEmail(email: String?) {
        preferences.putString(KEY_EMAIL, email.orEmpty())
        _accountEmail.value = email
    }

    private val _homeConfig = MutableStateFlow(preferences.getString(KEY_HOME_CONFIG)?.toHomeConfig() ?: HomeConfig())
    val homeConfig: StateFlow<HomeConfig> = _homeConfig.asStateFlow()

    fun setHomeConfig(config: HomeConfig) {
        preferences.putString(KEY_HOME_CONFIG, config.saved())
        _homeConfig.value = config
    }

    private val _animations = MutableStateFlow(preferences.getString(KEY_ANIMATIONS) != OFF)

    /** On until turned off. Off moves nothing, as if the phone asked for less motion. */
    val animations: StateFlow<Boolean> = _animations.asStateFlow()

    fun setAnimations(on: Boolean) {
        preferences.putString(KEY_ANIMATIONS, if (on) ON else OFF)
        _animations.value = on
    }

    private val _welcomed = MutableStateFlow(preferences.getString(KEY_WELCOMED) == ON)

    /** Set once the welcome is finished or the app has reached Ready; never cleared. */
    val welcomed: StateFlow<Boolean> = _welcomed.asStateFlow()

    fun setWelcomed() {
        preferences.putString(KEY_WELCOMED, ON)
        _welcomed.value = true
    }

    private companion object {
        const val KEY_ANIMATIONS = "animations"
        const val KEY_WELCOMED = "welcomed"
        const val ON = "on"
        const val OFF = "off"
        const val KEY_EMAIL = "account_email"
        const val KEY_LANGUAGE = "language"
        const val KEY_HOME_CONFIG = "home_config"
        const val KEY_THEME_MODE = "theme_mode"
    }
}

/** "Everyday,Bills,Latest,-Days|left": the order, with a minus on what is hidden. */
private fun HomeConfig.saved(): String =
    order.joinToString(",") { if (it in hidden) "-${it.name}" else it.name } + if (showLeft) "|left" else "|"

/** Null unless every section is there exactly once. */
private fun String.toHomeConfig(): HomeConfig? {
    val names = substringBefore('|').split(',')
    val order = names.mapNotNull { name -> HomeSection.entries.firstOrNull { it.name == name.removePrefix("-") } }
    if (names.size != order.size || order.toSet().size != HomeSection.entries.size || order.size != HomeSection.entries.size) return null
    return HomeConfig(order, order.filterIndexedTo(mutableSetOf()) { i, _ -> names[i].startsWith("-") }, substringAfter('|', "") == "left")
}
