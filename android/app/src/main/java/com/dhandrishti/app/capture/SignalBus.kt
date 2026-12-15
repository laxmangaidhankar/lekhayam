package com.dhandrishti.app.capture

import com.dhandrishti.core.fusion.Signal
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Every capture source (camera, mic, UPI, demo) publishes here; the coordinator consumes (spec §3.1). */
@Singleton
class SignalBus @Inject constructor() {
    private val flow = MutableSharedFlow<Signal>(extraBufferCapacity = 128)
    val signals: SharedFlow<Signal> = flow
    fun emit(s: Signal) { flow.tryEmit(s) }
}
