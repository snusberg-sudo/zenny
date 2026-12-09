package com.faceentry.zenny.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.faceentry.zenny.ui.scan.topViewController
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.popoverPresentationController

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
@Composable
actual fun rememberFileSharer(): suspend (name: String, text: String) -> Unit = remember {
    share@{ name, text ->
        val path = NSTemporaryDirectory() + name
        withContext(Dispatchers.IO) {
            NSString.create(string = text).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
        }
        val presenter = topViewController() ?: return@share
        val sheet = UIActivityViewController(listOf(NSURL.fileURLWithPath(path)), null)
        // An iPad shows it as a popover, which needs a place to point at.
        sheet.popoverPresentationController?.let { popover ->
            popover.sourceView = presenter.view
            popover.sourceRect = presenter.view.bounds.useContents { CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
        }
        presenter.presentViewController(sheet, animated = true, completion = null)
    }
}
