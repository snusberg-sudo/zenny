package com.faceentry.zenny

import androidx.compose.ui.window.ComposeUIViewController
import com.faceentry.zenny.di.AppContainer
import com.faceentry.zenny.di.ZennyConfig
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

@OptIn(ExperimentalNativeApi::class)
private val config = ZennyConfig(
    baseUrl = if (Platform.isDebugBinary) "http://localhost:8000/"
              else "http://localhost:8000/"
)

fun MainViewController() = ComposeUIViewController { App(AppContainer(config)) }