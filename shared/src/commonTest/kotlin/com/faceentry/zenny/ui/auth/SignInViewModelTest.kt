package com.faceentry.zenny.ui.auth

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.faceentry.zenny.data.local.InMemoryPreferencesStore
import com.faceentry.zenny.data.remote.InMemoryTokenStore
import com.faceentry.zenny.data.repository.AuthRepository
import com.faceentry.zenny.data.repository.SettingsRepository
import com.faceentry.zenny.di.AppContainer
import com.faceentry.zenny.di.ZennyConfig
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import zenny.shared.generated.resources.err_offline
import zenny.shared.generated.resources.err_server
import zenny.shared.generated.resources.login_err_credentials
import zenny.shared.generated.resources.login_err_email
import zenny.shared.generated.resources.login_err_locked
import zenny.shared.generated.resources.login_err_password
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SignInViewModelTest : MainDispatcherTest() {
    private val loginOk = """{"token":"7|tok","user":{"id":1,"name":"T","email":"t@e.co","base_currency":"JPY"}}"""

    private val settings = SettingsRepository(InMemoryPreferencesStore())

    private fun viewModel(
        recorded: RecordedRequests = RecordedRequests(),
        tokens: InMemoryTokenStore = InMemoryTokenStore(),
        handler: suspend io.ktor.client.engine.mock.MockRequestHandleScope.(io.ktor.client.request.HttpRequestData) -> io.ktor.client.request.HttpResponseData = { json(loginOk) }
    ) = SignInViewModel(AuthRepository(testApi(tokens, recorded, handler), tokens) {}, settings)

    private fun SignInViewModel.fill(email: String, password: String) {
        this.email.setTextAndPlaceCursorAtEnd(email)
        this.password.setTextAndPlaceCursorAtEnd(password)
    }

    @Test
    fun `an invalid email is rejected before any request`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded)
        vm.fill("not-an-email", "password1")

        vm.submit()

        assertEquals(SignInField.Email, vm.state.value.error?.field)
        assertEquals(Res.string.login_err_email, vm.state.value.error?.message)
        assertFalse(vm.state.value.submitting)
        assertEquals(0, recorded.count)
    }

    @Test
    fun `a short password is rejected before any request`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded)
        vm.fill("t@e.co", "1234567")

        vm.submit()

        assertEquals(SignInField.Password, vm.state.value.error?.field)
        assertEquals(Res.string.login_err_password, vm.state.value.error?.message)
        assertEquals(0, recorded.count)
    }

    @Test
    fun `eight characters is enough`() = runTest {
        val vm = viewModel()
        vm.fill("t@e.co", "12345678")

        vm.submit()

        assertTrue(vm.state.awaitState { it.signedIn }.signedIn)
    }

    @Test
    fun `successful sign in stores the token and flags success`() = runTest {
        val tokens = InMemoryTokenStore()
        val vm = viewModel(tokens = tokens)
        vm.fill("  t@e.co  ", "password1")

        vm.submit()
        val state = vm.state.awaitState { it.signedIn }

        assertNull(state.error)
        assertFalse(state.submitting)
        assertEquals("7|tok", tokens.accessToken())
    }

    @Test
    fun `wrong credentials show the credentials message`() = runTest {
        val vm = viewModel { json("{}", HttpStatusCode.Unauthorized) }
        vm.fill("t@e.co", "password1")

        vm.submit()
        val state = vm.state.awaitState { it.error != null }

        assertEquals(Res.string.login_err_credentials, state.error?.message)
        assertFalse(state.signedIn)
        assertFalse(state.submitting)
    }

    @Test
    fun `too many attempts shows the lockout message`() = runTest {
        val vm = viewModel { json("{}", HttpStatusCode.TooManyRequests) }
        vm.fill("t@e.co", "password1")

        vm.submit()

        assertEquals(Res.string.login_err_locked, vm.state.awaitState { it.error != null }.error?.message)
    }

    @Test
    fun `a server error shows the server message`() = runTest {
        val vm = viewModel { json("{}", HttpStatusCode.InternalServerError) }
        vm.fill("t@e.co", "password1")

        vm.submit()

        assertEquals(Res.string.err_server, vm.state.awaitState { it.error != null }.error?.message)
    }

    @Test
    fun `no connection shows the offline message`() = runTest {
        val vm = viewModel { throw IOException("no route") }
        vm.fill("t@e.co", "password1")

        vm.submit()

        assertEquals(Res.string.err_offline, vm.state.awaitState { it.error != null }.error?.message)
    }

    @Test
    fun `an unreadable reply shows the generic message`() = runTest {
        val vm = viewModel { json("{ nope") }
        vm.fill("t@e.co", "password1")

        vm.submit()

        assertEquals(Res.string.err_generic, vm.state.awaitState { it.error != null }.error?.message)
    }

    @Test
    fun `editing a field clears the error`() = runTest {
        val vm = viewModel()
        vm.fill("bad", "password1")
        vm.submit()
        assertTrue(vm.state.value.error != null)

        vm.onFieldEdited()

        assertNull(vm.state.value.error)
    }

    @Test
    fun `password visibility toggles`() = runTest {
        val vm = viewModel()

        vm.togglePasswordVisibility()
        assertTrue(vm.state.value.passwordVisible)
        vm.togglePasswordVisibility()
        assertFalse(vm.state.value.passwordVisible)
    }

    @Test
    fun `consuming the success event resets it and drops the password`() = runTest {
        val vm = viewModel()
        vm.fill("t@e.co", "password1")
        vm.submit()
        vm.state.awaitState { it.signedIn }

        vm.onSignedInHandled()

        assertFalse(vm.state.value.signedIn, "otherwise signing out would bounce straight back in")
        assertEquals("", vm.password.text.toString())
    }

    @Test
    fun `the email is kept after sign in and cleared when the session ends`() = runTest {
        val container = AppContainer(ZennyConfig("http://localhost/", sampleData = true))
        val vm = SignInViewModel(container.authRepository, container.settingsRepository)
        vm.fill(" t@e.co ", "12345678")

        vm.submit()
        vm.state.awaitState { it.signedIn }
        assertEquals("t@e.co", container.settingsRepository.accountEmail.value)

        container.authRepository.endSession()
        assertNull(container.settingsRepository.accountEmail.value)
    }

    @Test
    fun `a failed sign in keeps no email`() = runTest {
        val vm = viewModel(handler = { json("{}", HttpStatusCode.Unauthorized) })
        vm.fill("t@e.co", "12345678")

        vm.submit()
        vm.state.awaitState { it.error != null }

        assertNull(settings.accountEmail.value)
    }

    @Test
    fun `wrong password and no connection are form errors`() = runTest {
        val wrong = viewModel { json("{}", HttpStatusCode.Unauthorized) }
        val offline = viewModel { throw IOException("no route") }

        for (vm in listOf(wrong, offline)) {
            vm.fill("t@e.co", "password1")
            vm.submit()
            assertNull(vm.state.awaitState { it.error != null }.error?.field, "shown above the button, not under a field")
        }
    }
}
