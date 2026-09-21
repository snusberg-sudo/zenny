package com.faceentry.zenny.data.remote

import com.faceentry.zenny.data.remote.dto.CategoryDto
import com.faceentry.zenny.data.remote.dto.CreateCategoryDto
import com.faceentry.zenny.data.remote.dto.SignInRequestDto
import com.faceentry.zenny.data.remote.dto.SignInResponseDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.get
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
    )
} catch (e: ServerResponseException) {
    ApiResult.Failure(
        ZennyError.Http(
            e.response.status.value,
            body = e.response.bodyAsText()
        )
    )
} catch (_: HttpRequestTimeoutException) {
    ApiResult.Failure(ZennyError.Timeout)
} catch (_: IOException) {
    ApiResult.Failure(ZennyError.Offline)
} catch (e: Throwable) {
    ApiResult.Failure(ZennyError.Unexpected(e))
}

class ZennyApi(private val client: HttpClient) {
    suspend fun signIn(email: String, password: String): ApiResult<SignInResponseDto> = safeCall {
        client.post("api/auth/login") {
            setBody(SignInRequestDto(email, password))
        }.body()
    }

    suspend fun categories(): ApiResult<List<CategoryDto>> = safeCall {
        client.get("api/categories/list").body()
    }

    suspend fun createCategory(body: CreateCategoryDto): ApiResult<CategoryDto> = safeCall {
        client.post("api/categories/create") { setBody(body) }.body()
    }
}