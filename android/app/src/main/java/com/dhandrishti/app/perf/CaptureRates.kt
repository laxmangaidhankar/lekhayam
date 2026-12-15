package com.dhandrishti.app.perf

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Analysis rates chosen by the ThermalGovernor (spec §15.2). */
data class Rates(val detectorFps: Int = 5, val ocrFps: Int = 3, val llmMode: LlmMode = LlmMode.ON)
enum class LlmMode { ON, ON_DEMAND, UNLOADED }

@Singleton
class CaptureRates @Inject constructor() {
    val current = MutableStateFlow(Rates())
    val rates: StateFlow<Rates> get() = current
}
