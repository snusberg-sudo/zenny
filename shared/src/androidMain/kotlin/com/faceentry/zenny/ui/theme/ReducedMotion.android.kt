package com.faceentry.zenny.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/** "Remove animations" and the developer option both set the animator scale to 0. */
@Composable
actual fun prefersReducedMotion(): Boolean {
    val context = LocalContext.current
    var reduced by remember { mutableStateOf(context.animationsOff()) }
    LifecycleResumeEffect(context) {
        reduced = context.animationsOff()
        onPauseOrDispose { }
    }
    return reduced
}

private fun Context.animationsOff(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
