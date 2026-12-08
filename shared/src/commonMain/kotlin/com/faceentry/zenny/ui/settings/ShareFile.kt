package com.faceentry.zenny.ui.settings

import androidx.compose.runtime.Composable

/** Offers a text file called `name` through the phone's share sheet. */
@Composable
expect fun rememberFileSharer(): (name: String, text: String) -> Unit
