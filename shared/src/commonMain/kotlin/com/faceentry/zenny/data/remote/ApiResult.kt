package com.faceentry.zenny.data.remote

sealed interface ZennyError {
    data object Offline : ZennyError

    data object Timeout : ZennyError

    data object Unauthorized : ZennyError

    data class Http(val status: Int, val body: String?) : ZennyError

    data class Unexpected(val cause: Throwable) : ZennyError
}

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val error: ZennyError) : ApiResult<Nothing>
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(value))
    is ApiResult.Failure -> this
}

inline fun <T, R> ApiResult<T>.fold(
    onSuccess: (T) -> R,
    onFailure: (ZennyError) -> R
): R = when (this) {
    is ApiResult.Success -> onSuccess(value)
    is ApiResult.Failure -> onFailure(error)
}

fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Success)?.value

fun <T> ApiResult<T>.errorOrNull(): ZennyError? = (this as? ApiResult.Failure)?.error