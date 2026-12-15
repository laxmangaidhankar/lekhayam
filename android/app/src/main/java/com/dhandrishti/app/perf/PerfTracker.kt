package com.dhandrishti.app.perf

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class StageStats(val stage: String, val lastMs: Long, val p50Ms: Long, val p95Ms: Long, val count: Int)

/** Ring buffers of per-stage timings (spec §15.3). */
@Singleton
class PerfTracker @Inject constructor() {
    private val buffers = LinkedHashMap<String, ArrayDeque<Long>>()
    private val log = ArrayDeque<Triple<Long, String, Long>>()
    private val _stats = MutableStateFlow<Map<String, StageStats>>(emptyMap())
    val stats: StateFlow<Map<String, StageStats>> = _stats.asStateFlow()

    @Synchronized
    fun record(stage: String, ms: Long) {
        val b = buffers.getOrPut(stage) { ArrayDeque() }
        b.addLast(ms); if (b.size > CAPACITY) b.removeFirst()
        log.addLast(Triple(System.currentTimeMillis(), stage, ms)); if (log.size > LOG_CAPACITY) log.removeFirst()
        val sorted = b.sorted()
        _stats.value = _stats.value + (stage to StageStats(stage, ms, sorted[sorted.size / 2], sorted[(sorted.size * 95 / 100).coerceAtMost(sorted.size - 1)], b.size))
    }

    inline fun <T> time(stage: String, block: () -> T): T {
        val t0 = System.nanoTime()
        try { return block() } finally { record(stage, (System.nanoTime() - t0) / 1_000_000) }
    }

    @Synchronized
    fun csv(): String = buildString {
        appendLine("tsMs,stage,ms")
        log.forEach { (ts, s, ms) -> appendLine("$ts,$s,$ms") }
    }

    companion object { const val CAPACITY = 200; const val LOG_CAPACITY = 20_000 }
}
