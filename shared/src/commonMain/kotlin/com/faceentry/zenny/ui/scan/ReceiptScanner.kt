package com.faceentry.zenny.ui.scan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import com.faceentry.zenny.data.receipt.TextFragment

/** How one scan ended. */
sealed interface ScanResult {
    /** The text recognised on the page; may be empty if the photo had none. */
    data class Read(val fragments: List<TextFragment>) : ScanResult
    /** Closed without a page. */
    data object Cancelled : ScanResult
    /** The scanner or the recogniser couldn't run (no Play Services, no camera, an error). */
    data object Failed : ScanResult
}

@Stable
interface ReceiptScanner {
    /** Opens the platform's document scanner. */
    fun scan()
}

/**
 * The platform's receipt scanner: Play Services' document scanner and ML Kit (Japanese) on Android,
 * VisionKit's document camera and Vision on iOS. Both crop and flatten the page before reading it.
 * Recognition happens on the device; the photo isn't kept or sent anywhere.
 *
 * [onReading] runs once a page is captured and recognition starts, which takes a moment; [onResult]
 * runs once with the outcome. Both run on the main thread.
 */
@Composable
expect fun rememberReceiptScanner(onReading: () -> Unit, onResult: (ScanResult) -> Unit): ReceiptScanner
