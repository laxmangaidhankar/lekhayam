package com.dhandrishti.core.plausibility

import com.dhandrishti.core.ledger.LedgerView
import java.time.LocalDate

enum class FlagCode { CHAIN_BROKEN, REPLAYED_NOTE, DUPLICATE_SCENE, BURST, CLOCK_ROLLBACK, MANUAL_HEAVY, STOCK_MISMATCH, PRE_LOAN_SPIKE, CASH_SHARE_SHIFT, OFF_HOURS, LOW_HISTORY }

enum class Band { HIGH, MEDIUM, LOW }

/** One finding. [penalty] is in score points; [detail] is human readable and contains no personal data. */
data class Flag(val code: FlagCode, val seq: Long?, val penalty: Int, val detail: String)

data class TrustResult(val score: Int, val band: Band, val flags: List<Flag>) {
    /** Count per code for the passport integrity block. Only codes that fired are listed (keeps the QR small); the dashboard shows absent codes as 0. */
    fun counts(): Map<String, Int> = flags.groupingBy { it.code.name }.eachCount().toSortedMap()
    val passportBlocked: Boolean get() = flags.any { it.code == FlagCode.CHAIN_BROKEN }
}

object TrustScorer {
    fun band(score: Int, lowHistory: Boolean): Band {
        val b = when { score >= 80 -> Band.HIGH; score >= 60 -> Band.MEDIUM; else -> Band.LOW }
        return if (lowHistory && b == Band.HIGH) Band.MEDIUM else b
    }

    /** trustScore = clamp(100 − Σ penalties, 0, 100) with per-code caps (spec §10). */
    fun score(flags: List<Flag>): TrustResult {
        if (flags.any { it.code == FlagCode.CHAIN_BROKEN }) return TrustResult(0, Band.LOW, flags)
        val caps = mapOf(FlagCode.REPLAYED_NOTE to 40, FlagCode.BURST to 20)
        val penalty = flags.groupBy { it.code }.entries.sumOf { (code, list) ->
            val sum = list.sumOf { it.penalty }
            caps[code]?.let { minOf(it, sum) } ?: sum
        }
        val score = (100 - penalty).coerceIn(0, 100)
        return TrustResult(score, band(score, flags.any { it.code == FlagCode.LOW_HISTORY }), flags)
    }
}

/** Everything the rules need. Built by the app from the ledger + local tables. */
data class PlausibilityInput(
    val view: LedgerView,
    val chainValid: Boolean,
    val chainBrokenAt: Long? = null,
    val from: LocalDate,
    val to: LocalDate,
    val replays: List<ReplayEvent> = emptyList(),
    val clocks: List<ClockPoint> = emptyList(),
)

/** A note whose serialHash was already seen as incoming within 24 h. */
data class ReplayEvent(val seq: Long, val firstSeq: Long)

/** Timestamps of each entry in seq order, for CLOCK_ROLLBACK. */
data class ClockPoint(val seq: Long, val tsMs: Long, val monoMs: Long?, val bootId: String?)
