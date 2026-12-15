package com.dhandrishti.app.llm

import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.fusion.Signal
import javax.inject.Inject
import javax.inject.Singleton

/** Resolves mid-confidence fusion windows with the LLM (spec §9.2). Full prompt handling arrives in phase 10. */
@Singleton
class LlmResolver @Inject constructor(private val client: LlmClient) {
    val available: Boolean get() = client.isAvailable

    suspend fun resolve(signals: List<Signal>, draft: SaleDraft): SaleDraft? = null
}
