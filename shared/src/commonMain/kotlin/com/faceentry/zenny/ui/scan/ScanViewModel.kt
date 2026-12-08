package com.faceentry.zenny.ui.scan

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.faceentry.zenny.data.receipt.ScannedReceipt
import com.faceentry.zenny.data.receipt.assembleLines
import com.faceentry.zenny.data.receipt.parseReceipt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

sealed interface ScanStage {
    /** The phone's own scanner is in front. */
    data object Camera : ScanStage
    data object Reading : ScanStage
    data class Review(val needsTotal: Boolean) : ScanStage
    data object NothingRead : ScanStage
    data object Unavailable : ScanStage
    data object Closed : ScanStage
}

@Immutable
data class ScanUiState(
    val stage: ScanStage = ScanStage.Camera,
    /** What was really read, in [ScanStage.Review]. */
    val receipt: ScannedReceipt? = null,
    /** Goes up each time the phone's scanner should open. */
    val attempt: Int = 1
)

/** Takes one receipt from the scanner to the form; [fill] puts it there and says whether it had a total. */
class ScanViewModel(
    private val fill: (ScannedReceipt) -> Boolean,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    private val _state = MutableStateFlow(ScanUiState())
    val state: StateFlow<ScanUiState> = _state.asStateFlow()

    private var opened = 0

    /** True once for each attempt, so turning the phone doesn't open the scanner again. */
    fun takeAttempt(): Boolean {
        val attempt = _state.value.attempt
        return (opened != attempt).also { opened = attempt }
    }

    fun onReading() = _state.update { it.copy(stage = ScanStage.Reading) }

    fun onResult(result: ScanResult) {
        val receipt = (result as? ScanResult.Read)?.let { parseReceipt(assembleLines(it.fragments), today()) }
        val stage = when {
            result == ScanResult.Cancelled -> ScanStage.Closed
            receipt == null -> ScanStage.Unavailable
            receipt.isEmpty -> ScanStage.NothingRead
            else -> ScanStage.Review(needsTotal = !fill(receipt))
        }
        _state.update { it.copy(stage = stage, receipt = receipt) }
    }

    fun again() = _state.update { ScanUiState(attempt = it.attempt + 1) }
}
