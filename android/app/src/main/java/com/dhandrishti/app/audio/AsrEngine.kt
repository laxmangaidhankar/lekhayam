package com.dhandrishti.app.audio

import com.dhandrishti.core.model.Lang

data class AsrResult(val text: String, val decodeMs: Long, val audioMs: Long)

/** Offline speech recogniser (spec §3.1). Swappable; the app runs without it. */
interface AsrEngine {
    val available: Boolean
    fun load(lang: Lang): Boolean
    fun transcribe(samples: FloatArray, sampleRate: Int = 16000): AsrResult?
    fun release() {}
}

class NoopAsrEngine : AsrEngine {
    override val available = false
    override fun load(lang: Lang) = false
    override fun transcribe(samples: FloatArray, sampleRate: Int): AsrResult? = null
}
