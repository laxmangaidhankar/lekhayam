package com.dhandrishti.app.llm

import com.dhandrishti.core.ledger.DayTotals
import com.dhandrishti.core.model.Lang
import com.dhandrishti.core.passport.Metrics
import com.dhandrishti.core.plausibility.TrustResult
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

/** Plain-language explanations in the vendor's language (spec §9.3). Null when the LLM is unavailable. */
@Singleton
class Explainer @Inject constructor(private val client: LlmClient, private val prompts: PromptStore) {
    val available get() = client.isAvailable

    suspend fun passport(m: Metrics, t: TrustResult, lang: Lang): String? {
        val input = buildJsonObject {
            put("trustScore", t.score); put("band", t.band.name)
            put("activeDays", m.activeDays); put("avgDailySalesRupees", m.avgDailySalesPaise / 100)
            put("totalSalesRupees", m.totalSalesPaise / 100); put("cashSharePercent", m.cashShareBp / 100); put("upiSharePercent", m.upiShareBp / 100)
            put("udhaarOutstandingRupees", m.udhaarOutstandingPaise / 100)
            put("flags", buildJsonArray { t.flags.forEach { f -> add(buildJsonObject { put("code", f.code.name); put("detail", f.detail); put("penalty", f.penalty) }) } })
        }.toString()
        return client.complete(prompts.get("passport_explainer", lang), input, maxTokens = 200, timeoutMs = 20_000)?.trim()?.takeIf { it.isNotEmpty() }
    }

    suspend fun daily(d: DayTotals, lang: Lang): String? {
        val input = buildJsonObject {
            put("salesCount", d.salesCount); put("cashRupees", d.cashPaise / 100); put("upiRupees", d.upiPaise / 100)
            put("totalRupees", (d.cashPaise + d.upiPaise) / 100)
            put("udhaarGivenRupees", d.udhaarGivenPaise / 100); put("udhaarRepaidRupees", d.udhaarRepaidPaise / 100)
        }.toString()
        return client.complete(prompts.get("daily_summary", lang), input, maxTokens = 120, timeoutMs = 15_000)?.trim()?.takeIf { it.isNotEmpty() }
    }
}
