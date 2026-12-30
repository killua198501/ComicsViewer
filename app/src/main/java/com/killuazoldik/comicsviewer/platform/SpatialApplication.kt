package com.killuazoldik.comicsviewer.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.killuazoldik.comicsviewer.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
