package com.faceentry.zenny.ui.scan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.faceentry.zenny.data.receipt.TextFragment
import com.faceentry.zenny.data.remote.ZennyLog
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.ImageIO.CGImagePropertyOrientation
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImageOrientation
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNRecognizeTextRequest
import platform.Vision.VNRecognizedText
import platform.Vision.VNRecognizedTextObservation
import platform.Vision.VNRequestTextRecognitionLevelAccurate
import platform.VisionKit.VNDocumentCameraScan
import platform.VisionKit.VNDocumentCameraViewController
import platform.VisionKit.VNDocumentCameraViewControllerDelegateProtocol
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue

@Composable
actual fun rememberReceiptScanner(onReading: () -> Unit, onResult: (ScanResult) -> Unit): ReceiptScanner {
    val currentOnReading by rememberUpdatedState(onReading)
    val currentOnResult by rememberUpdatedState(onResult)
    return remember { IosReceiptScanner(onReading = { currentOnReading() }, onResult = { currentOnResult(it) }) }
}

private class IosReceiptScanner(
    private val onReading: () -> Unit,
    private val onResult: (ScanResult) -> Unit
) : ReceiptScanner {
    // UIKit holds delegates weakly; these keep them alive while their screen is up.
    private var cameraDelegate: CameraDelegate? = null
    private var pickerDelegate: PickerDelegate? = null

    override fun scan() {
        val presenter = topViewController() ?: return onResult(ScanResult.Failed)
        // The document camera isn't available on the simulator (or a device without a camera): pick a photo instead.
        if (VNDocumentCameraViewController.isSupported()) {
            val delegate = CameraDelegate(::onPage)
            cameraDelegate = delegate
            val camera = VNDocumentCameraViewController()
            camera.delegate = delegate
            presenter.presentViewController(camera, animated = true, completion = null)
        } else {
            val configuration = PHPickerConfiguration().apply {
                filter = PHPickerFilter.imagesFilter
                selectionLimit = 1
            }
            val delegate = PickerDelegate(::onPage)
            pickerDelegate = delegate
            val picker = PHPickerViewController(configuration)
            picker.delegate = delegate
            presenter.presentViewController(picker, animated = true, completion = null)
        }
    }

    /** Called on the main thread once the camera or picker has closed. */
    private fun onPage(page: Page) {
        cameraDelegate = null
        pickerDelegate = null
        when (page) {
            Page.Cancelled -> onResult(ScanResult.Cancelled)
            Page.Failed -> onResult(ScanResult.Failed)
            is Page.Image -> {
                onReading()
                recognize(page.image, onResult)
            }
        }
    }
}

private sealed interface Page {
    data class Image(val image: UIImage) : Page
    data object Cancelled : Page
    data object Failed : Page
}

private class CameraDelegate(private val done: (Page) -> Unit) : NSObject(), VNDocumentCameraViewControllerDelegateProtocol {
    override fun documentCameraViewController(controller: VNDocumentCameraViewController, didFinishWithScan: VNDocumentCameraScan) {
        val image = if (didFinishWithScan.pageCount > 0u) didFinishWithScan.imageOfPageAtIndex(0u) else null
        controller.dismissViewControllerAnimated(true) { done(image?.let(Page::Image) ?: Page.Cancelled) }
    }

    override fun documentCameraViewControllerDidCancel(controller: VNDocumentCameraViewController) {
        controller.dismissViewControllerAnimated(true) { done(Page.Cancelled) }
    }

    override fun documentCameraViewController(controller: VNDocumentCameraViewController, didFailWithError: NSError) {
        ZennyLog.d("ReceiptScanner", "Document camera failed: ${didFailWithError.localizedDescription}")
        controller.dismissViewControllerAnimated(true) { done(Page.Failed) }
    }
}

private class PickerDelegate(private val done: (Page) -> Unit) : NSObject(), PHPickerViewControllerDelegateProtocol {
    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val provider = (didFinishPicking.firstOrNull() as? PHPickerResult)?.itemProvider ?: return done(Page.Cancelled)
        // The data arrives on a background queue.
        provider.loadDataRepresentationForTypeIdentifier("public.image") { data: NSData?, error: NSError? ->
            val image = data?.let { UIImage(data = it) }
            if (error != null) ZennyLog.d("ReceiptScanner", "Photo load failed: ${error.localizedDescription}")
            dispatch_async(dispatch_get_main_queue()) { done(image?.let(Page::Image) ?: Page.Failed) }
        }
    }
}

/** Vision with Japanese first, off the main thread; [done] runs on the main thread. */
@OptIn(ExperimentalForeignApi::class)
private fun recognize(image: UIImage, done: (ScanResult) -> Unit) {
    val cgImage = image.CGImage ?: return done(ScanResult.Failed)
    val orientation = image.imageOrientation.toCgOrientation()

    dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) {
        val request = VNRecognizeTextRequest()
        request.recognitionLevel = VNRequestTextRecognitionLevelAccurate
        request.recognitionLanguages = listOf("ja-JP", "en-US")
        request.usesLanguageCorrection = true

        val handler = VNImageRequestHandler(cGImage = cgImage, orientation = orientation, options = emptyMap<Any?, Any?>())
        val performed = handler.performRequests(listOf(request), error = null)
        val fragments = request.results.orEmpty().filterIsInstance<VNRecognizedTextObservation>().mapNotNull { observation ->
            val text = (observation.topCandidates(1u).firstOrNull() as? VNRecognizedText)?.string ?: return@mapNotNull null
            // Vision's boxes are normalised with the origin at the bottom left; flip to top left.
            observation.boundingBox.useContents {
                TextFragment(
                    text = text,
                    left = origin.x.toFloat(),
                    top = (1.0 - origin.y - size.height).toFloat(),
                    right = (origin.x + size.width).toFloat(),
                    bottom = (1.0 - origin.y).toFloat()
                )
            }
        }
        dispatch_async(dispatch_get_main_queue()) {
            done(if (performed) ScanResult.Read(fragments) else ScanResult.Failed)
        }
    }
}

/** A photo's EXIF-style orientation, so Vision reads a sideways picture the right way up. */
private fun UIImageOrientation.toCgOrientation(): CGImagePropertyOrientation = when (this) {
    UIImageOrientation.UIImageOrientationDown -> platform.ImageIO.kCGImagePropertyOrientationDown
    UIImageOrientation.UIImageOrientationLeft -> platform.ImageIO.kCGImagePropertyOrientationLeft
    UIImageOrientation.UIImageOrientationRight -> platform.ImageIO.kCGImagePropertyOrientationRight
    UIImageOrientation.UIImageOrientationUpMirrored -> platform.ImageIO.kCGImagePropertyOrientationUpMirrored
    UIImageOrientation.UIImageOrientationDownMirrored -> platform.ImageIO.kCGImagePropertyOrientationDownMirrored
    UIImageOrientation.UIImageOrientationLeftMirrored -> platform.ImageIO.kCGImagePropertyOrientationLeftMirrored
    UIImageOrientation.UIImageOrientationRightMirrored -> platform.ImageIO.kCGImagePropertyOrientationRightMirrored
    else -> platform.ImageIO.kCGImagePropertyOrientationUp
}

/** The view controller on top, to present the camera or picker from. */
internal fun topViewController(): UIViewController? {
    val window = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .flatMap { scene -> scene.windows.filterIsInstance<UIWindow>() }
        .firstOrNull { it.isKeyWindow() }
    var top = window?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
}
