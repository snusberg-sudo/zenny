package com.faceentry.zenny.data.remote

/** Writes to Logcat on Android and NSLog on iOS. */
expect fun platformLog(tag: String, message: String)
