package com.faceentry.zenny

import android.app.Application
import com.faceentry.zenny.di.AppContainer
import com.faceentry.zenny.di.ZennyConfig

class ZennyApplication: Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(ZennyConfig(BuildConfig.BASE_URL))
    }
}