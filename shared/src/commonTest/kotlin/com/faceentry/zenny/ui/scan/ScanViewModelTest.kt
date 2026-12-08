package com.faceentry.zenny.ui.scan

import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.receipt.TextFragment
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.testApi
import com.faceentry.zenny.ui.transaction.AddTransactionViewModel
import com.faceentry.zenny.ui.transaction.AmountKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.items_err_over
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration

class ScanViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 9, 30)

    private suspend fun form(): AddTransactionViewModel {
        val api = testApi { request ->
            if ("payment" in request.url.encodedPath) json(listJson(paymentMethodJson(1, "Cash"))) else json(listJson(categoryJson(1, "Food")))
        }
        val undo = UndoCenter(CoroutineScope(Dispatchers.Main), Duration.INFINITE)
        val vm = AddTransactionViewModel(TransactionRepository(api), CategoryRepository(api), PaymentMethodRepository(api), undo) { today }
        vm.state.awaitState { !it.categoriesLoading && !it.paymentMethodsLoading }
        return vm
    }

    /** Each line as one fragment, stacked down the page the way a recogniser reports them. */
    private fun page(vararg lines: String) = ScanResult.Read(
        lines.mapIndexed { i, text -> TextFragment(text, 0.05f, 0.04f * i, 0.95f, 0.04f * i + 0.03f) }
    )

    @Test
    fun `a good receipt goes to review filled in`() = runTest {
        val form = form()
        val scan = ScanViewModel(form::fill) { today }
        assertEquals(ScanStage.Camera, scan.state.value.stage)
        scan.onReading()
        assertEquals(ScanStage.Reading, scan.state.value.stage)

        scan.onResult(page("ローソン", "2026/09/07 19:02", "からあげクン ※ ¥238", "お茶 ※ ¥140", "合計 ¥378"))

        assertEquals(ScanStage.Review(needsTotal = false), scan.state.value.stage)
        assertEquals(378L, scan.state.value.receipt?.totalYen)
        val state = form.state.value
        assertTrue(state.detailsOpen)
        assertEquals(378L, state.amountYen)
        assertEquals(LocalDate(2026, 9, 7), state.occurredOn)
        assertEquals("ローソン", form.counterparty.text.toString())
        assertEquals(listOf("からあげクン", "お茶"), form.items.map { it.name.text.toString() })
    }

    @Test
    fun `no total asks for it`() = runTest {
        val form = form()
        val scan = ScanViewModel(form::fill) { today }

        scan.onResult(page("ローソン", "からあげクン ¥238"))

        assertEquals(ScanStage.Review(needsTotal = true), scan.state.value.stage)
        assertFalse(form.state.value.detailsOpen)
        assertEquals(0L, form.state.value.amountYen)
        assertEquals("ローソン", form.counterparty.text.toString())
        assertEquals(1, form.items.size)
    }

    @Test
    fun `no text offers another try`() = runTest {
        val scan = ScanViewModel({ error("nothing to fill in") }) { today }

        scan.onResult(page("12:34"))
        assertEquals(ScanStage.NothingRead, scan.state.value.stage)

        scan.again()
        assertEquals(ScanStage.Camera, scan.state.value.stage)
    }

    @Test
    fun `a scanner that cannot run says so`() = runTest {
        val scan = ScanViewModel({ true }) { today }

        scan.onResult(ScanResult.Failed)

        assertEquals(ScanStage.Unavailable, scan.state.value.stage)
    }

    @Test
    fun `cancelling closes`() = runTest {
        val scan = ScanViewModel({ true }) { today }

        scan.onResult(ScanResult.Cancelled)

        assertEquals(ScanStage.Closed, scan.state.value.stage)
    }

    @Test
    fun `items over the total cannot be saved`() = runTest {
        val form = form()
        ScanViewModel(form::fill) { today }.onResult(page("ローソン", "からあげクン ¥238"))
        form.onKey(AmountKey.Digits("9"))

        assertFalse(form.save())

        assertEquals(Res.string.items_err_over, form.state.value.saveError)
    }
}
