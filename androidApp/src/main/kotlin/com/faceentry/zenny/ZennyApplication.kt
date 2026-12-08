package com.faceentry.zenny

import android.app.Application
import com.faceentry.zenny.data.local.SharedPreferencesStore
import com.faceentry.zenny.data.remote.KeystoreTokenStore
import com.faceentry.zenny.di.AppContainer
import com.faceentry.zenny.di.ZennyConfig

class ZennyApplication: Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(
            ZennyConfig(BuildConfig.BASE_URL, enableLogging = BuildConfig.DEBUG, sampleData = BuildConfig.SAMPLE_DATA),
            KeystoreTokenStore(this),
            SharedPreferencesStore(this)
        )
    }
}