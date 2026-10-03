package com.faceentry.zenny.ui.transaction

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
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import zenny.shared.generated.resources.expense_err_amount
import zenny.shared.generated.resources.expense_err_payment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    /** Routes list calls to the fixtures above; [onPost] answers the transaction POST. */
    private fun viewModel(
        recorded: RecordedRequests = RecordedRequests(),
        paymentMethodsJson: String = methods,
        onPost: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData = {
            json("""{"data":${expenseJson(1)}}""", HttpStatusCode.Created)
        }
    ): AddTransactionViewModel {
        val api = testApi(recorded = recorded) { request ->
            when {
                request.method == HttpMethod.Post -> onPost(request)
                "payment-methods" in request.url.encodedPath -> json(paymentMethodsJson)
                else -> json(categories)
            }
        }
        return AddTransactionViewModel(TransactionRepository(api), CategoryRepository(api), PaymentMethodRepository(api)) { today }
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
        vm.closeKeypad()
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
    fun `a successful save sends the form and flags it saved once`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded)
        vm.loaded()
        vm.type("1", "3", "2", "0")
        vm.selectCategory("2")
        vm.setDate(LocalDate(2026, 9, 7))
        vm.counterparty.setTextAndPlaceCursorAtEnd("  Lawson ")
        vm.memo.setTextAndPlaceCursorAtEnd("   ")

        vm.save()
        val state = vm.state.awaitState { it.saved }

        assertEquals(
            """{"type":"expense","amount":1320,"category_id":"2","payment_method_id":"2","spent_on":"2026-09-07","merchant_name":"Lawson"}""",
            recorded.last.bodyText()
        )
        assertFalse(state.saving)

        vm.onSavedHandled()
        assertFalse(vm.state.value.saved)
    }

    @Test
    fun `a failed save keeps the form and shows the error`() = runTest {
        val vm = viewModel(onPost = { json("{}", HttpStatusCode.UnprocessableEntity) })
        vm.loaded()
        vm.type("5", "0", "0")

        vm.save()
        val state = vm.state.awaitState { it.saveError != null }

        assertEquals(Res.string.err_generic, state.saveError)
        assertFalse(state.saved)
        assertEquals(500L, state.amountYen)
    }

    @Test
    fun `picking a date closes the picker`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.openDatePicker()
        assertTrue(vm.state.value.datePickerOpen)
        assertFalse(vm.state.value.keypadOpen)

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
        vm.state.awaitState { it.saved }

        assertEquals(
            """{"type":"income","amount":280000,"category_id":"3","payment_method_id":"3","spent_on":"2026-09-30"}""",
            recorded.last.bodyText()
        )
    }
}
