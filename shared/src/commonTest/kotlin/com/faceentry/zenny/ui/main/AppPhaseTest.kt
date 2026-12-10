package com.faceentry.zenny.ui.main

import com.faceentry.zenny.data.local.InMemoryPreferencesStore
import com.faceentry.zenny.data.remote.InMemoryTokenStore
import com.faceentry.zenny.data.repository.AuthRepository
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.data.repository.SettingsRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppPhaseTest : MainDispatcherTest() {
    private val tokens = InMemoryTokenStore()
    private val prefs = InMemoryPreferencesStore()
    private var status = HttpStatusCode.OK
    private var recurringStatus = HttpStatusCode.OK
    private var beforeSignOut: suspend () -> Unit = {}
    private lateinit var auth: AuthRepository
    private lateinit var transactions: TransactionRepository

    private fun viewModel(): AppViewModel {
        val api = testApi(tokens) { request ->
            when {
                "recurring" in request.url.encodedPath -> json(listJson(), recurringStatus)
                "expenses" in request.url.encodedPath -> json(listJson(expenseJson(1)), status)
                else -> json(listJson(), status)
            }
        }
        auth = AuthRepository(api, tokens, { beforeSignOut() }) {}
        transactions = TransactionRepository(api)
        val payments = PaymentMethodRepository(api)
        return AppViewModel(
            auth,
            transactions,
            CategoryRepository(api),
            payments,
            RecurringRepository(api, transactions, payments),
            SettingsRepository(prefs)
        )
    }

    private suspend fun ready(): AppViewModel {
        tokens.save("token")
        return viewModel().also { vm -> vm.phase.awaitState { it == AppPhase.Ready } }
    }

    @Test
    fun `a saved session loads then is ready`() = runTest {
        ready()

        assertEquals(listOf("1"), transactions.transactions.value.map { it.id })
    }

    @Test
    fun `no session shows sign in`() = runTest {
        val vm = viewModel()
        assertEquals(AppPhase.SignedOut(expired = false), vm.phase.awaitState { it != AppPhase.Starting })

        tokens.save("token")
        vm.onSignedIn()

        vm.phase.awaitState { it == AppPhase.Ready }
    }

    @Test
    fun `a failed load can be retried`() = runTest {
        tokens.save("token")
        status = HttpStatusCode.Forbidden
        val vm = viewModel()
        assertEquals(AppPhase.Failed(Res.string.err_generic), vm.phase.awaitState { it is AppPhase.Failed })

        status = HttpStatusCode.OK
        vm.retry()

        vm.phase.awaitState { it == AppPhase.Ready }
    }

    @Test
    fun `bills that will not load do not hold the app up`() = runTest {
        recurringStatus = HttpStatusCode.Forbidden

        ready()
    }

    @Test
    fun `signing out is not called expired`() = runTest {
        val vm = ready()
        val flushed = CompletableDeferred<Unit>()
        beforeSignOut = { flushed.await() }

        vm.signOut()
        vm.signOut()
        assertEquals(AppPhase.Leaving, vm.phase.value, "leaves at once, whatever still has to be sent")
        flushed.complete(Unit)

        assertEquals(AppPhase.SignedOut(expired = false), vm.phase.awaitState { it is AppPhase.SignedOut })
    }

    @Test
    fun `a rejected token is`() = runTest {
        val vm = ready()

        auth.endSession()

        assertEquals(AppPhase.SignedOut(expired = true), vm.phase.awaitState { it is AppPhase.SignedOut })
    }

    @Test
    fun `a token ending while its data loads is not a failed load`() = runTest {
        tokens.save("token")
        status = HttpStatusCode.Forbidden
        val vm = viewModel()
        // Whatever the load says after this, the session is over.
        auth.endSession()

        assertEquals(AppPhase.SignedOut(expired = true), vm.phase.awaitState { it is AppPhase.SignedOut })
    }

    @Test
    fun `a first start without a session shows the welcome`() = runTest {
        val vm = viewModel()
        vm.phase.awaitState { it is AppPhase.SignedOut }

        assertTrue(vm.showWelcome.awaitState { it })
    }

    @Test
    fun `finishing the welcome hides it and remembers`() = runTest {
        val vm = viewModel()
        vm.showWelcome.awaitState { it }

        vm.finishWelcome()

        assertFalse(vm.showWelcome.awaitState { !it })
        val restarted = viewModel()
        restarted.phase.awaitState { it is AppPhase.SignedOut }
        assertFalse(restarted.showWelcome.value)
    }

    @Test
    fun `signing out after the app was ready never shows the welcome`() = runTest {
        val vm = ready()

        vm.signOut()
        vm.phase.awaitState { it is AppPhase.SignedOut }

        assertFalse(vm.showWelcome.value)
        assertTrue(SettingsRepository(prefs).welcomed.value)
    }

    @Test
    fun `a start with a session never shows the welcome`() = runTest {
        val vm = ready()

        assertFalse(vm.showWelcome.value)
        assertTrue(SettingsRepository(prefs).welcomed.value)
    }

    @Test
    fun `leaving halfway through the welcome shows it again`() = runTest {
        val first = viewModel()
        first.showWelcome.awaitState { it }

        val second = viewModel()
        second.phase.awaitState { it is AppPhase.SignedOut }
        assertTrue(second.showWelcome.awaitState { it })
    }
}
