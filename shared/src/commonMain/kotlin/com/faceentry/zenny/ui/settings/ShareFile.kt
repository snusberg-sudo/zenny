package com.faceentry.zenny.ui.settings

import androidx.compose.runtime.Composable

/**
 * Offers a text file called `name` through the phone's share sheet. Call it from a coroutine on the main thread:
 * the file is written off it, the sheet opens back on it.
 */
@Composable
expect fun rememberFileSharer(): suspend (name: String, text: String) -> Unit
