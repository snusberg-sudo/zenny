package com.faceentry.zenny.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.faceentry.zenny.data.domain.ZennyThemeMode

/** The mode actually shown: the user's pick, or the system setting until they make one. */
@Composable
fun ZennyThemeMode?.resolve(): ZennyThemeMode = this
    ?: if (isSystemInDarkTheme()) ZennyThemeMode.Dark else ZennyThemeMode.Light
