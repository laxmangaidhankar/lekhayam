package com.dhandrishti.app

import android.app.Application
import com.dhandrishti.app.capture.CaptureCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class DhanDrishtiApp : Application() {
    @Inject lateinit var coordinator: CaptureCoordinator
    @Inject lateinit var llm: com.dhandrishti.app.llm.LlmClient
    @Inject lateinit var models: com.dhandrishti.app.models.ModelManager

    override fun onCreate() {
        super.onCreate()
        models.ensureDirs()
        coordinator.start()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) llm.unload()
    }
}
