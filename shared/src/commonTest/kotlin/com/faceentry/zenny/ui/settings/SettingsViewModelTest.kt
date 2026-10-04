package com.faceentry.zenny.ui.settings

import com.faceentry.zenny.data.domain.ZennyThemeMode
import com.faceentry.zenny.data.local.InMemoryPreferencesStore
import com.faceentry.zenny.data.remote.InMemoryTokenStore
import com.faceentry.zenny.data.repository.AuthRepository
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.data.repository.SettingsRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.recurringJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsViewModelTest : MainDispatcherTest() {

    private class Fixture(
        val tokens: InMemoryTokenStore = InMemoryTokenStore().apply { /* signed in */ },
        val settings: SettingsRepository = SettingsRepository(InMemoryPreferencesStore()),
        handler: suspend io.ktor.client.engine.mock.MockRequestHandleScope.(io.ktor.client.request.HttpRequestData) -> io.ktor.client.request.HttpResponseData
    ) {
        private val api = testApi(tokens, handler = handler)
        val auth = AuthRepository(api, tokens) {}
        val categories = CategoryRepository(api)
        val paymentMethods = PaymentMethodRepository(api)
        val recurring = RecurringRepository(api, TransactionRepository(api), paymentMethods)
        val viewModel = SettingsViewModel(auth, categories, paymentMethods, settings, recurring)

        /**
         * Waits for both list loads. Every test ends with this (or an equivalent wait): a reply landing
         * after the test has reset `Dispatchers.Main` fails whichever test runs next.
         */
        suspend fun settled(vm: SettingsViewModel = viewModel) =
            vm.state.awaitState { !it.categoriesLoading && !it.paymentMethodsLoading && !it.recurringLoading }
    }

    private val twoCategories = listJson(categoryJson(1, "Food"), categoryJson(2, "Rent"))
    private val twoMethods = listJson(paymentMethodJson(1, "Cash"), paymentMethodJson(2, "Credit card", "credit_card"))

    @Test
    fun `category count appears once the list has loaded`() = runTest {
        val f = Fixture { json(twoCategories) }

        assertEquals(2, f.viewModel.state.awaitState { it.categoryCount != null }.categoryCount)
        f.settled()
    }

    @Test
    fun `the count stays hidden when the list cannot be loaded`() = runTest {
        val f = Fixture { json("{}", HttpStatusCode.Forbidden) }

        // give the failed request time to finish, then check nothing was invented
        f.categories.refresh()
        assertNull(f.viewModel.state.value.categoryCount, "a wrong '0 categories' would be worse than no subtitle")
        f.settled()
    }

    @Test
    fun `the count follows changes to the list`() = runTest {
        val f = Fixture { json(twoCategories) }
        f.viewModel.state.awaitState { it.categoryCount == 2 }

        f.categories.clear()
        f.categories.refresh()

        assertEquals(2, f.viewModel.state.awaitState { it.categoryCount == 2 }.categoryCount)
        f.settled()
    }

    @Test
    fun `theme starts as following the system and updates when chosen`() = runTest {
        val f = Fixture { json(twoCategories) }
        assertNull(f.viewModel.state.value.themeMode)

        f.viewModel.setThemeMode(ZennyThemeMode.Dark)

        assertEquals(ZennyThemeMode.Dark, f.viewModel.state.value.themeMode)
        assertEquals(ZennyThemeMode.Dark, f.settings.themeMode.value)
        f.settled()
    }

    @Test
    fun `sign out clears the saved token`() = runTest {
        val tokens = InMemoryTokenStore().apply { save("7|tok") }
        val f = Fixture(tokens = tokens) { json(twoCategories) }

        f.viewModel.signOut()

        assertNull(tokens.accessToken())
        f.settled()
    }

    @Test
    fun `payment method names appear once the list has loaded`() = runTest {
        val f = Fixture { request ->
            if ("payment-methods" in request.url.encodedPath) json(twoMethods) else json(twoCategories)
        }

        val state = f.viewModel.state.awaitState { it.paymentMethodNames != null }

        assertEquals(listOf("Cash", "Credit card"), state.paymentMethodNames)
        f.settled()
    }

    @Test
    fun `payment method names stay hidden when the list cannot be loaded`() = runTest {
        val f = Fixture { request ->
            if ("payment-methods" in request.url.encodedPath) json("{}", HttpStatusCode.Forbidden) else json(twoCategories)
        }

        f.paymentMethods.refresh()
        assertNull(f.viewModel.state.value.paymentMethodNames)
        f.settled()
    }

    @Test
    fun `summaries start out loading`() = runTest {
        // Hold every reply until the loading state has been checked; how soon an unheld reply lands differs by platform.
        val release = CompletableDeferred<Unit>()
        val f = Fixture { release.await(); json(twoCategories) }

        assertTrue(f.viewModel.state.value.categoriesLoading)
        assertTrue(f.viewModel.state.value.paymentMethodsLoading)

        release.complete(Unit)
        f.viewModel.state.awaitState { !it.categoriesLoading && !it.paymentMethodsLoading }
    }

    @Test
    fun `loading ends together with the count`() = runTest {
        val f = Fixture { json(twoCategories) }

        val state = f.viewModel.state.awaitState { !it.categoriesLoading }

        assertEquals(2, state.categoryCount, "never a frame with loading off and no count yet")
        f.settled()
    }

    @Test
    fun `a failed load stops the skeleton and shows no count`() = runTest {
        val f = Fixture { json("{}", HttpStatusCode.Forbidden) }

        val state = f.viewModel.state.awaitState { !it.categoriesLoading && !it.paymentMethodsLoading }

        assertNull(state.categoryCount)
        assertNull(state.paymentMethodNames)
    }

    @Test
    fun `an already loaded list skips the skeleton`() = runTest {
        val f = Fixture { json(twoCategories) }
        f.categories.refresh()

        val vm = SettingsViewModel(f.auth, f.categories, f.paymentMethods, f.settings, f.recurring)

        assertFalse(vm.state.value.categoriesLoading)
        assertEquals(2, vm.state.value.categoryCount)
        f.settled()
        f.settled(vm)
    }

    @Test
    fun `the recurring row sums active bills per month`() = runTest {
        val f = Fixture { request ->
            if ("recurring" in request.url.encodedPath) {
                json(listJson(
                    recurringJson(1, name = "Netflix", amount = "1590"),
                    recurringJson(2, name = "Prime", amount = "5900", frequency = "yearly"),
                    recurringJson(3, name = "Salary", amount = "280000", type = "income"),
                    recurringJson(4, name = "Old", amount = "999", isActive = false)
                ))
            } else {
                json(listJson())
            }
        }

        val state = f.settled()

        assertEquals(2, state.recurringCount)
        assertEquals(1590L + 492L, state.recurringMonthlyYen)
        assertFalse(state.recurringNone)
    }

    @Test
    fun `no recurring items says none yet`() = runTest {
        val f = Fixture { json(listJson()) }

        assertTrue(f.settled().recurringNone)
    }
}
