package com.dhandrishti.core.plausibility

import com.dhandrishti.core.model.CaptureSource
import com.dhandrishti.core.model.EntryType

/** Deterministic plausibility rules (spec §10). */
object PlausibilityEngine {
    const val MIN_HISTORY_DAYS = 14

    fun evaluate(input: PlausibilityInput): TrustResult {
        val flags = ArrayList<Flag>()
        if (!input.chainValid) {
            flags += Flag(FlagCode.CHAIN_BROKEN, input.chainBrokenAt, 100, "Ledger chain verification failed at entry #${input.chainBrokenAt ?: "?"}")
            return TrustScorer.score(flags)
        }
        flags += replayedNotes(input)
        flags += manualHeavy(input)
        flags += lowHistory(input)
        return TrustScorer.score(flags)
    }

    private fun periodSales(input: PlausibilityInput) = input.view.sales.filter {
        (it.type == EntryType.SALE || it.type == EntryType.UDHAAR_GIVEN) && !it.day.isBefore(input.from) && !it.day.isAfter(input.to)
    }

    /** −8 per replayed note sale in the period (TrustScorer caps the total at −40). */
    fun replayedNotes(input: PlausibilityInput): List<Flag> {
        val inPeriod = periodSales(input).map { it.seq }.toSet() +
            input.view.sales.filter { it.type == EntryType.UDHAAR_REPAID && !it.day.isBefore(input.from) && !it.day.isAfter(input.to) }.map { it.seq }
        return input.replays.filter { it.seq in inPeriod }.map {
            Flag(FlagCode.REPLAYED_NOTE, it.seq, 8, "Entry #${it.seq}: the same banknote was already received in entry #${it.firstSeq} within 24 h")
        }
    }

    fun manualHeavy(input: PlausibilityInput): List<Flag> {
        val sales = periodSales(input)
        val total = sales.sumOf { it.amountPaise }
        if (total == 0L) return emptyList()
        val manual = sales.filter { it.source == CaptureSource.MANUAL }.sumOf { it.amountPaise }
        val shareBp = manual * 10000 / total
        return when {
            shareBp > 3500 -> listOf(Flag(FlagCode.MANUAL_HEAVY, null, 20, "Manual entries are ${shareBp / 100}% of sales value (> 35%)"))
            shareBp > 1500 -> listOf(Flag(FlagCode.MANUAL_HEAVY, null, 10, "Manual entries are ${shareBp / 100}% of sales value (> 15%)"))
            else -> emptyList()
        }
    }

    fun lowHistory(input: PlausibilityInput): List<Flag> {
        val days = periodSales(input).map { it.day }.distinct().size
        return if (days < MIN_HISTORY_DAYS) listOf(Flag(FlagCode.LOW_HISTORY, null, 0, "Only $days active days (< $MIN_HISTORY_DAYS); band capped at MEDIUM")) else emptyList()
    }
}
