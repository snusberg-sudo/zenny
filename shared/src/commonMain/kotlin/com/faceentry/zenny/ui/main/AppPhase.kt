package com.faceentry.zenny.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.AuthRepository
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.data.repository.SettingsRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/** What the app as a whole is doing. */
sealed interface AppPhase {
    /** Reading the saved token. */
    data object Starting : AppPhase

    /** [expired] when the server ended the session, not the user. */
    data class SignedOut(val expired: Boolean) : AppPhase

    data object Loading : AppPhase
    data class Failed(val message: StringResource) : AppPhase
    data object Ready : AppPhase

    /** Signing out: what was waiting for its undo to run out is being sent. */
    data object Leaving : AppPhase
}

/** Decides between sign-in and the app, and loads everything before the app is shown. */
class AppViewModel(
    private val auth: AuthRepository,
    private val transactions: TransactionRepository,
    private val categories: CategoryRepository,
    private val payments: PaymentMethodRepository,
    private val recurring: RecurringRepository,
    private val settings: SettingsRepository
) : ViewModel() {
    private val _phase = MutableStateFlow<AppPhase>(AppPhase.Starting)
    val phase: StateFlow<AppPhase> = _phase.asStateFlow()

    private val _showWelcome = MutableStateFlow(false)
    val showWelcome: StateFlow<Boolean> = _showWelcome.asStateFlow()

    private var loading: Job? = null

    init {
        viewModelScope.launch {
            settings.welcomed.collect { welcomed ->
                _showWelcome.value = _phase.value is AppPhase.SignedOut && !welcomed
            }
        }
        viewModelScope.launch {
            auth.sessionEnded.collect {
                loading?.cancel()
                setPhase(AppPhase.SignedOut(expired = _phase.value != AppPhase.Leaving))
            }
        }
        viewModelScope.launch {
            val session = auth.hasSession()
            if (_phase.value != AppPhase.Starting) return@launch
            if (session) load() else setPhase(AppPhase.SignedOut(expired = false))
        }
    }

    fun finishWelcome() {
        settings.setWelcomed()
        _showWelcome.value = false
    }

    fun onSignedIn() = load()

    fun retry() = load()

    fun signOut() {
        if (_phase.value == AppPhase.Leaving) return
        loading?.cancel()
        setPhase(AppPhase.Leaving)
        viewModelScope.launch { auth.signOut() }
    }

    private fun setPhase(next: AppPhase) {
        // Updated before phase so a fresh start never flashes sign-in before the welcome.
        _showWelcome.value = next is AppPhase.SignedOut && !settings.welcomed.value
        _phase.value = next
    }

    private fun load() {
        loading?.cancel()
        setPhase(AppPhase.Loading)
        loading = viewModelScope.launch {
            // Its error is left out: a backend without the route yet must not keep the app closed.
            val rules = async { recurring.refresh() }
            val error = listOf(
                async { transactions.refresh() },
                async { categories.refresh() },
                async { payments.refresh() }
            ).awaitAll().firstNotNullOfOrNull { it.errorOrNull() }
            rules.await()
            if (error == null) {
                settings.setWelcomed()
                setPhase(AppPhase.Ready)
            } else {
                setPhase(AppPhase.Failed(error.toMessage()))
            }
        }
    }
}
