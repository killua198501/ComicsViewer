package com.inkfolio.comicsviewer.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.inkfolio.comicsviewer.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
