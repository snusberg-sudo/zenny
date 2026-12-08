package com.faceentry.zenny.ui.payment

import com.faceentry.zenny.data.UndoCenter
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
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration

class PaymentMethodViewModelTest : MainDispatcherTest() {
    private val recorded = RecordedRequests()
    private val undo = UndoCenter(CoroutineScope(Dispatchers.Main), Duration.INFINITE) // Test time runs through any wait at once.
    private val two = listJson(
        paymentMethodJson(1, "Cash", "cash"),
        paymentMethodJson(2, "Credit card", "credit_card", note = "JCB 4412", isDefault = true)
    )
    private var list = two
    private var getStatus = HttpStatusCode.OK
    private var writeStatus = HttpStatusCode.OK
    private var reply = paymentMethodJson(3, "Suica", "ic_card")

    private fun viewModel() = PaymentMethodViewModel(
        PaymentMethodRepository(testApi(recorded = recorded) { request ->
            if (request.method == HttpMethod.Get) json(list, getStatus) else json("""{"data":$reply}""", writeStatus)
        }),
        undo
    )

    private suspend fun loaded() = viewModel().also { vm -> vm.state.awaitState { !it.loading } }

    private val writes get() = recorded.all.filter { it.method != HttpMethod.Get }

    @Test
    fun `a failed load shows an error and retry recovers`() = runTest {
        getStatus = HttpStatusCode.Forbidden
        val vm = viewModel()
        assertEquals(Res.string.err_generic, vm.state.awaitState { it.error != null }.error)

        getStatus = HttpStatusCode.OK
        vm.retry()

        assertNull(vm.state.awaitState { it.paymentMethods.isNotEmpty() }.error)
    }

    @Test
    fun `a rename sends only the name`() = runTest {
        reply = paymentMethodJson(2, "Visa", "credit_card", note = "JCB 4412", isDefault = true)
        val vm = loaded()

        vm.rename("2", " Visa ")
        undo.flush()

        assertEquals("""{"name":"Visa"}""", writes.single().bodyText())
        assertEquals(listOf("Cash", "Visa"), vm.state.value.paymentMethods.map { it.name })
    }

    @Test
    fun `a failed rename puts the old name back`() = runTest {
        writeStatus = HttpStatusCode.UnprocessableEntity
        val vm = loaded()

        vm.rename("1", "Coins")
        undo.message.awaitState { it != null }

        assertEquals(listOf("Cash", "Credit card"), vm.state.value.paymentMethods.map { it.name })
    }

    @Test
    fun `details send only what changed and an emptied note is cleared`() = runTest {
        reply = paymentMethodJson(2, "Credit card", "qr", isDefault = true)
        val vm = loaded()

        vm.setDetails("2", PaymentType.QrCode, "  ", makeDefault = false)
        assertTrue(vm.state.value.paymentMethods[1].isDefault, "the default is only ever handed to another")
        undo.flush()

        assertEquals("""{"type":"qr","note":""}""", writes.single().bodyText())
    }

    @Test
    fun `making one the default takes it from the other at once`() = runTest {
        reply = paymentMethodJson(1, "Cash", "cash", isDefault = true)
        val vm = loaded()

        vm.setDetails("1", PaymentType.Cash, null, makeDefault = true)
        assertEquals(listOf(true, false), vm.state.value.paymentMethods.map { it.isDefault })
        undo.flush()

        assertEquals("""{"is_default":true}""", writes.single().bodyText())
        assertEquals(listOf(true, false), vm.state.value.paymentMethods.map { it.isDefault })
    }

    @Test
    fun `a new method is trimmed and is not the default when there is one`() = runTest {
        val vm = loaded()
        vm.startNew()

        vm.add("  ", PaymentType.IcCard)
        vm.startNew()
        vm.add(" Suica ", PaymentType.IcCard)
        vm.state.awaitState { !it.adding && it.paymentMethods.size == 3 }

        assertEquals("""{"name":"Suica","type":"ic_card"}""", writes.single().bodyText())
    }

    @Test
    fun `the first ever method is made the default`() = runTest {
        list = listJson()
        val vm = loaded()
        vm.startNew()

        vm.add("Suica", PaymentType.IcCard)
        vm.state.awaitState { !it.adding }

        assertEquals("""{"name":"Suica","type":"ic_card","is_default":true}""", writes.single().bodyText())
    }
}
