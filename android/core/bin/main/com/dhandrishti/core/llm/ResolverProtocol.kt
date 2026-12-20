package com.dhandrishti.core.llm

import com.dhandrishti.core.fusion.Intent
import com.dhandrishti.core.fusion.NoteSeen
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.fusion.ScaleStable
import com.dhandrishti.core.fusion.Signal
import com.dhandrishti.core.fusion.SpeechAmount
import com.dhandrishti.core.fusion.SpeechItem
import com.dhandrishti.core.fusion.UpiCredit
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.PaymentMode
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Strict output of the fusion-resolver prompt (spec §9.2). */
@Serializable
data class LlmDecision(
    val type: String,
    val mode: String,
    val amountPaise: Long,
    val confidenceBp: Int,
    val reason: String,
)

/**
 * Builds the resolver's user message and validates its answer. The LLM never has the last word:
 * the answer must be well-formed JSON, use known enums, and name an amount that the signals support.
 */
object ResolverProtocol {
    private val strict = Json { ignoreUnknownKeys = false; isLenient = false }

    /**
     * Compact signal summary. No names, no serials, no reference hashes. The transcript is included only when the
     * vendor allows it (setting "use speech text for AI", on by default; stays on the device).
     */
    fun userMessage(signals: List<Signal>, draft: SaleDraft, rates: Map<String, Long>, transcript: String?): String {
        val o = buildJsonObject {
            put("upiCreditsPaise", buildJsonArray { signals.filterIsInstance<UpiCredit>().forEach { add(kotlinx.serialization.json.JsonPrimitive(it.paise)) } })
            put("notesRupees", buildJsonArray { signals.filterIsInstance<NoteSeen>().distinctBy { it.trackId }.forEach { add(kotlinx.serialization.json.JsonPrimitive(it.denom)) } })
            signals.filterIsInstance<SpeechAmount>().lastOrNull()?.let {
                put("spokenPaise", it.paise); put("spokenIntent", it.intent.name)
                put("customerMentioned", it.customerName != null || it.customerId != null)
            }
            signals.filterIsInstance<ScaleStable>().lastOrNull()?.let { put("scaleGrams", it.grams) }
            val item = signals.filterIsInstance<SpeechAmount>().lastOrNull()?.itemCode ?: signals.filterIsInstance<SpeechItem>().lastOrNull()?.itemCode
            item?.let { put("item", it); rates[it]?.let { r -> put("ratePaisePerKg", r) } }
            put("ruleGuess", buildJsonObject {
                put("type", draft.type.name); put("mode", draft.mode.name); put("amountPaise", draft.amountPaise); put("confidenceBp", draft.confidenceBp)
            })
            transcript?.takeIf { it.isNotBlank() }?.let { put("transcript", it.take(200)) }
        }
        return o.toString()
    }

    /** First {...} block of the model output; models sometimes wrap JSON in prose or code fences. */
    fun extractJson(text: String): String? {
        val start = text.indexOf('{'); val end = text.lastIndexOf('}')
        return if (start >= 0 && end > start) text.substring(start, end + 1) else null
    }

    fun parse(text: String): LlmDecision? = extractJson(text)?.let { runCatching { strict.decodeFromString(LlmDecision.serializer(), it) }.getOrNull() }

    /** Amounts the signals can justify. */
    fun supportedAmounts(signals: List<Signal>, rates: Map<String, Long>): Set<Long> {
        val upi = signals.filterIsInstance<UpiCredit>().sumOf { it.paise }
        val notes = signals.filterIsInstance<NoteSeen>().distinctBy { it.trackId }.sumOf { it.denom * 100L }
        val spoken = signals.filterIsInstance<SpeechAmount>().map { it.paise }
        val grams = signals.filterIsInstance<ScaleStable>().lastOrNull()?.grams
        val item = signals.filterIsInstance<SpeechAmount>().lastOrNull()?.itemCode ?: signals.filterIsInstance<SpeechItem>().lastOrNull()?.itemCode
        val est = item?.let { rates[it] }?.let { r -> grams?.let { r * it / 1000 } }
        return buildSet {
            if (upi > 0) add(upi)
            if (notes > 0) add(notes)
            if (upi > 0 && notes > 0) add(upi + notes)
            addAll(spoken)
            est?.let { add(it) }
            signals.filterIsInstance<UpiCredit>().forEach { add(it.paise) }
        }.filter { it > 0 }.toSet()
    }

    /**
     * Turns a decision into a draft, or null when it must not be used: type NONE, unknown enum, inconsistent
     * type/mode, amount not supported by the signals, udhaar without a customer. Confidence is capped at the
     * model's own value and never above 9000 bp (the LLM cannot reach "certain").
     */
    fun toDraft(d: LlmDecision, signals: List<Signal>, base: SaleDraft, rates: Map<String, Long>): SaleDraft? {
        if (d.type == "NONE") return null
        val type = runCatching { EntryType.valueOf(d.type) }.getOrNull() ?: return null
        val mode = runCatching { PaymentMode.valueOf(d.mode) }.getOrNull() ?: return null
        if (type !in setOf(EntryType.SALE, EntryType.UDHAAR_GIVEN, EntryType.UDHAAR_REPAID)) return null
        if ((type == EntryType.UDHAAR_GIVEN) != (mode == PaymentMode.UDHAAR)) return null
        if (d.amountPaise !in supportedAmounts(signals, rates)) return null
        val spoken = signals.filterIsInstance<SpeechAmount>().lastOrNull()
        if (type == EntryType.UDHAAR_GIVEN && spoken?.customerName == null && spoken?.customerId == null) return null
        if (type != EntryType.SALE && spoken?.intent !in setOf(Intent.UDHAAR, Intent.REPAID)) return null
        val upiSum = signals.filterIsInstance<UpiCredit>().sumOf { it.paise }
        val (cash, upi) = when (mode) {
            PaymentMode.CASH -> d.amountPaise to 0L
            PaymentMode.UPI -> 0L to d.amountPaise
            PaymentMode.MIXED -> { val u = minOf(upiSum, d.amountPaise); if (u == 0L || u == d.amountPaise) return null; (d.amountPaise - u) to u }
            else -> 0L to 0L
        }
        return base.copy(
            type = type, mode = mode, amountPaise = d.amountPaise, cashPaise = cash, upiPaise = upi,
            confidenceBp = d.confidenceBp.coerceIn(0, 9000), evidence = base.evidence.copy(llmUsed = true),
        )
    }

    const val RETRY = "Return valid JSON only."
}
