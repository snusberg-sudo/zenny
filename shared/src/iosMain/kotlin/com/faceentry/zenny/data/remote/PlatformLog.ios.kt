package com.faceentry.zenny.data.remote

import platform.Foundation.NSLog

actual fun platformLog(tag: String, message: String) {
    NSLog("[$tag] $message")
}
