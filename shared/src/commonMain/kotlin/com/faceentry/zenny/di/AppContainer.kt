package com.faceentry.zenny.di

import com.faceentry.zenny.data.local.InMemoryPreferencesStore
import com.faceentry.zenny.data.local.PreferencesStore
import com.faceentry.zenny.data.remote.InMemoryTokenStore
import com.faceentry.zenny.data.remote.TokenStore
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.data.remote.ZennyLog
import com.faceentry.zenny.data.remote.ZennyHttpClient
import com.faceentry.zenny.data.remote.httpEngine
import com.faceentry.zenny.data.repository.AuthRepository
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.data.repository.SettingsRepository
import com.faceentry.zenny.data.sample.SampleServer
import io.ktor.client.plugins.auth.authProviders
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * [enableLogging] is true for debug builds only; it gates all HTTP and error logging.
 * [sampleData] answers every call from [SampleServer] instead of the network. Never on in a release build.
 */
data class ZennyConfig(val baseUrl: String, val enableLogging: Boolean = false, val sampleData: Boolean = false)

/** [tokenStore] and [preferences] are platform-specific: Keystore/SharedPreferences on Android, Keychain/UserDefaults on iOS. */
class AppContainer(
    val config: ZennyConfig,
    tokenStore: TokenStore = InMemoryTokenStore(),
    preferences: PreferencesStore = InMemoryPreferencesStore()
) {
    init {
        ZennyLog.enabled = config.enableLogging
    }

    private val httpClient = ZennyHttpClient.create(
        baseUrl = config.baseUrl,
        tokenStore = tokenStore,
        onUnauthorized = { authRepository.endSession() },
        enableLogging = config.enableLogging,
        engine = if (config.sampleData) SampleServer(Clock.System.todayIn(TimeZone.currentSystemDefault())).engine else httpEngine()
    )
    private val api = ZennyApi(httpClient)

    val authRepository: AuthRepository by lazy { AuthRepository(api, tokenStore, ::clearSessionState) }
    val categoryRepository: CategoryRepository by lazy { CategoryRepository(api) }
    val paymentMethodRepository: PaymentMethodRepository by lazy { PaymentMethodRepository(api) }
    val transactionRepository: TransactionRepository by lazy { TransactionRepository(api) }
    val recurringRepository: RecurringRepository by lazy {
        RecurringRepository(api, transactionRepository, paymentMethodRepository)
    }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(preferences) }

    private suspend fun clearSessionState() {
        // The Auth plugin caches the token it loaded; without this it keeps sending the old one.
        httpClient.authProviders
            .filterIsInstance<BearerAuthProvider>()
            .forEach { it.clearToken() }
        categoryRepository.clear()
        paymentMethodRepository.clear()
        transactionRepository.clear()
        recurringRepository.clear()
    }
}
