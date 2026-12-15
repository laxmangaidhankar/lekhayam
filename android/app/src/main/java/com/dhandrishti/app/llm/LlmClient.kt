package com.dhandrishti.app.llm

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** On-device LLM (spec §9.1). Never the final judge; a fallback resolver and explainer. */
interface LlmClient {
    /** "NPU" | "GPU" | "CPU" | "UNAVAILABLE" */
    val backend: StateFlow<String>
    val isAvailable: Boolean
    suspend fun warmUp()
    suspend fun complete(system: String, user: String, maxTokens: Int = 256, timeoutMs: Long = 4000): String?
    fun unload() {}
}

/** Used when the model file is missing. The app works fully without it. */
class NoopLlmClient : LlmClient {
    override val backend: StateFlow<String> = MutableStateFlow("UNAVAILABLE")
    override val isAvailable: Boolean = false
    override suspend fun warmUp() {}
    override suspend fun complete(system: String, user: String, maxTokens: Int, timeoutMs: Long): String? = null
}
