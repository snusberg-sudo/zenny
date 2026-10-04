package com.faceentry.zenny.data.remote

import com.faceentry.zenny.data.remote.dto.CategoryDto
import com.faceentry.zenny.data.remote.dto.CreateCategoryDto
import com.faceentry.zenny.data.remote.dto.CreateExpenseDto
import com.faceentry.zenny.data.remote.dto.CreatePaymentMethodDto
import com.faceentry.zenny.data.remote.dto.DataEnvelope
import com.faceentry.zenny.data.remote.dto.ExpenseDto
import com.faceentry.zenny.data.remote.dto.PaymentMethodDto
import com.faceentry.zenny.data.remote.dto.CreateRecurringDto
import com.faceentry.zenny.data.remote.dto.RecurringTransactionDto
import com.faceentry.zenny.data.remote.dto.UpdateRecurringDto
import com.faceentry.zenny.data.remote.dto.UpdatePaymentMethodDto
import com.faceentry.zenny.data.remote.dto.SignInRequestDto
import com.faceentry.zenny.data.remote.dto.SignInResponseDto
import com.faceentry.zenny.data.remote.dto.UpdateCategoryDto
import com.faceentry.zenny.data.remote.dto.UpdateExpenseDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.plugins.auth.AuthCircuitBreaker
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException

suspend inline fun <T> safeCall(block: () -> T): ApiResult<T> = try {
    ApiResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: ClientRequestException) {
    ApiResult.Failure(
        if (e.response.status == HttpStatusCode.Unauthorized) ZennyError.Unauthorized
        else ZennyError.Http(e.response.status.value, e.response.bodyAsText())
    ).logged(e)
} catch (e: ServerResponseException) {
    ApiResult.Failure(
        ZennyError.Http(
            e.response.status.value,
            body = e.response.bodyAsText()
        )
    ).logged(e)
} catch (e: HttpRequestTimeoutException) {
    ApiResult.Failure(ZennyError.Timeout).logged(e)
} catch (e: IOException) {
    ApiResult.Failure(ZennyError.Offline).logged(e)
} catch (e: Throwable) {
    ApiResult.Failure(ZennyError.Unexpected(e)).logged(e)
}

/**
 * Logs the failure with its cause. Ktor's exception message embeds the whole response body
 * (a Laravel stack trace, for instance), so it is flattened and capped instead.
 */
fun ApiResult.Failure.logged(cause: Throwable): ApiResult.Failure {
    val detail = when (val e = error) {
        is ZennyError.Http -> "HTTP ${e.status} ${e.body.orEmpty().compact()}"
        else -> "${e::class.simpleName}: ${cause.message.orEmpty().compact()}"
    }
    ZennyLog.d("ZennyApi", detail)
    return this
}

private fun String.compact(max: Int = 300): String =
    replace(Regex("\\s+"), " ").take(max)

class ZennyApi(private val client: HttpClient) {
    suspend fun signIn(email: String, password: String): ApiResult<SignInResponseDto> = safeCall {
        client.post("api/auth/login") {
            // Keep the Auth plugin out of sign-in: otherwise a wrong password (401) is re-sent
            // with whatever token was saved before.
            attributes.put(AuthCircuitBreaker, Unit)
            setBody(SignInRequestDto(email, password))
        }.body()
    }

    suspend fun categories(): ApiResult<List<CategoryDto>> = safeCall {
        client.get("api/categories").body<DataEnvelope<List<CategoryDto>>>().data
    }

    suspend fun createCategory(body: CreateCategoryDto): ApiResult<CategoryDto> = safeCall {
        client.post("api/categories") { setBody(body) }.body<DataEnvelope<CategoryDto>>().data
    }

    suspend fun updateCategory(id: String, body: UpdateCategoryDto): ApiResult<CategoryDto> = safeCall {
        client.patch("api/categories/$id") { setBody(body) }.body<DataEnvelope<CategoryDto>>().data
    }

    // The backend has a payment_methods table but no routes yet; these paths mirror the category ones.

    suspend fun paymentMethods(): ApiResult<List<PaymentMethodDto>> = safeCall {
        client.get("api/payment-methods").body<DataEnvelope<List<PaymentMethodDto>>>().data
    }

    suspend fun createPaymentMethod(body: CreatePaymentMethodDto): ApiResult<PaymentMethodDto> = safeCall {
        client.post("api/payment-methods") { setBody(body) }.body<DataEnvelope<PaymentMethodDto>>().data
    }

    suspend fun updatePaymentMethod(id: String, body: UpdatePaymentMethodDto): ApiResult<PaymentMethodDto> = safeCall {
        client.patch("api/payment-methods/$id") { setBody(body) }.body<DataEnvelope<PaymentMethodDto>>().data
    }

    // The expenses table exists on the backend; the route is assumed, like the payment-method ones.

    suspend fun expenses(): ApiResult<List<ExpenseDto>> = safeCall {
        client.get("api/expenses").body<DataEnvelope<List<ExpenseDto>>>().data
    }

    suspend fun createExpense(body: CreateExpenseDto): ApiResult<ExpenseDto> = safeCall {
        client.post("api/expenses") { setBody(body) }.body<DataEnvelope<ExpenseDto>>().data
    }

    suspend fun updateExpense(id: String, body: UpdateExpenseDto): ApiResult<ExpenseDto> = safeCall {
        client.patch("api/expenses/$id") { setBody(body) }.body<DataEnvelope<ExpenseDto>>().data
    }

    /** Laravel answers a delete with 204 or a small body; either way there is nothing to read. */
    suspend fun deleteExpense(id: String): ApiResult<Unit> = safeCall {
        client.delete("api/expenses/$id")
        Unit
    }

    // In the ERD (`recurring_transactions`) but with no routes yet; the paths mirror the expense ones.

    suspend fun recurringTransactions(): ApiResult<List<RecurringTransactionDto>> = safeCall {
        client.get("api/recurring-transactions").body<DataEnvelope<List<RecurringTransactionDto>>>().data
    }

    suspend fun createRecurring(body: CreateRecurringDto): ApiResult<RecurringTransactionDto> = safeCall {
        client.post("api/recurring-transactions") { setBody(body) }.body<DataEnvelope<RecurringTransactionDto>>().data
    }

    suspend fun updateRecurring(id: String, body: UpdateRecurringDto): ApiResult<RecurringTransactionDto> = safeCall {
        client.patch("api/recurring-transactions/$id") { setBody(body) }.body<DataEnvelope<RecurringTransactionDto>>().data
    }

    suspend fun deleteRecurring(id: String): ApiResult<Unit> = safeCall {
        client.delete("api/recurring-transactions/$id")
        Unit
    }
}
