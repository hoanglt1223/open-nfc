package com.opennfc

import android.app.Application
import com.opennfc.di.AppContainer

class OpenNfcApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
