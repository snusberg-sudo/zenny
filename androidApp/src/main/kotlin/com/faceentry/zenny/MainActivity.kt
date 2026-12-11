package com.faceentry.zenny

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as ZennyApplication).container
        setContent {
            App(container, onThemeChange = { dark, _ -> applySystemBars(dark) })
        }
    }

    /** The default bar style follows the phone's setting, not the in-app choice. */
    private fun applySystemBars(dark: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = Color.argb(0xE6, 0xFF, 0xFF, 0xFF),
                darkScrim = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
            ) { dark }
        )
    }
}
