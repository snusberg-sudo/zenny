package com.faceentry.zenny

import android.app.Application
import com.faceentry.zenny.di.AppContainer

class ZennyApplication: Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(baseUrl = "")
    }
}