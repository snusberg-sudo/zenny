package com.faceentry.zenny.ui.settings

import com.faceentry.zenny.data.domain.ZennyThemeMode
import com.faceentry.zenny.data.local.InMemoryPreferencesStore
import com.faceentry.zenny.data.remote.InMemoryTokenStore
import com.faceentry.zenny.data.repository.AuthRepository
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.SettingsRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SettingsViewModelTest : MainDispatcherTest() {

    private class Fixture(
        val tokens: InMemoryTokenStore = InMemoryTokenStore().apply { /* signed in */ },
        val settings: SettingsRepository = SettingsRepository(InMemoryPreferencesStore()),
        handler: suspend io.ktor.client.engine.mock.MockRequestHandleScope.(io.ktor.client.request.HttpRequestData) -> io.ktor.client.request.HttpResponseData
    ) {
        private val api = testApi(tokens, handler = handler)
        val auth = AuthRepository(api, tokens) {}
        val categories = CategoryRepository(api)
        val viewModel = SettingsViewModel(auth, categories, settings)
    }

    private val twoCategories = listJson(categoryJson(1, "Food"), categoryJson(2, "Rent"))

    @Test
    fun `category count appears once the list has loaded`() = runTest {
        val f = Fixture { json(twoCategories) }

        assertEquals(2, f.viewModel.state.awaitState { it.categoryCount != null }.categoryCount)
    }

    @Test
    fun `the count stays hidden when the list cannot be loaded`() = runTest {
        val f = Fixture { json("{}", HttpStatusCode.Forbidden) }

        // give the failed request time to finish, then check nothing was invented
        f.categories.refresh()
        assertNull(f.viewModel.state.value.categoryCount, "a wrong '0 categories' would be worse than no subtitle")
    }

    @Test
    fun `the count follows changes to the list`() = runTest {
        val f = Fixture { json(twoCategories) }
        f.viewModel.state.awaitState { it.categoryCount == 2 }

        f.categories.clear()
        f.categories.refresh()

        assertEquals(2, f.viewModel.state.awaitState { it.categoryCount == 2 }.categoryCount)
    }

    @Test
    fun `theme starts as following the system and updates when chosen`() = runTest {
        val f = Fixture { json(twoCategories) }
        assertNull(f.viewModel.state.value.themeMode)

        f.viewModel.setThemeMode(ZennyThemeMode.Dark)

        assertEquals(ZennyThemeMode.Dark, f.viewModel.state.value.themeMode)
        assertEquals(ZennyThemeMode.Dark, f.settings.themeMode.value)
    }

    @Test
    fun `sign out clears the saved token`() = runTest {
        val tokens = InMemoryTokenStore().apply { save("7|tok") }
        val f = Fixture(tokens = tokens) { json(twoCategories) }

        f.viewModel.signOut()

        assertNull(tokens.accessToken())
    }
}
