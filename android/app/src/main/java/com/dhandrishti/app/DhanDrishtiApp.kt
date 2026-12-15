package com.dhandrishti.app

import android.app.Application
import com.dhandrishti.app.capture.CaptureCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class DhanDrishtiApp : Application() {
    @Inject lateinit var coordinator: CaptureCoordinator

    override fun onCreate() {
        super.onCreate()
        coordinator.start()
    }
}
