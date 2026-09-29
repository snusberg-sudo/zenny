package com.faceentry.zenny.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.AuthCircuitBreaker
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.accept
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

object ZennyHttpClient {
    private const val LOG_TAG = "HttpClient"
    private val IDEMPOTENT = setOf(HttpMethod.Get, HttpMethod.Head, HttpMethod.Put, HttpMethod.Delete)

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        isLenient = true
        encodeDefaults = true
    }

    fun create(
        baseUrl: String,
        tokenStore: TokenStore,
        onUnauthorized: suspend () -> Unit = {},
        enableLogging: Boolean = true,
        /** Swapped for a mock engine in tests. */
        engine: HttpClientEngine = httpEngine()
    ): HttpClient = HttpClient(engine) {
        expectSuccess = true

        install(ContentNegotiation) {
            json(this@ZennyHttpClient.json)
        }

        install(DefaultRequest) {
            url(baseUrl)
            contentType(ContentType.Application.Json)
            // Without this Laravel answers an unauthenticated call with a redirect to a
            // non-existent login route (a 500) instead of a JSON 401.
            accept(ContentType.Application.Json)
        }

        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 30_000
            socketTimeoutMillis = 30_000
        }

        install(HttpRequestRetry) {
            // Only idempotent calls are replayed: retrying a POST could create a duplicate.
            maxRetries = 2
            retryIf { request, response -> request.method in IDEMPOTENT && response.status.value >= 500 }
            retryOnExceptionIf { request, cause ->
                request.method in IDEMPOTENT && cause is kotlinx.io.IOException
            }
            exponentialDelay()
        }

        // A 401 on anything but sign-in means the saved token is no longer valid. This has to be an
        // exception handler: with expectSuccess the built-in validator throws first, so a
        // validateResponse block would never run.
        HttpResponseValidator {
            handleResponseExceptionWithRequest { exception, request ->
                if (exception is ClientRequestException &&
                    exception.response.status == HttpStatusCode.Unauthorized &&
                    !request.attributes.contains(AuthCircuitBreaker)
                ) {
                    onUnauthorized()
                }
            }
        }

        install(Auth) {
            bearer {
                loadTokens {
                    val access = tokenStore.accessToken() ?: return@loadTokens null
                    BearerTokens(accessToken = access, refreshToken = null)
                }

                // Attach the token up front instead of waiting for a 401 challenge. Sign-in opts out of
                // this plugin entirely with AuthCircuitBreaker (see ZennyApi.signIn).
                sendWithoutRequest { true }
            }
        }

        if (enableLogging) {
            install(Logging) {
                // Ktor's default logger goes to SLF4J, which has no backend on Android.
                // HEADERS at most: BODY would put tokens and amounts in Logcat.
                logger = object : Logger {
                    override fun log(message: String) = ZennyLog.d(LOG_TAG, message)
                }
                level = LogLevel.HEADERS
                sanitizeHeader { header -> header == "Authorization" }
            }
        }
    }
}