package com.faceentry.zenny.ui.transaction

import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.UndoMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.expenseJson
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
import zenny.shared.generated.resources.main_deleted
import zenny.shared.generated.resources.transaction_not_found
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration

class TransactionDetailViewModelTest : MainDispatcherTest() {
    private val transactions = listJson(
        expenseJson(1, amount = "\"3480.00\"", categoryId = 2, paymentMethodId = 1, counterparty = "Gyomu Super"),
        expenseJson(2, categoryId = 99, paymentMethodId = 99)
    )

    private class Setup(
        val vm: TransactionDetailViewModel,
        val transactions: TransactionRepository,
        val recorded: RecordedRequests,
        val undo: UndoCenter
    )

    private fun setup(id: String, deleteStatus: HttpStatusCode = HttpStatusCode.NoContent): Setup {
        val recorded = RecordedRequests()
        val api = testApi(recorded = recorded) { request ->
            val path = request.url.encodedPath
            when {
                request.method == HttpMethod.Delete -> json(if (deleteStatus.value < 300) "" else "{}", deleteStatus)
                "payment-methods" in path -> json(listJson(paymentMethodJson(1, "JCB card", "credit_card")))
                "categories" in path -> json(listJson(categoryJson(1, "Food"), categoryJson(2, "Groceries")))
                else -> json(transactions)
            }
        }
        val repo = TransactionRepository(api)
        val undo = UndoCenter(CoroutineScope(Dispatchers.Main), Duration.INFINITE) // Test time runs through any wait at once.
        return Setup(TransactionDetailViewModel(id, repo, CategoryRepository(api), PaymentMethodRepository(api), undo), repo, recorded, undo)
    }

    private suspend fun TransactionDetailViewModel.loaded() = state.awaitState { !it.loading }

    @Test
    fun `shows the transaction with its category and payment method`() = runTest {
        val state = setup("1").vm.loaded()

        assertEquals(3480L, state.transaction?.amountYen)
        assertEquals("Gyomu Super", state.transaction?.counterparty)
        assertEquals("Groceries", state.category?.name)
        assertEquals("JCB card", state.paymentMethod?.name)
        assertNull(state.error)
    }

    @Test
    fun `a removed category or payment method shows as missing`() = runTest {
        val state = setup("2").vm.loaded()

        assertEquals("2", state.transaction?.id)
        assertNull(state.category)
        assertNull(state.paymentMethod)
    }

    @Test
    fun `an id that does not exist is not found`() = runTest {
        val state = setup("404").vm.loaded()

        assertNull(state.transaction)
        assertEquals(Res.string.transaction_not_found, state.error)
    }

    @Test
    fun `delete hides the entry and offers undo`() = runTest {
        val s = setup("1")
        s.vm.loaded()

        s.vm.delete()

        val state = s.vm.state.value
        assertTrue(state.deleted)
        assertEquals("1", state.transaction?.id, "still shown while the screen closes")
        assertEquals(listOf("2"), s.transactions.transactions.value.map { it.id })
        assertEquals(UndoMessage(Res.string.main_deleted, listOf("Gyomu Super"), canUndo = true), s.undo.message.value)
        assertTrue(s.recorded.all.none { it.method == HttpMethod.Delete })

        s.undo.undo()
        assertEquals(listOf("1", "2"), s.transactions.transactions.value.map { it.id }.sorted())
        assertTrue(s.recorded.all.none { it.method == HttpMethod.Delete })
    }

    @Test
    fun `the server is told when undo runs out`() = runTest {
        val s = setup("1")
        s.vm.loaded()
        s.vm.delete()

        s.undo.flush()

        assertEquals("/api/expenses/1", s.recorded.all.single { it.method == HttpMethod.Delete }.url.encodedPath)
    }
}
