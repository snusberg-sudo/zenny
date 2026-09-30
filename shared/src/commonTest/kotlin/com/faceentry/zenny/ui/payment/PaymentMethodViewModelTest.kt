package com.faceentry.zenny.ui.payment

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.testApi
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import zenny.shared.generated.resources.payment_method_err_name
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PaymentMethodViewModelTest : MainDispatcherTest() {
    private val list = listJson(
        paymentMethodJson(1, "Cash", "cash"),
        paymentMethodJson(2, "Credit card", "credit_card", note = "JCB 4412", isDefault = true)
    )

    private fun viewModel(
        recorded: RecordedRequests = RecordedRequests(),
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ) = PaymentMethodViewModel(PaymentMethodRepository(testApi(recorded = recorded, handler = handler)))

    @Test
    fun `payment methods load on start`() = runTest {
        val vm = viewModel { json(list) }

        val state = vm.state.awaitState { it.paymentMethods.isNotEmpty() && !it.loading }

        assertEquals(listOf("Cash", "Credit card"), state.paymentMethods.map { it.name })
        assertNull(state.error)
    }

    @Test
    fun `a failed load shows an error and retry recovers`() = runTest {
        var healthy = false
        val vm = viewModel { if (healthy) json(list) else json("{}", HttpStatusCode.Forbidden) }

        assertEquals(Res.string.err_generic, vm.state.awaitState { it.error != null }.error)

        healthy = true
        vm.retry()
        val recovered = vm.state.awaitState { it.paymentMethods.isNotEmpty() }

        assertNull(recovered.error)
    }

    @Test
    fun `an empty list loads without an error`() = runTest {
        val vm = viewModel { json(listJson()) }

        val state = vm.state.awaitState { !it.loading }

        assertTrue(state.paymentMethods.isEmpty())
        assertNull(state.error)
    }

    @Test
    fun `the first ever method is made the default`() = runTest {
        val vm = viewModel { json(listJson()) }
        vm.state.awaitState { !it.loading }

        vm.startNew()

        assertTrue(assertNotNull(vm.state.value.draft).makeDefault)
    }

    @Test
    fun `a new method is not the default when one already exists`() = runTest {
        val vm = viewModel { json(list) }
        vm.state.awaitState { it.paymentMethods.isNotEmpty() }

        vm.startNew()

        val draft = assertNotNull(vm.state.value.draft)
        assertTrue(draft.isNew)
        assertFalse(draft.makeDefault)
        assertEquals(PaymentType.Cash, draft.type)
        assertEquals("", vm.draftName.text.toString())
    }

    @Test
    fun `editing prefills the draft and both fields`() = runTest {
        val vm = viewModel { json(list) }
        val card = vm.state.awaitState { it.paymentMethods.isNotEmpty() }.paymentMethods[1]

        vm.startEdit(card)

        val draft = assertNotNull(vm.state.value.draft)
        assertEquals("2", draft.id)
        assertEquals(PaymentType.CreditCard, draft.type)
        assertEquals("Credit card", vm.draftName.text.toString())
        assertEquals("JCB 4412", vm.draftNote.text.toString())
    }

    @Test
    fun `the current default cannot be switched off`() = runTest {
        val vm = viewModel { json(list) }
        val card = vm.state.awaitState { it.paymentMethods.isNotEmpty() }.paymentMethods[1]
        vm.startEdit(card)

        vm.setDraftDefault(false)

        val draft = assertNotNull(vm.state.value.draft)
        assertTrue(draft.lockedDefault)
        assertTrue(draft.makeDefault)
    }

    @Test
    fun `a blank name is rejected without a request`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded) { json(list) }
        vm.state.awaitState { it.paymentMethods.isNotEmpty() }
        vm.startNew()
        vm.draftName.setTextAndPlaceCursorAtEnd("   ")

        vm.save()

        assertEquals(Res.string.payment_method_err_name, vm.state.value.saveError)
        assertEquals(1, recorded.count, "only the initial list call")
    }

    @Test
    fun `saving a new method trims the fields and closes the sheet`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded) { request ->
            if (request.method == HttpMethod.Post) {
                json("""{"data":${paymentMethodJson(3, "Suica", "ic_card", note = "Commute")}}""", HttpStatusCode.Created)
            } else json(list)
        }
        vm.state.awaitState { it.paymentMethods.isNotEmpty() }
        vm.startNew()
        vm.setDraftType(PaymentType.IcCard)
        vm.draftName.setTextAndPlaceCursorAtEnd(" Suica ")
        vm.draftNote.setTextAndPlaceCursorAtEnd(" Commute ")

        vm.save()
        val state = vm.state.awaitState { it.draft == null && !it.saving && it.paymentMethods.size == 3 }

        assertEquals("""{"name":"Suica","type":"ic_card","note":"Commute"}""", recorded.last.bodyText())
        assertEquals("Suica", state.paymentMethods.last().name)
    }

    @Test
    fun `a failed save keeps the sheet open with the error`() = runTest {
        val vm = viewModel { request ->
            if (request.method == HttpMethod.Post) json("{}", HttpStatusCode.UnprocessableEntity) else json(list)
        }
        vm.state.awaitState { it.paymentMethods.isNotEmpty() }
        vm.startNew()
        vm.draftName.setTextAndPlaceCursorAtEnd("PayPay")

        vm.save()
        val state = vm.state.awaitState { it.saveError != null }

        assertEquals(Res.string.err_generic, state.saveError)
        assertNotNull(state.draft)
        assertFalse(state.saving)
    }

    @Test
    fun `dismissing discards the draft`() = runTest {
        val vm = viewModel { json(list) }
        vm.state.awaitState { it.paymentMethods.isNotEmpty() }
        vm.startNew()

        vm.dismissDraft()

        assertNull(vm.state.value.draft)
    }
}
