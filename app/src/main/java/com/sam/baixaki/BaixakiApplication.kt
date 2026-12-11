package com.sam.baixaki

import android.app.Application
import com.sam.baixaki.di.AppContainer

class BaixakiApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        container = AppContainer(this)
        container.downloadRepository.init(this)
    }

    companion object {
        @JvmStatic
        lateinit var instance: BaixakiApplication
            private set
    }
}
