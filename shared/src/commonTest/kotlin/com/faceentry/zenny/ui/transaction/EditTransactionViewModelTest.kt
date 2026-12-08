package com.faceentry.zenny.ui.transaction

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.faceentry.zenny.data.domain.TransactionType
import androidx.compose.foundation.text.input.clearText
import com.faceentry.zenny.data.UndoCenter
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
import io.ktor.http.HttpMethod
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.transaction_not_found
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration

/** [AddTransactionViewModel] given a transaction to edit. */
class EditTransactionViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 9, 30)
    private val transaction = expenseJson(
        7, amount = "\"3480.00\"", categoryId = 2, paymentMethodId = 2,
        occurredOn = "2026-09-07", counterparty = "Gyomu Super", memo = "Weekly shop",
        items = """[{"name":"Milk","unit_price":"218.00","quantity":"2.000","tax_rate":8,"sort_order":0}]"""
    )

    private val undo = UndoCenter(CoroutineScope(Dispatchers.Main), Duration.INFINITE)

    private class Setup(val vm: AddTransactionViewModel, val transactions: TransactionRepository, val recorded: RecordedRequests)

    private fun setup(id: String = "7", transaction: String = this.transaction): Setup {
        val recorded = RecordedRequests()
        val api = testApi(recorded = recorded) { request ->
            val path = request.url.encodedPath
            when {
                request.method == HttpMethod.Patch -> json("""{"data":${expenseJson(7, amount = "\"3480.00\"", categoryId = 1, paymentMethodId = 2, occurredOn = "2026-09-07", counterparty = "Gyomu Super")}}""")
                "payment-methods" in path -> json(listJson(paymentMethodJson(1, "Cash"), paymentMethodJson(2, "Card", "credit_card", isDefault = true)))
                "categories" in path -> json(listJson(categoryJson(1, "Food"), categoryJson(2, "Groceries"), categoryJson(3, "Salary", type = "income")))
                else -> json(listJson(transaction))
            }
        }
        val repo = TransactionRepository(api)
        val vm = AddTransactionViewModel(repo, CategoryRepository(api), PaymentMethodRepository(api), undo, editingId = id) { today }
        return Setup(vm, repo, recorded)
    }

    private suspend fun AddTransactionViewModel.loaded() =
        state.awaitState { !it.categoriesLoading && !it.paymentMethodsLoading && (it.prefilled || it.loadError != null) }

    @Test
    fun `editing starts with details open`() = runTest {
        val s = setup()

        val state = s.vm.loaded()

        assertTrue(state.isEditing)
        assertTrue(state.detailsOpen)
        assertEquals(3480L, state.amountYen)
        assertEquals("2", state.categoryId)
        assertEquals("2", state.paymentMethodId)
        assertEquals(LocalDate(2026, 9, 7), state.occurredOn)
        assertEquals("Gyomu Super", s.vm.counterparty.text.toString())
        assertEquals("Weekly shop", s.vm.memo.text.toString())
    }

    @Test
    fun `a transaction already cached fills the form straight away`() = runTest {
        val s = setup()
        s.vm.loaded()

        val again = AddTransactionViewModel(s.transactions, CategoryRepository(testApi { json(listJson()) }),
            PaymentMethodRepository(testApi { json(listJson()) }), undo, editingId = "7") { today }

        assertTrue(again.state.value.prefilled)
        assertEquals(3480L, again.state.value.amountYen)
        again.loaded()
    }

    @Test
    fun `saving patches only what changed`() = runTest {
        val s = setup()
        s.vm.loaded()

        s.vm.selectCategory("1")
        s.vm.memo.clearText()
        s.vm.save()

        s.vm.state.awaitState { it.savedId != null }
        val patch = s.recorded.all.single { it.method == HttpMethod.Patch }
        assertEquals("/api/expenses/7", patch.url.encodedPath)
        assertEquals("""{"category_id":"1","memo":""}""", patch.bodyText())
        assertTrue(s.recorded.all.none { it.method == HttpMethod.Post })
        assertEquals("1", s.transactions.transactions.value.single().categoryId)
    }

    @Test
    fun `a transaction that no longer exists cannot be saved`() = runTest {
        val s = setup(id = "404")

        val state = s.vm.loaded()
        s.vm.save()

        assertEquals(Res.string.transaction_not_found, state.loadError)
        assertFalse(state.prefilled)
        assertTrue(s.recorded.all.none { it.method == HttpMethod.Patch || it.method == HttpMethod.Post })
    }

    @Test
    fun `editing income keeps its type and income categories and ignores the switch`() = runTest {
        val s = setup(transaction = expenseJson(7, categoryId = 3, paymentMethodId = 1, type = "income"))

        val state = s.vm.loaded()
        s.vm.selectType(TransactionType.Expense)

        assertTrue(state.isIncome)
        assertEquals(listOf("3"), state.categories.map { it.id })
        assertEquals("3", state.categoryId)
        assertEquals(TransactionType.Income, s.vm.state.value.type)
    }

    @Test
    fun `items load into rows and changing one sends the whole list`() = runTest {
        val s = setup()
        s.vm.loaded()

        assertEquals(listOf("Milk"), s.vm.items.map { it.name.text.toString() })
        assertEquals("2", s.vm.items.single().quantity.text.toString())

        s.vm.items.single().quantity.setTextAndPlaceCursorAtEnd("3")
        s.vm.save()
        s.vm.state.awaitState { it.savedId != null }

        assertEquals(
            """{"items":[{"name":"Milk","unit_price":218,"quantity":3.0,"line_total":654,"tax_rate":8,"sort_order":0}]}""",
            s.recorded.last.bodyText()
        )
    }
}
