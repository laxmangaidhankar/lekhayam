package com.dhandrishti.app

import android.app.Application
import com.dhandrishti.app.capture.CaptureCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class DhanDrishtiApp : Application() {
    @Inject lateinit var coordinator: CaptureCoordinator
    @Inject lateinit var llm: com.dhandrishti.app.llm.LlmClient

    override fun onCreate() {
        super.onCreate()
        coordinator.start()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) llm.unload()
    }
}
