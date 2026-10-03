package com.faceentry.zenny.ui.scan

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.faceentry.zenny.data.receipt.TextFragment
import com.faceentry.zenny.data.remote.ZennyLog
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Composable
actual fun rememberReceiptScanner(onReading: () -> Unit, onResult: (ScanResult) -> Unit): ReceiptScanner {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnReading by rememberUpdatedState(onReading)
    val currentOnResult by rememberUpdatedState(onResult)

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val page = if (result.resultCode == Activity.RESULT_OK) {
            GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pages?.firstOrNull()?.imageUri
        } else {
            null
        }
        if (page == null) {
            currentOnResult(ScanResult.Cancelled)
        } else {
            currentOnReading()
            scope.launch { currentOnResult(recognize(context, page)) }
        }
    }

    return remember(context, launcher) {
        // One page, cropped and flattened; the scanner's own UI also offers picking a photo from the gallery.
        val client = GmsDocumentScanning.getClient(
            GmsDocumentScannerOptions.Builder()
                .setPageLimit(1)
                .setGalleryImportAllowed(true)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_BASE_WITH_FILTER)
                .build()
        )
        object : ReceiptScanner {
            override fun scan() {
                val activity = context.findActivity() ?: return currentOnResult(ScanResult.Failed)
                // Fails without Google Play Services, which provides the scanner.
                client.getStartScanIntent(activity)
                    .addOnSuccessListener { intent -> launcher.launch(IntentSenderRequest.Builder(intent).build()) }
                    .addOnFailureListener { error ->
                        ZennyLog.d("ReceiptScanner", "Scanner unavailable: ${error.message}")
                        currentOnResult(ScanResult.Failed)
                    }
            }
        }
    }
}

/** Runs ML Kit's Japanese model (bundled, so it works offline from the first scan) over the page. */
private suspend fun recognize(context: Context, page: Uri): ScanResult {
    val recognizer = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    return try {
        // Decoding the JPEG blocks, so it happens off the main thread.
        val image = withContext(Dispatchers.Default) { InputImage.fromFilePath(context, page) }
        val text = recognizer.process(image).await()
        val width = image.width.toFloat()
        val height = image.height.toFloat()
        ScanResult.Read(
            text.textBlocks.flatMap { it.lines }.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                TextFragment(line.text, box.left / width, box.top / height, box.right / width, box.bottom / height)
            }
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ZennyLog.d("ReceiptScanner", "Recognition failed: ${e.message}")
        ScanResult.Failed
    } finally {
        recognizer.close()
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
    addOnCanceledListener { continuation.cancel() }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
