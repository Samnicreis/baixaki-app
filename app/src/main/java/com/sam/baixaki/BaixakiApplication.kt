package com.sam.baixaki

import android.app.Application
import com.sam.baixaki.engine.DownloadManagerEngine

class BaixakiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DownloadManagerEngine.init(this)
    }
}
