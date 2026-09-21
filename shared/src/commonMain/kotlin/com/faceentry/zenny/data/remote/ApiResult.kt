package com.faceentry.zenny.data.remote

import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import zenny.shared.generated.resources.err_offline
import zenny.shared.generated.resources.err_server
import zenny.shared.generated.resources.err_session_expired
import zenny.shared.generated.resources.err_timeout

sealed interface ZennyError {
    data object Offline : ZennyError

    data object Timeout : ZennyError

    data object Unauthorized : ZennyError

    data class Http(val status: Int, val body: String?) : ZennyError

    data class Unexpected(val cause: Throwable) : ZennyError
}

fun ZennyError.toMessage(): StringResource = when (this) {
    ZennyError.Offline -> Res.string.err_offline
    ZennyError.Timeout -> Res.string.err_timeout
    ZennyError.Unauthorized -> Res.string.err_session_expired
    is ZennyError.Http -> if (status >= 500) Res.string.err_server else Res.string.err_generic
    is ZennyError.Unexpected -> Res.string.err_generic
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