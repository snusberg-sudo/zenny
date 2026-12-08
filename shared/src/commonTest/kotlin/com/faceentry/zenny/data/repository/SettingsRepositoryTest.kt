package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.HomeConfig
import com.faceentry.zenny.data.domain.HomeSection
import com.faceentry.zenny.data.domain.ZennyThemeMode
import com.faceentry.zenny.data.local.InMemoryPreferencesStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SettingsRepositoryTest {

    @Test
    fun `no theme is chosen until the user picks one`() {
        assertNull(SettingsRepository(InMemoryPreferencesStore()).themeMode.value)
    }

    @Test
    fun `choosing a theme updates the flow and is saved`() {
        val prefs = InMemoryPreferencesStore()
        val repo = SettingsRepository(prefs)

        repo.setThemeMode(ZennyThemeMode.Dark)

        assertEquals(ZennyThemeMode.Dark, repo.themeMode.value)
        assertEquals("Dark", prefs.getString("theme_mode"))
    }

    @Test
    fun `a saved theme survives a new repository`() {
        val prefs = InMemoryPreferencesStore()
        SettingsRepository(prefs).setThemeMode(ZennyThemeMode.Dark)

        assertEquals(ZennyThemeMode.Dark, SettingsRepository(prefs).themeMode.value)
    }

    @Test
    fun `an unrecognised saved value is ignored`() {
        val prefs = InMemoryPreferencesStore().apply { putString("theme_mode", "Sepia") }

        assertNull(SettingsRepository(prefs).themeMode.value)
    }

    @Test
    fun `the home layout is saved and restored`() {
        val prefs = InMemoryPreferencesStore()
        val config = HomeConfig(
            order = listOf(HomeSection.Latest, HomeSection.Days, HomeSection.Everyday, HomeSection.Bills),
            hidden = setOf(HomeSection.Bills, HomeSection.Days),
            showLeft = false
        )
        assertEquals(HomeConfig(), SettingsRepository(prefs).homeConfig.value)

        SettingsRepository(prefs).setHomeConfig(config)

        assertEquals(config, SettingsRepository(prefs).homeConfig.value)
    }

    @Test
    fun `an unreadable home layout gives the default`() {
        listOf("", "Latest", "Everyday,Everyday,Latest,Days|left", "Everyday,Bills,Latest,Clock|left").forEach { saved ->
            val prefs = InMemoryPreferencesStore().apply { putString("home_config", saved) }

            assertEquals(HomeConfig(), SettingsRepository(prefs).homeConfig.value, saved)
        }
    }
}
