package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.TokenStore
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.map
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class AuthRepository(
    private val api: ZennyApi,
    private val tokenStore: TokenStore,
    /** Finishes what still needs the token, such as a delete waiting for its undo to run out. */
    private val beforeSignOut: suspend () -> Unit = {},
    /** Drops everything that outlives a session: the HTTP client's cached token, per-user caches. */
    private val onSessionCleared: suspend () -> Unit
) {
    private val _sessionEnded = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits when the user signs out or the server rejects the saved token. */
    val sessionEnded: SharedFlow<Unit> = _sessionEnded.asSharedFlow()

    suspend fun hasSession(): Boolean = tokenStore.accessToken() != null

    suspend fun signIn(email: String, password: String): ApiResult<Unit> =
        api.signIn(email, password).also { result ->
            if (result is ApiResult.Success) {
                tokenStore.save(result.value.token)
                onSessionCleared()
            }
        }.map {  }

    suspend fun signOut() {
        beforeSignOut()
        endSession()
    }

    suspend fun endSession() {
        tokenStore.clear()
        onSessionCleared()
        _sessionEnded.tryEmit(Unit)
    }
}
