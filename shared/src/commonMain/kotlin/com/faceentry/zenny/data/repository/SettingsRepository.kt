package com.faceentry.zenny.data.repository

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

    fun setThemeMode(mode: ZennyThemeMode) {
        preferences.putString(KEY_THEME_MODE, mode.name)
        _themeMode.value = mode
    }

    private companion object {
        const val KEY_THEME_MODE = "theme_mode"
    }
}
