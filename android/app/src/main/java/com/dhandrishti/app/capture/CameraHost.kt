package com.dhandrishti.app.capture

import androidx.lifecycle.LifecycleOwner
import javax.inject.Inject
import javax.inject.Singleton

/** Camera pipeline owner. Filled in by phase 6 (CameraX, motion, scale, notes). */
@Singleton
open class CameraHost @Inject constructor() {
    open fun start(owner: LifecycleOwner) {}
    open fun stop() {}
}
