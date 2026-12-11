package com.faceentry.zenny.ui.theme

import androidx.compose.runtime.Composable

/** Whether blurring words is cheap enough here to keep up with the screen. Without it they only fade. */
@Composable
expect fun canBlur(): Boolean
