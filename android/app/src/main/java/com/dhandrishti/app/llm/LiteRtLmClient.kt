package com.dhandrishti.app.llm

import android.content.Context
import android.util.Log
import com.dhandrishti.app.models.ModelManager
import com.dhandrishti.app.perf.PerfTracker
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gemma (`models/llm/gemma.litertlm`) through LiteRT-LM (spec §9.1). Loaded lazily, NPU → GPU → CPU, kept warm
 * while capture runs, unloaded on memory trim or severe thermal state. With no model file it reports
 * UNAVAILABLE and the app works without it. Greedy decoding (temperature 0) so the resolver is repeatable.
 */
@Singleton
class LiteRtLmClient @Inject constructor(
    @ApplicationContext private val context: Context,
    private val models: ModelManager,
    private val perf: PerfTracker,
) : LlmClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    @Volatile private var engine: Engine? = null
    @Volatile private var failed = false
    private val _backend = MutableStateFlow("UNAVAILABLE")
    override val backend: StateFlow<String> = _backend

    override val isAvailable: Boolean get() = !failed && models.exists(MODEL)

    override suspend fun warmUp() { if (isAvailable) lock.withLock { ensure() } }

    private fun ensure(): Engine? {
        engine?.let { return it }
        if (!isAvailable) return null
        val path = models.file(MODEL).absolutePath
        val t0 = System.nanoTime()
        val candidates = listOf(
            "NPU" to { Backend.NPU(context.applicationInfo.nativeLibraryDir) },
            "GPU" to { Backend.GPU() },
            "CPU" to { Backend.CPU() },
        )
        for ((name, make) in candidates) {
            try {
                val e = Engine(EngineConfig(modelPath = path, backend = make(), cacheDir = context.cacheDir.absolutePath))
                e.initialize()
                engine = e
                _backend.value = name
                perf.record("llm_load", (System.nanoTime() - t0) / 1_000_000)
                Log.i(TAG, "LLM ready on $name")
                return e
            } catch (t: Throwable) {
                Log.w(TAG, "backend $name failed: ${t.message}")
            }
        }
        failed = true
        _backend.value = "UNAVAILABLE"
        return null
    }

    override suspend fun complete(system: String, user: String, maxTokens: Int, timeoutMs: Long): String? {
        if (!isAvailable) return null
        // Native generation cannot be interrupted; a late answer is simply dropped, the lock is released when done.
        val job = scope.async {
            lock.withLock {
                val e = ensure() ?: return@withLock null
                val t0 = System.nanoTime()
                val conv = e.createConversation(ConversationConfig(
                    systemInstruction = Contents.of(system),
                    samplerConfig = SamplerConfig(1, 1.0, 0.0, 0),
                    maxOutputToken = maxTokens,
                ))
                try {
                    val msg = conv.sendMessage(user)
                    msg.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }
                } finally {
                    conv.close()
                    perf.record("llm", (System.nanoTime() - t0) / 1_000_000)
                }
            }
        }
        return runCatching { withTimeoutOrNull(timeoutMs) { job.await() } }.getOrNull()
    }

    override fun unload() {
        scope.launch { lock.withLock { engine?.close(); engine = null; _backend.value = if (isAvailable) "UNLOADED" else "UNAVAILABLE" } }
    }

    companion object {
        const val MODEL = "llm/gemma.litertlm"
        private const val TAG = "LiteRtLm"
    }
}
