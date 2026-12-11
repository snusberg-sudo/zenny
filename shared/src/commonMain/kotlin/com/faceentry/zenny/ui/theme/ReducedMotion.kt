package com.faceentry.zenny.ui.theme

import androidx.compose.runtime.Composable

/** True when the phone asks for less motion. Everything then jumps to its place. Read again on every return to the app. */
@Composable
expect fun prefersReducedMotion(): Boolean
