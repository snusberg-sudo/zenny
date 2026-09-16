package com.faceentry.zenny.di

import com.faceentry.zenny.data.remote.InMemoryTokenStore
import com.faceentry.zenny.data.remote.TokenStore
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.ZennyHttpClient
import com.faceentry.zenny.data.repository.AuthRepository

class AppContainer(baseUrl: String) {
    private val tokenStore: TokenStore = InMemoryTokenStore()
    private val httpClient = ZennyHttpClient.create(baseUrl, tokenStore)
    private val api = ZennyApi(httpClient)

    val authRepository by lazy { AuthRepository(api, tokenStore) }
}