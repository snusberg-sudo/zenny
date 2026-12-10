package com.faceentry.zenny.di

import com.faceentry.zenny.data.remote.InMemoryTokenStore
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.ui.main.AppPhase
import com.faceentry.zenny.ui.main.AppViewModel
import io.ktor.client.engine.mock.MockEngine
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The session and the repositories, wired together as the app does it. */
class AppContainerTest : MainDispatcherTest() {
    private val tokens = InMemoryTokenStore()
    private var status = HttpStatusCode.OK
    private val asked = CompletableDeferred<Unit>()
    private var answer = CompletableDeferred(Unit)

    private val container = AppContainer(
        ZennyConfig("http://test.local/"), tokens,
        engine = MockEngine {
            if (!answer.isCompleted) asked.complete(Unit)
            answer.await()
            json(listJson(), status)
        }
    )

    private fun viewModel() = AppViewModel(
        container.authRepository, container.transactionRepository, container.categoryRepository,
        container.paymentMethodRepository, container.recurringRepository, container.settingsRepository
    )

    @Test
    fun `a token the server rejects at startup leads to sign in`() = runTest {
        tokens.save("old")
        status = HttpStatusCode.Unauthorized

        assertEquals(AppPhase.SignedOut(expired = true), viewModel().phase.awaitState { it is AppPhase.SignedOut })
    }

    @Test
    fun `signing out does not wait for a list that never comes`() = runTest {
        tokens.save("token")
        val vm = viewModel()
        vm.phase.awaitState { it == AppPhase.Ready }
        answer = CompletableDeferred()
        backgroundScope.launch { container.transactionRepository.refresh(force = true) }
        asked.await()

        vm.signOut()

        assertEquals(AppPhase.SignedOut(expired = false), vm.phase.awaitState { it is AppPhase.SignedOut })
    }
}
