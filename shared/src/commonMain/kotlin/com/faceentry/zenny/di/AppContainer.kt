package com.faceentry.zenny.di

import com.faceentry.zenny.data.UndoCenter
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
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.auth.authProviders
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/**
 * [enableLogging] is true for debug builds only; it gates all HTTP and error logging.
 * [sampleData] answers every call from [SampleServer] instead of the network. Never on in a release build.
 */
data class ZennyConfig(val baseUrl: String, val enableLogging: Boolean = false, val sampleData: Boolean = false)

/** [tokenStore] and [preferences] are platform-specific: Keystore/SharedPreferences on Android, Keychain/UserDefaults on iOS. */
class AppContainer(
    val config: ZennyConfig,
    tokenStore: TokenStore = InMemoryTokenStore(),
    preferences: PreferencesStore = InMemoryPreferencesStore(),
    /** Swapped for a mock engine in tests. */
    engine: HttpClientEngine = if (config.sampleData) SampleServer(Clock.System.todayIn(TimeZone.currentSystemDefault())).engine else httpEngine()
) {
    init {
        ZennyLog.enabled = config.enableLogging
    }

    private val httpClient = ZennyHttpClient.create(
        baseUrl = config.baseUrl,
        tokenStore = tokenStore,
        onUnauthorized = { authRepository.endSession() },
        enableLogging = config.enableLogging,
        engine = engine
    )
    private val api = ZennyApi(httpClient)

    val authRepository: AuthRepository by lazy { AuthRepository(api, tokenStore, ::finishWaiting, ::clearSessionState) }
    val categoryRepository: CategoryRepository by lazy { CategoryRepository(api) }
    val paymentMethodRepository: PaymentMethodRepository by lazy { PaymentMethodRepository(api) }
    val transactionRepository: TransactionRepository by lazy { TransactionRepository(api) }
    val recurringRepository: RecurringRepository by lazy {
        RecurringRepository(api, transactionRepository, paymentMethodRepository, preferences)
    }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(preferences) }

    /** Messages with an undo. Its own scope: what was promised still happens after the screen is gone. */
    val undoCenter: UndoCenter by lazy { UndoCenter(CoroutineScope(SupervisorJob() + Dispatchers.Main)) }

    /** Signing out must not hang on a dead connection. */
    private suspend fun finishWaiting() {
        withTimeoutOrNull(4.seconds) { undoCenter.flush() }
    }

    private suspend fun clearSessionState() {
        withContext(Dispatchers.Main) { undoCenter.clear() }
        // The Auth plugin caches the token it loaded; without this it keeps sending the old one.
        httpClient.authProviders
            .filterIsInstance<BearerAuthProvider>()
            .forEach { it.clearToken() }
        settingsRepository.setAccountEmail(null)
        categoryRepository.clear()
        paymentMethodRepository.clear()
        transactionRepository.clear()
        recurringRepository.clear()
    }
}
