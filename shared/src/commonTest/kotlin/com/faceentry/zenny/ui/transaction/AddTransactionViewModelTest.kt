package com.faceentry.zenny.ui.transaction

import com.faceentry.zenny.ui.scan.ScanResult
import com.faceentry.zenny.data.receipt.TextFragment
import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.UndoMessage
import zenny.shared.generated.resources.items_err_over
import zenny.shared.generated.resources.items_err_price
import zenny.shared.generated.resources.items_err_name
import com.faceentry.zenny.data.domain.TransactionType
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.testApi
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import zenny.shared.generated.resources.expense_err_amount
import zenny.shared.generated.resources.expense_err_payment
import zenny.shared.generated.resources.main_added
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration

class AddTransactionViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 9, 30)

    private val categories = listJson(
        categoryJson(1, "Food", sortOrder = 0),
        categoryJson(2, "Transport", sortOrder = 1),
        categoryJson(3, "Salary", sortOrder = 0, type = "income")
    )
    private val methods = listJson(
        paymentMethodJson(1, "Cash", "cash"),
        paymentMethodJson(2, "Credit card", "credit_card", isDefault = true),
        paymentMethodJson(3, "Mizuho", "bank")
    )

    // Test time runs through any wait at once.
    private val undo = UndoCenter(CoroutineScope(Dispatchers.Main), Duration.INFINITE)
    private lateinit var transactions: TransactionRepository

    /** Routes list calls to the fixtures above; [onPost] answers the transaction POST. */
    private fun viewModel(
        recorded: RecordedRequests = RecordedRequests(),
        paymentMethodsJson: String = methods,
        income: Boolean = false,
        onPost: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = {
            json("""{"data":${expenseJson(1)}}""", HttpStatusCode.Created)
        }
    ): AddTransactionViewModel {
        val api = testApi(recorded = recorded) { request ->
            when {
                request.method == HttpMethod.Post -> onPost(request)
                request.method == HttpMethod.Delete -> json("", HttpStatusCode.NoContent)
                "payment-methods" in request.url.encodedPath -> json(paymentMethodsJson)
                else -> json(categories)
            }
        }
        transactions = TransactionRepository(api)
        return AddTransactionViewModel(transactions, CategoryRepository(api), PaymentMethodRepository(api), undo, startAsIncome = income) { today }
    }

    /**
     * Waits for both list calls. Every test does this, even ones that don't need the lists: a reply
     * arriving after the test has reset `Dispatchers.Main` would fail whichever test runs next.
     */
    private suspend fun AddTransactionViewModel.loaded() =
        state.awaitState { !it.categoriesLoading && !it.paymentMethodsLoading }

    private fun AddTransactionViewModel.type(vararg keys: String) = keys.forEach { onKey(AmountKey.Digits(it)) }

    @Test
    fun `opens on today with the keypad up and an empty amount`() = runTest {
        val vm = viewModel()

        val state = vm.state.value
        vm.loaded()
        assertEquals(today, state.occurredOn)
        assertTrue(state.keypadOpen)
        assertEquals(0L, state.amountYen)
    }

    @Test
    fun `the default payment method and the first category are pre-selected`() = runTest {
        val vm = viewModel()

        val state = vm.loaded()

        assertEquals("1", state.categoryId)
        assertEquals("2", state.paymentMethodId)
    }

    @Test
    fun `without a default the first payment method is pre-selected`() = runTest {
        val vm = viewModel(paymentMethodsJson = listJson(paymentMethodJson(5, "Suica", "ic_card"), paymentMethodJson(6, "Cash")))

        assertEquals("5", vm.loaded().paymentMethodId)
    }

    @Test
    fun `keypad builds the amount and ignores leading zeros`() = runTest {
        val vm = viewModel()
        vm.loaded()

        vm.type("0", "00", "1", "3", "2", "00")
        assertEquals(132_00L, vm.state.value.amountYen)

        vm.onKey(AmountKey.Backspace)
        assertEquals(1320L, vm.state.value.amountYen)
    }

    @Test
    fun `the amount stops at eight digits`() = runTest {
        val vm = viewModel()
        vm.loaded()

        vm.type("9", "9", "9", "9", "9", "9", "9", "9", "9", "00")

        assertEquals(99_999_999L, vm.state.value.amountYen)
    }

    @Test
    fun `backspace on an empty amount stays empty`() = runTest {
        val vm = viewModel()
        vm.loaded()

        vm.onKey(AmountKey.Backspace)

        assertEquals("", vm.state.value.amountDigits)
    }

    @Test
    fun `saving without an amount asks for one and sends nothing`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded)
        vm.loaded()
        vm.toggleDetails()
        val before = recorded.count

        vm.save()

        assertEquals(Res.string.expense_err_amount, vm.state.value.saveError)
        assertTrue(vm.state.value.keypadOpen, "the keypad comes back up to fix it")
        assertEquals(before, recorded.count)
    }

    @Test
    fun `saving without a payment method is rejected`() = runTest {
        val vm = viewModel(paymentMethodsJson = listJson())
        vm.loaded()
        vm.type("5", "0", "0")

        vm.save()

        assertEquals(Res.string.expense_err_payment, vm.state.value.saveError)
    }

    @Test
    fun `typing after an error clears it`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.save()

        vm.type("1")

        assertNull(vm.state.value.saveError)
    }

    @Test
    fun `a successful save sends the form and gives the new id`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded)
        vm.loaded()
        vm.type("1", "3", "2", "0")
        vm.selectCategory("2")
        vm.setDate(LocalDate(2026, 9, 7))
        vm.counterparty.setTextAndPlaceCursorAtEnd("  Lawson ")
        vm.memo.setTextAndPlaceCursorAtEnd("   ")

        vm.save()
        val state = vm.state.awaitState { it.savedId != null }

        assertEquals(
            """{"type":"expense","amount":1320,"category_id":"2","payment_method_id":"2","spent_on":"2026-09-07","merchant_name":"Lawson"}""",
            recorded.last.bodyText()
        )
        assertFalse(state.saving)
        assertEquals("1", state.savedId)
    }

    @Test
    fun `two quick taps on add save once`() = runTest {
        val recorded = RecordedRequests()
        val answer = CompletableDeferred<Unit>()
        val vm = viewModel(recorded, onPost = { answer.await(); json("""{"data":${expenseJson(1)}}""", HttpStatusCode.Created) })
        vm.loaded()
        vm.type("5")

        assertTrue(vm.save())
        assertFalse(vm.save())
        answer.complete(Unit)
        vm.state.awaitState { it.savedId != null }
        assertFalse(vm.save())

        assertEquals(1, recorded.all.count { it.method == HttpMethod.Post })
    }

    @Test
    fun `a failed save keeps everything typed`() = runTest {
        val vm = viewModel(onPost = { json("{}", HttpStatusCode.UnprocessableEntity) })
        vm.loaded()
        vm.type("5", "0", "0")
        vm.toggleDetails()
        vm.counterparty.setTextAndPlaceCursorAtEnd("Lawson")
        vm.memo.setTextAndPlaceCursorAtEnd("Lunch")
        vm.addItem()
        vm.items.single().name.setTextAndPlaceCursorAtEnd("Onigiri")
        vm.items.single().unitPrice.setTextAndPlaceCursorAtEnd("150")

        vm.save()
        val state = vm.state.awaitState { it.saveError != null }

        assertEquals(Res.string.err_generic, state.saveError)
        assertNull(state.savedId)
        assertFalse(state.saving)
        assertTrue(state.detailsOpen)
        assertEquals(500L, state.amountYen)
        assertEquals(
            listOf("Lawson", "Lunch", "Onigiri", "150"),
            listOf(vm.counterparty, vm.memo, vm.items.single().name, vm.items.single().unitPrice).map { it.text.toString() }
        )
        assertNull(undo.message.value)
    }

    @Test
    fun `opening details closes the keypad and tapping the amount brings it back`() = runTest {
        val vm = viewModel()
        vm.loaded()

        vm.toggleDetails()
        assertTrue(vm.state.value.detailsOpen)
        assertFalse(vm.state.value.keypadOpen)

        vm.openKeypad()
        assertFalse(vm.state.value.detailsOpen)
        assertTrue(vm.state.value.keypadOpen)
    }

    @Test
    fun `adding offers undo that deletes it`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded)
        vm.loaded()
        vm.type("1", "3", "2", "0")

        vm.save()
        vm.state.awaitState { it.savedId != null }
        assertEquals(UndoMessage(Res.string.main_added, listOf("¥1,320", "Food"), canUndo = true), undo.message.value)

        undo.undo()
        assertEquals(emptyList(), transactions.transactions.awaitState { it.isEmpty() })
        undo.flush()
        assertEquals(HttpMethod.Delete, recorded.last.method)
    }

    @Test
    fun `it can open as income`() = runTest {
        val state = viewModel(income = true).loaded()

        assertTrue(state.isIncome)
        assertEquals(listOf("Salary"), state.categories.map { it.name })
        assertEquals("3", state.paymentMethodId)
    }

    @Test
    fun `picking a date closes the picker`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.openDatePicker()
        assertTrue(vm.state.value.datePickerOpen)

        vm.setDate(LocalDate(2026, 9, 1))

        assertFalse(vm.state.value.datePickerOpen)
        assertEquals(LocalDate(2026, 9, 1), vm.state.value.occurredOn)
    }

    @Test
    fun `a new transaction is an expense offering only expense categories`() = runTest {
        val vm = viewModel()

        val state = vm.loaded()

        assertEquals(TransactionType.Expense, state.type)
        assertEquals(listOf("1", "2"), state.categories.map { it.id })
        assertEquals("1", state.categoryId)
        assertEquals("2", state.paymentMethodId)
    }

    @Test
    fun `switching to income offers income categories and lands in the bank`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.selectCategory("2")

        vm.selectType(TransactionType.Income)

        val state = vm.state.value
        assertTrue(state.isIncome)
        assertEquals(listOf("3"), state.categories.map { it.id })
        assertEquals("3", state.categoryId)
        assertEquals("3", state.paymentMethodId)

        vm.selectType(TransactionType.Expense)
        assertEquals("1", vm.state.value.categoryId)
        assertEquals("2", vm.state.value.paymentMethodId)
    }

    @Test
    fun `income saves with its type`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded, onPost = { json("""{"data":${expenseJson(1, type = "income")}}""", HttpStatusCode.Created) })
        vm.loaded()
        vm.selectType(TransactionType.Income)
        vm.type("2", "8", "0", "0", "0", "0")

        vm.save()
        vm.state.awaitState { it.savedId != null }

        assertEquals(
            """{"type":"income","amount":280000,"category_id":"3","payment_method_id":"3","spent_on":"2026-09-30"}""",
            recorded.last.bodyText()
        )
    }

    private fun AddTransactionViewModel.addItem(name: String, price: String, quantity: String = "1") {
        addItem()
        items.last().name.setTextAndPlaceCursorAtEnd(name)
        items.last().unitPrice.setTextAndPlaceCursorAtEnd(price)
        items.last().quantity.setTextAndPlaceCursorAtEnd(quantity)
    }

    @Test
    fun `items are saved in order and blank rows are dropped`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded)
        vm.loaded()
        vm.type("1", "0", "0", "0")
        vm.addItem("Milk", "218", "2")
        vm.addItem()
        vm.addItem(" Bread ", "158", "")

        vm.save()
        vm.state.awaitState { it.savedId != null }

        val body = recorded.last.bodyText()
        assertTrue(""""items":[{"name":"Milk","unit_price":218,"quantity":2.0,"line_total":436,"sort_order":0},""" in body, body)
        assertTrue("""{"name":"Bread","unit_price":158,"quantity":1.0,"line_total":158,"sort_order":1}]""" in body, body)
    }

    @Test
    fun `an item without a name or price stops the save`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.type("1", "0", "0", "0")
        vm.addItem("", "218")

        vm.save()
        assertEquals(Res.string.items_err_name, vm.state.value.saveError)
        assertFalse(vm.state.value.keypadOpen)

        vm.items.last().name.setTextAndPlaceCursorAtEnd("Milk")
        vm.items.last().unitPrice.setTextAndPlaceCursorAtEnd("")
        vm.save()
        assertEquals(Res.string.items_err_price, vm.state.value.saveError)

        vm.removeItem(vm.items.last().key)
        assertTrue(vm.items.isEmpty())
        assertNull(vm.state.value.saveError)
    }

    @Test
    fun `items may cover part of the amount but not more`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.type("5", "0", "0")
        vm.addItem("Milk", "218", "3")

        vm.save()

        assertEquals(Res.string.items_err_over, vm.state.value.saveError)
        assertFalse(vm.state.value.saving)
    }

    @Test
    fun `income saves without items`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded, onPost = { json("""{"data":${expenseJson(1, type = "income")}}""", HttpStatusCode.Created) })
        vm.loaded()
        vm.type("1", "0", "0", "0")
        vm.addItem("Milk", "218")
        vm.selectType(TransactionType.Income)

        vm.save()
        vm.state.awaitState { it.savedId != null }

        assertFalse("items" in recorded.last.bodyText(), recorded.last.bodyText())
    }

    /** Each line as one fragment, stacked down the page the way a recogniser reports them. */
    private fun page(vararg lines: String) = ScanResult.Read(
        lines.mapIndexed { i, text -> TextFragment(text, 0.05f, 0.04f * i, 0.95f, 0.04f * i + 0.03f) }
    )

    @Test
    fun `a scanned receipt fills the amount date merchant and items`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.onScanReading()
        assertTrue(vm.state.value.scanning)

        vm.onScanResult(page("ローソン", "2026/09/07 19:02", "からあげクン ※ ¥238", "お茶 ※ ¥140", "合計 ¥378"))

        val state = vm.state.value
        assertFalse(state.scanning)
        assertFalse(state.keypadOpen)
        assertEquals(378L, state.amountYen)
        assertEquals(LocalDate(2026, 9, 7), state.occurredOn)
        assertEquals("ローソン", vm.counterparty.text.toString())
        assertEquals(listOf("からあげクン", "お茶"), vm.items.map { it.name.text.toString() })
        assertEquals(ScanNote.Filled, state.scanNote)
    }

    @Test
    fun `a receipt without a total keeps the typed amount and says so`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.type("5", "0", "0")

        vm.onScanResult(page("ローソン", "からあげクン ¥238"))

        assertEquals(500L, vm.state.value.amountYen)
        assertEquals(ScanNote.NoTotal, vm.state.value.scanNote)
    }

    @Test
    fun `cancelling changes nothing and a failure or blank page leaves a note`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.type("5", "0", "0")

        vm.onScanReading()
        vm.onScanResult(ScanResult.Cancelled)
        assertFalse(vm.state.value.scanning)
        assertNull(vm.state.value.scanNote)

        vm.onScanResult(ScanResult.Failed)
        assertEquals(ScanNote.Failed, vm.state.value.scanNote)

        vm.onScanResult(page("12:34"))
        assertEquals(ScanNote.NothingRead, vm.state.value.scanNote)
        assertEquals(500L, vm.state.value.amountYen)

        vm.dismissScanNote()
        assertNull(vm.state.value.scanNote)
    }

    @Test
    fun `a receipt scanned while on income makes it an expense`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.selectType(TransactionType.Income)

        vm.onScanResult(page("ローソン", "合計 ¥378"))

        assertEquals(TransactionType.Expense, vm.state.value.type)
        assertEquals("1", vm.state.value.categoryId)
        assertEquals("2", vm.state.value.paymentMethodId)
    }
}
