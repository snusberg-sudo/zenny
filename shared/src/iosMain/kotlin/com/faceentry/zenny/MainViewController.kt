package com.faceentry.zenny

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import com.faceentry.zenny.data.local.UserDefaultsStore
import com.faceentry.zenny.data.remote.KeychainTokenStore
import com.faceentry.zenny.di.AppContainer
import com.faceentry.zenny.di.ZennyConfig
import platform.Foundation.NSBundle
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIViewController
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

private const val DEFAULT_BASE_URL = "http://localhost:8000/"

/** Set per configuration in iosApp/Configuration/Config.xcconfig (ZENNY_BASE_URL) and read from Info.plist. */
private fun baseUrl(): String =
    (NSBundle.mainBundle.objectForInfoDictionaryKey("ZennyBaseUrl") as? String)
        // An unsubstituted "$(ZENNY_BASE_URL)" means the build setting is missing.
        ?.takeIf { it.startsWith("http") }
        ?: DEFAULT_BASE_URL

@OptIn(ExperimentalNativeApi::class)
private val config = ZennyConfig(
    baseUrl = baseUrl(),
    enableLogging = Platform.isDebugBinary,
    // ZENNY_SAMPLE_DATA: on in the Debug and Preview configurations, off in Release.
    sampleData = NSBundle.mainBundle.objectForInfoDictionaryKey("ZennySampleData") == "YES"
)

fun MainViewController(): UIViewController {
    lateinit var controller: UIViewController
    controller = ComposeUIViewController {
        val container = remember { AppContainer(config, KeychainTokenStore(), UserDefaultsStore()) }
        App(
            container = container,
            // Pins the status bar and system UI to the in-app theme. On Auto nothing may be pinned: Compose reads the phone's theme from here.
            onThemeChange = { dark, follows ->
                controller.overrideUserInterfaceStyle = when {
                    follows -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
                    dark -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
                    else -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
                }
            }
        )
    }
    return controller
}
