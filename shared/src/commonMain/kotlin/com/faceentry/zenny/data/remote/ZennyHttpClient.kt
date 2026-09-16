package com.faceentry.zenny.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

object ZennyHttpClient {
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        isLenient = true
        encodeDefaults = true
    }

    fun create(
        baseUrl: String,
        tokenStore: TokenStore,
        enableLogging: Boolean = true
    ): HttpClient = HttpClient(httpEngine()) {
        expectSuccess = true

        install(ContentNegotiation) {
            json(this@ZennyHttpClient.json)
        }

        install(DefaultRequest) {
            url(baseUrl)
            contentType(ContentType.Application.Json)
        }

        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 30_000
            socketTimeoutMillis = 30_000
        }

        install(HttpRequestRetry) {
            retryOnServerErrors(maxRetries = 2)
            retryOnExceptionIf { _, cause -> cause is kotlinx.io.IOException }
            exponentialDelay()
        }

        install(Auth) {
            bearer {
                loadTokens {
                    val access = tokenStore.accessToken() ?: return@loadTokens null
                    BearerTokens(accessToken = access, refreshToken = null)
                }

                sendWithoutRequest { request ->
                    !request.url.encodedPath.startsWith("/auth/")
                }
            }
        }

        if (enableLogging) {
            install(Logging) {
                level = LogLevel.HEADERS
            }
        }
    }
}