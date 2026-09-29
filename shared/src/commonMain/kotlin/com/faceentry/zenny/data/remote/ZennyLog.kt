package com.faceentry.zenny.data.remote

import kotlin.concurrent.Volatile

/**
 * The single switch for diagnostic logging. Off unless the platform turns it on (debug builds),
 * so release builds print no request, header or error-body text.
 */
object ZennyLog {
    @Volatile
    var enabled: Boolean = false

    fun d(tag: String, message: String) {
        if (enabled) platformLog(tag, message)
    }
}
