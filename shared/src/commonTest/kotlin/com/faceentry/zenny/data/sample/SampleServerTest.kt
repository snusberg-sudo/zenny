package com.faceentry.zenny.data.sample

import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.InMemoryTokenStore
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.ZennyError
import com.faceentry.zenny.data.remote.ZennyHttpClient
import com.faceentry.zenny.data.remote.dto.CreateExpenseDto
import com.faceentry.zenny.data.remote.dto.UpdateExpenseDto
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.getOrNull
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration

class SampleServerTest {
    private val today = LocalDate(2026, 12, 8)
    private val api = ZennyApi(
        ZennyHttpClient.create(
            baseUrl = "http://sample.local/",
            tokenStore = InMemoryTokenStore(),
            enableLogging = false,
            engine = SampleServer(today, Duration.ZERO).engine
        )
    )

    private fun <T> ApiResult<T>.value(): T = assertNotNull(getOrNull(), "failed: ${errorOrNull()}")

    @Test
    fun `every list loads`() = runTest {
        val categories = api.categories().value()
        assertEquals(7, categories.count { it.type == TransactionType.Expense.wire })
        assertEquals(4, categories.count { it.type == TransactionType.Income.wire })
        assertEquals(5, api.paymentMethods().value().size)
        assertEquals(5, api.recurringTransactions().value().size)
        assertTrue(api.expenses().value().isNotEmpty())
    }

    @Test
    fun `november has 150 purchases`() = runTest {
        val purchases = api.expenses().value().filter {
            it.spentOn.year == 2026 && it.spentOn.month.ordinal == 10 &&
                it.recurringTransactionId == null && it.type == TransactionType.Expense.wire
        }
        assertEquals(150, purchases.size)
    }

    @Test
    fun `nothing is dated after today`() = runTest {
        assertTrue(api.expenses().value().none { it.spentOn > today })
    }

    @Test
    fun `a created expense can be changed and deleted`() = runTest {
        val id = api.createExpense(CreateExpenseDto("expense", 500, "1", "1", today)).value().id

        assertEquals("900", api.updateExpense(id, UpdateExpenseDto(amount = 900)).value().amount)
        assertEquals("900", api.expenses().value().single { it.id == id }.amount)

        assertEquals(ApiResult.Success(Unit), api.deleteExpense(id))
        assertTrue(api.expenses().value().none { it.id == id })
    }

    @Test
    fun `recurring items point at their next due date`() = runTest {
        assertEquals(
            mapOf(
                "Rent" to LocalDate(2027, 1, 1),
                "Netflix" to LocalDate(2026, 12, 15),
                "Electricity" to LocalDate(2026, 12, 20),
                "Phone" to LocalDate(2026, 12, 25),
                "Salary" to LocalDate(2026, 12, 25)
            ),
            api.recurringTransactions().value().associate { it.name to it.nextDueOn }
        )
    }

    @Test
    fun `the password wrongpass is rejected`() = runTest {
        assertEquals(ZennyError.Unauthorized, api.signIn("me@example.com", "wrongpass").errorOrNull())
        assertTrue(api.signIn("me@example.com", "password").value().token.isNotEmpty())
    }
}
