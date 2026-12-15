package com.dhandrishti.app.llm

import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.data.db.PriceDao
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.fusion.Signal
import com.dhandrishti.core.llm.ResolverProtocol
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves mid-confidence fusion windows with the LLM (spec §9.2): strict JSON, one retry with
 * "Return valid JSON only.", then give up (the caller shows the confirm card). Every answer is checked by
 * [ResolverProtocol.toDraft]: an amount the signals do not support is rejected.
 */
@Singleton
class LlmResolver @Inject constructor(
    private val client: LlmClient,
    private val prompts: PromptStore,
    private val prices: PriceDao,
    private val settings: SettingsRepository,
) {
    val available: Boolean get() = client.isAvailable

    suspend fun resolve(signals: List<Signal>, draft: SaleDraft, transcript: String? = null): SaleDraft? {
        if (!client.isAvailable) return null
        val rates = prices.all().associate { it.itemCode to it.ratePaisePerKg }
        val text = transcript.takeIf { settings.current().useSpeechForAi }
        val user = ResolverProtocol.userMessage(signals, draft, rates, text)
        val system = prompts.get("resolver_system")
        val first = client.complete(system, user, maxTokens = 96, timeoutMs = 4000) ?: return null
        val decision = ResolverProtocol.parse(first)
            ?: client.complete(system, user + "\n" + ResolverProtocol.RETRY, maxTokens = 96, timeoutMs = 4000)?.let(ResolverProtocol::parse)
            ?: return null
        return ResolverProtocol.toDraft(decision, signals, draft, rates)
    }
}
