package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.AppLanguage
import com.faceentry.zenny.data.domain.HomeConfig
import com.faceentry.zenny.data.domain.HomeSection
import com.faceentry.zenny.data.domain.ZennyThemeMode
import com.faceentry.zenny.data.local.InMemoryPreferencesStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    @Test
    fun `auto theme clears the saved choice`() {
        val prefs = InMemoryPreferencesStore()
        val repo = SettingsRepository(prefs)
        repo.setThemeMode(ZennyThemeMode.Dark)

        repo.setThemeMode(null)

        assertNull(repo.themeMode.value)
        assertNull(SettingsRepository(prefs).themeMode.value)
    }

    @Test
    fun `no language follows the phone`() {
        assertNull(SettingsRepository(InMemoryPreferencesStore()).language.value)
    }

    @Test
    fun `the language is saved`() {
        val prefs = InMemoryPreferencesStore()

        SettingsRepository(prefs).setLanguage(AppLanguage.Japanese)

        assertEquals(AppLanguage.Japanese, SettingsRepository(prefs).language.value)
    }

    @Test
    fun `animations are on until turned off`() {
        assertEquals(true, SettingsRepository(InMemoryPreferencesStore()).animations.value)
    }

    @Test
    fun `turning animations off is saved`() {
        val prefs = InMemoryPreferencesStore()
        SettingsRepository(prefs).setAnimations(false)

        assertEquals("off", prefs.getString("animations"))
        assertEquals(false, SettingsRepository(prefs).animations.value)
    }

    @Test
    fun `moving a section keeps the others in order`() {
        val config = HomeConfig()

        assertEquals(listOf(HomeSection.Days, HomeSection.Everyday, HomeSection.Bills, HomeSection.Latest), config.moved(HomeSection.Days, 0).order)
        assertEquals(listOf(HomeSection.Bills, HomeSection.Latest, HomeSection.Everyday, HomeSection.Days), config.moved(HomeSection.Everyday, 2).order)
        assertEquals(config.order, config.moved(HomeSection.Everyday, -1).order)
        assertEquals(HomeSection.Everyday, config.moved(HomeSection.Everyday, 9).order.last())
    }

    @Test
    fun `a fresh install is not welcomed`() {
        assertFalse(SettingsRepository(InMemoryPreferencesStore()).welcomed.value)
    }

    @Test
    fun `welcomed survives a restart`() {
        val prefs = InMemoryPreferencesStore()
        val repo = SettingsRepository(prefs)
        repo.setWelcomed()

        assertTrue(repo.welcomed.value)
        assertTrue(SettingsRepository(prefs).welcomed.value)
    }
}
