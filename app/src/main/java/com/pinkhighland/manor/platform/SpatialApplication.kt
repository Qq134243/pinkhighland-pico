package com.pinkhighland.manor.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.pinkhighland.manor.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
