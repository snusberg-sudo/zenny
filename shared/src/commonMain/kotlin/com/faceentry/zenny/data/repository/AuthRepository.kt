package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.TokenStore
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.map

class AuthRepository(private val api: ZennyApi, private val tokenStore: TokenStore) {
    suspend fun signIn(email: String, password: String): ApiResult<Unit> =
        api.signIn(email, password).also { result ->
            if (result is ApiResult.Success) {
                tokenStore.save(result.value.token)
            }
        }.map {  }
}