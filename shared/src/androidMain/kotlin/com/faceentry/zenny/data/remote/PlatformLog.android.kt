package com.faceentry.zenny.data.remote

import android.util.Log

actual fun platformLog(tag: String, message: String) {
    Log.d(tag, message)
}
