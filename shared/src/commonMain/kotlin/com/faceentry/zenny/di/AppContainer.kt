package com.faceentry.zenny.di

import com.faceentry.zenny.data.remote.InMemoryTokenStore
import com.faceentry.zenny.data.remote.TokenStore
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.ZennyHttpClient
import com.faceentry.zenny.data.repository.AuthRepository

data class ZennyConfig(val baseUrl: String)

class AppContainer(config: ZennyConfig) {
    private val tokenStore: TokenStore = InMemoryTokenStore()
    private val httpClient = ZennyHttpClient.create(config.baseUrl, tokenStore)
    private val api = ZennyApi(httpClient)

    val authRepository by lazy { AuthRepository(api, tokenStore) }
}