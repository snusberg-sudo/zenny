package com.faceentry.zenny.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import com.faceentry.zenny.ui.auth.LOGO_HEIGHT
import com.faceentry.zenny.ui.auth.LOGO_WIDTH
import com.faceentry.zenny.ui.auth.Printing
import com.faceentry.zenny.ui.auth.ReceiptLogo
import com.faceentry.zenny.ui.auth.SignInForm
import com.faceentry.zenny.ui.auth.SignInViewModel
import com.faceentry.zenny.ui.auth.logoPaper
import com.faceentry.zenny.ui.components.QuietButton
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.stage.BlockRect
import com.faceentry.zenny.ui.stage.StageState
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.focusIn
import com.faceentry.zenny.ui.transaction.TextAction
import com.faceentry.zenny.ui.welcome.WelcomePages
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.settings_sign_out
import zenny.shared.generated.resources.start_retry
import kotlin.math.PI
import kotlin.math.pow
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** How long the blocks take to become the logo at sign-out. */
private val GATHERING = 560.milliseconds

/** Sign-in, starting up and the app itself, and the logo that turns one into the other. */
@Composable
fun AppFrame() {
    val container = LocalAppContainer.current
    val app = viewModel {
        AppViewModel(
            container.authRepository, container.transactionRepository, container.categoryRepository,
            container.paymentMethodRepository, container.recurringRepository, container.settingsRepository
        )
    }
    val sign = viewModel { SignInViewModel(container.authRepository, container.settingsRepository) }
    val phase by app.phase.collectAsStateWithLifecycle()
    val showWelcome by app.showWelcome.collectAsStateWithLifecycle()
    val signState by sign.state.collectAsStateWithLifecycle()
    // Each session gets its own ViewModels: nothing of the last one is left after signing out.
    val stores = viewModel { OverlayStores() }
    val colors = ZennyTheme.graphite
    val focus = LocalFocusManager.current
    val autofill = LocalAutofillManager.current

    BoxWithConstraints(Modifier.fillMaxSize().background(colors.paper)) {
        val front = remember { Front(open = phase == AppPhase.Ready) { stores.clear(it) } }
        front.still = ZennyTheme.reducedMotion
        front.ink = colors.ink
        front.middle = logoPaper(maxWidth.value, maxHeight.value)

        LaunchedEffect(front) { front.print() }
        LaunchedEffect(phase, showWelcome) { if (!showWelcome) front.follow(phase) }
        LaunchedEffect(signState.submitting) {
            if (signState.submitting) front.printing = true else if (signState.error != null) front.printing = false
        }
        LaunchedEffect(signState.signedIn) {
            if (signState.signedIn) {
                autofill?.commit()
                app.onSignedIn()
                sign.onSignedInHandled()
            }
        }
        LaunchedEffect(sign) { snapshotFlow { sign.email.text.toString() to sign.password.text.toString() }.collect { sign.onFieldEdited() } }

        if (front.open) {
            key(front.session) {
                CompositionLocalProvider(LocalViewModelStoreOwner provides stores.owner(front.session)) { MainRoute(front.stage, app::signOut) }
            }
        }
        if (phase != AppPhase.Ready || !front.open || front.logoShows) {
            if (showWelcome) {
                WelcomePages(onDone = app::finishWelcome)
            } else {
                val scroll = rememberScrollState()
                var slot by remember { mutableStateOf(Offset.Zero) }
                // Nothing under it can be tapped while the app comes and goes.
                Box(Modifier.fillMaxSize().then(if (phase == AppPhase.Ready) Modifier else Modifier.pointerInput(Unit) { }), Alignment.TopCenter) {
                    Column(
                        Modifier
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                            // The whole height, or the scrolling area would cut off the logo on its way to the middle.
                            .fillMaxHeight()
                            .verticalScroll(scroll)
                            .widthIn(max = 480.dp)
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, top = (this@BoxWithConstraints.maxHeight * .11f).coerceIn(40.dp, 96.dp), bottom = 24.dp)
                    ) {
                        ReceiptLogo(
                            printed = { front.print.value },
                            slot = { front.form.value },
                            Modifier
                                .onGloballyPositioned { slot = it.positionInRoot() }
                                .graphicsLayer {
                                    // From its place above the form to the middle of the window.
                                    val window = this@BoxWithConstraints.constraints
                                    translationX = front.glide.value * ((window.maxWidth - LOGO_WIDTH * density) / 2 - slot.x)
                                    translationY = front.glide.value * ((window.maxHeight - LOGO_HEIGHT * density) / 2 - slot.y)
                                    alpha = front.logo.value
                                }
                        )
                        val signedOut = phase as? AppPhase.SignedOut
                        if (signedOut != null || front.formShows) {
                            SignInForm(
                                sign.email, sign.password, signState,
                                busy = signState.submitting || signState.signedIn || signedOut == null,
                                expired = signedOut?.expired == true,
                                onToggle = sign::togglePasswordVisibility,
                                onSubmit = {
                                    focus.clearFocus()
                                    sign.submit()
                                },
                                Modifier.focusIn(10f) { front.form.value }
                            )
                        }
                    }
                    (phase as? AppPhase.Failed)?.let { failed ->
                        Column(
                            Modifier.padding(start = 40.dp, end = 40.dp, top = this@BoxWithConstraints.maxHeight / 2 + 68.dp).widthIn(max = 400.dp),
                            Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally
                        ) {
                            Text(
                                stringResource(failed.message).withJapaneseLineBreaks(), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                colors.ink, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium
                            )
                            QuietButton(stringResource(Res.string.start_retry), app::retry)
                            TextAction(stringResource(Res.string.settings_sign_out), app::signOut)
                        }
                    }
                }
            }
        }
    }
}

/** The logo and the form in front of the app, and whether the app is there behind them. */
@Stable
private class Front(open: Boolean, private val onClosed: (Long) -> Unit) {
    var open by mutableStateOf(open)
        private set
    var session by mutableLongStateOf(0L)
        private set
    var stage by mutableStateOf(StageState())
        private set

    /** How much of the paper is out, how far the logo is from its place to the middle, and how visible it and the form are. */
    val print = Animatable(1f)
    val glide = Animatable(0f)
    val logo = Animatable(0f)
    val form = Animatable(0f)

    /** Read these while composing: they change twice, the values above on every frame. */
    val logoShows by derivedStateOf { logo.value > 0f }
    val formShows by derivedStateOf { form.value > 0f }

    /** The paper comes out again and again while this is true; the last one always finishes. */
    var printing by mutableStateOf(false)

    var still = false
    var ink = Color.Black
    lateinit var middle: BlockRect

    private var left: TimeMark? = null

    suspend fun print() = snapshotFlow { printing }.collect {
        while (printing && !still) {
            print.snapTo(0f)
            print.animateTo(1f, Printing)
            if (printing) delay(600.milliseconds)
        }
    }

    private suspend fun lastPaper() {
        printing = false
        snapshotFlow { print.value }.first { it == 1f }
    }

    suspend fun follow(phase: AppPhase) {
        when (phase) {
            AppPhase.Starting -> Unit
            is AppPhase.SignedOut -> showForm()
            AppPhase.Loading -> {
                // Signing in, the paper is already coming out above the form. A quick start needs no logo at all.
                if (form.value > 0f) return
                if (logo.value == 0f) {
                    delay(300.milliseconds)
                    glide.snapTo(1f)
                }
                printing = true
                logo.animateTo(1f, after(200))
            }
            is AppPhase.Failed -> coroutineScope {
                lastPaper()
                if (logo.value == 0f) glide.snapTo(1f)
                launch { logo.animateTo(1f, after(200)) }
                launch { form.animateTo(0f, after(250)) }
                glide.animateTo(1f, travel())
            }
            AppPhase.Ready -> if (!open) enter()
            AppPhase.Leaving -> leave()
        }
    }

    private suspend fun enter() {
        val withLogo = logo.value > 0f
        if (withLogo) {
            lastPaper()
            coroutineScope {
                launch { form.animateTo(0f, after(250)) }
                glide.animateTo(1f, travel())
            }
        }
        stage = StageState(closed = withLogo)
        open = true
        if (!withLogo) return
        // The app is drawn behind the logo first; then its blocks come out of it.
        withTimeoutOrNull(1000.milliseconds) { while (!stage.isPlaced) withFrameNanos { } }
        stage.burst(middle, ink)
        logo.animateTo(0f, after(160))
    }

    private suspend fun leave() {
        left = TimeSource.Monotonic.markNow()
        if (open) stage.gather(middle)
        glide.snapTo(1f)
        print.snapTo(1f)
        logo.animateTo(1f, after(160, wait = if (open) 380 else 0))
    }

    private suspend fun showForm() = coroutineScope {
        printing = false
        val gathered = left?.let { if (open && !still) delay(GATHERING - it.elapsedNow()) } != null
        left = null
        if (open) {
            open = false
            onClosed(session++)
        }
        if (gathered) logo.snapTo(1f) else if (logo.value == 0f) glide.snapTo(0f)
        launch { logo.animateTo(1f, after(450)) }
        launch { form.animateTo(1f, after(450, wait = 120)) }
        glide.animateTo(0f, travel())
    }

    private fun after(millis: Int, wait: Int = 0): AnimationSpec<Float> = if (still) snap() else tween(millis, wait, FastOutSlowInEasing)

    private fun travel(): AnimationSpec<Float> = if (still) snap() else spring(.86f, (2 * PI / .5).pow(2).toFloat(), .004f)
}
