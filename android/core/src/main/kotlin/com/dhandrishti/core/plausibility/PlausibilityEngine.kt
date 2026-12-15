package com.dhandrishti.core.plausibility

import com.dhandrishti.core.ledger.EffectiveSale
import com.dhandrishti.core.ledger.SeqPayload
import com.dhandrishti.core.model.CaptureSource
import com.dhandrishti.core.model.CorrectionPayload
import com.dhandrishti.core.model.DayPayload
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.KeyInitPayload
import com.dhandrishti.core.model.SalePayload
import com.dhandrishti.core.model.StockPayload
import com.dhandrishti.core.vision.DHash
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Deterministic plausibility rules (spec §10). Pure; integer money. Thresholds are constants here so the
 * README and the dashboard explanations can quote them. Flag details never contain names, serials or text.
 */
object PlausibilityEngine {
    const val MIN_HISTORY_DAYS = 14
    const val SCENE_HAMMING_MAX = 5
    const val SCENE_MIN_PAIRS = 3
    const val BURST_MIN = 4
    const val CLOCK_BACK_TOLERANCE_MS = 60_000L
    const val CLOCK_DRIFT_MAX_MS = 120_000L
    const val STOCK_RATIO_X10 = 30 // 3.0×
    const val STOCK_MIN_DAYS = 7
    const val SPIKE_RATIO_X10 = 18 // 1.8×

    fun evaluate(input: PlausibilityInput): TrustResult {
        val flags = ArrayList<Flag>()
        if (!input.chainValid) {
            flags += Flag(FlagCode.CHAIN_BROKEN, input.chainBrokenAt, 100, "Ledger chain verification failed at entry #${input.chainBrokenAt ?: "?"}")
            return TrustScorer.score(flags)
        }
        flags += replayedNotes(input)
        flags += duplicateScene(input)
        flags += burst(input)
        flags += clockRollback(input)
        flags += manualHeavy(input)
        flags += stockMismatch(input)
        flags += preLoanSpike(input)
        flags += cashShareShift(input)
        flags += offHours(input)
        flags += lowHistory(input)
        return TrustScorer.score(flags)
    }

    /** Value-bearing sales: SALE and UDHAAR_GIVEN (repayments are not new sales). */
    private fun isSale(s: EffectiveSale) = s.type == EntryType.SALE || s.type == EntryType.UDHAAR_GIVEN
    private fun inRange(d: LocalDate, from: LocalDate, to: LocalDate) = !d.isBefore(from) && !d.isAfter(to)
    private fun periodSales(input: PlausibilityInput) = input.view.sales.filter { isSale(it) && inRange(it.day, input.from, input.to) }

    // ---- P0 ----

    /** −8 per replayed note sale in the period (cap −40 in TrustScorer). */
    fun replayedNotes(input: PlausibilityInput): List<Flag> {
        val inPeriod = input.view.sales.filter {
            (it.type == EntryType.SALE || it.type == EntryType.UDHAAR_REPAID) && inRange(it.day, input.from, input.to)
        }.map { it.seq }.toSet()
        return input.replays.filter { it.seq in inPeriod }.map {
            Flag(FlagCode.REPLAYED_NOTE, it.seq, 8, "Entry #${it.seq}: the same banknote was already received in entry #${it.firstSeq} within 24 h")
        }
    }

    /**
     * Wall clock went back more than 60 s against the latest time seen so far, or, within one boot, wall-clock and
     * monotonic deltas disagree by more than 2 min. One flag, −15.
     */
    fun clockRollback(input: PlausibilityInput): List<Flag> {
        val pts = input.clocks.sortedBy { it.seq }
        var maxTs = Long.MIN_VALUE
        val lastByBoot = HashMap<String, ClockPoint>()
        val bad = ArrayList<Long>()
        for (p in pts) {
            if (maxTs != Long.MIN_VALUE && p.tsMs < maxTs - CLOCK_BACK_TOLERANCE_MS) bad += p.seq
            else if (p.monoMs != null && p.bootId != null) {
                val prev = lastByBoot[p.bootId]
                if (prev?.monoMs != null && abs((p.tsMs - prev.tsMs) - (p.monoMs - prev.monoMs)) > CLOCK_DRIFT_MAX_MS) bad += p.seq
            }
            maxTs = maxOf(maxTs, p.tsMs)
            if (p.monoMs != null && p.bootId != null) lastByBoot[p.bootId] = p
        }
        if (bad.isEmpty()) return emptyList()
        return listOf(Flag(FlagCode.CLOCK_ROLLBACK, bad.first(), 15,
            "Clock inconsistency at ${bad.size} entr${if (bad.size == 1) "y" else "ies"} (first #${bad.first()})"))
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

    // ---- P1 ----

    /** Same day, ≥3 pairs of sales whose scene hashes differ by ≤5 bits. −10 once. */
    fun duplicateScene(input: PlausibilityInput): List<Flag> {
        val days = periodSales(input).filter { it.evidence.sceneHash != null }.groupBy { it.day }
        val hit = days.mapNotNull { (day, list) ->
            var pairs = 0
            for (i in list.indices) for (j in i + 1 until list.size) {
                if (DHash.hamming(list[i].evidence.sceneHash!!, list[j].evidence.sceneHash!!) <= SCENE_HAMMING_MAX) pairs++
            }
            if (pairs >= SCENE_MIN_PAIRS) day to pairs else null
        }
        if (hit.isEmpty()) return emptyList()
        return listOf(Flag(FlagCode.DUPLICATE_SCENE, null, 10,
            "Near-identical counter scenes on ${hit.size} day(s), up to ${hit.maxOf { it.second }} pairs in one day"))
    }

    /**
     * More sales in any 60 s than max(4, the vendor's p99 sales-per-active-minute over the 14 days before that
     * day; the day itself is excluded so a burst cannot raise its own limit). −5 per burst (cap −20 in TrustScorer).
     * Bursts do not overlap.
     */
    fun burst(input: PlausibilityInput): List<Flag> {
        val all = input.view.sales.filter(::isSale)
        val limits = HashMap<LocalDate, Int>()
        fun limitFor(day: LocalDate) = limits.getOrPut(day) {
            val perMinute = all.filter { inRange(it.day, day.minusDays(14), day.minusDays(1)) }
                .groupingBy { it.tsMs / 60_000 }.eachCount().values.sorted()
            val p99 = if (perMinute.isEmpty()) 0 else perMinute[((perMinute.size * 99 + 99) / 100 - 1).coerceIn(0, perMinute.size - 1)]
            maxOf(BURST_MIN, p99)
        }
        val ts = periodSales(input).sortedBy { it.tsMs }
        val out = ArrayList<Flag>()
        var i = 0
        var start = 0
        while (i < ts.size) {
            while (ts[i].tsMs - ts[start].tsMs >= 60_000) start++
            val n = i - start + 1
            val limit = limitFor(ts[start].day)
            if (n > limit) {
                out += Flag(FlagCode.BURST, ts[start].seq, 5, "$n sales within 60 s from entry #${ts[start].seq} (usual max $limit)")
                // skip past this burst
                val end = ts[start].tsMs + 60_000
                while (i < ts.size && ts[i].tsMs < end) i++
                start = i
                continue
            }
            i++
        }
        return out
    }

    /** Period sales > 3.0 × period stock purchases, once there are ≥7 days with stock entries. −15. */
    fun stockMismatch(input: PlausibilityInput): List<Flag> {
        val stock = input.view.stock.filter { inRange(it.day, input.from, input.to) }
        if (stock.map { it.day }.distinct().size < STOCK_MIN_DAYS) return emptyList()
        val stockTotal = stock.sumOf { it.amountPaise }
        val salesTotal = periodSales(input).sumOf { it.amountPaise }
        if (stockTotal <= 0 || salesTotal * 10 <= stockTotal * STOCK_RATIO_X10) return emptyList()
        return listOf(Flag(FlagCode.STOCK_MISMATCH, null, 15,
            "Sales are ${salesTotal * 10 / stockTotal / 10}.${salesTotal * 10 / stockTotal % 10}× stock purchases (> 3.0×)"))
    }

    /** Average daily sales of the last 7 days > 1.8 × the previous 21 days. −10. */
    fun preLoanSpike(input: PlausibilityInput): List<Flag> {
        val recentFrom = input.to.minusDays(6)
        val prevFrom = recentFrom.minusDays(21)
        val prevTo = recentFrom.minusDays(1)
        val sales = input.view.sales.filter(::isSale)
        val recent = sales.filter { inRange(it.day, recentFrom, input.to) }.sumOf { it.amountPaise }
        val prev = sales.filter { inRange(it.day, prevFrom, prevTo) }.sumOf { it.amountPaise }
        if (prev <= 0) return emptyList()
        // recent/7 > 1.8 × prev/21  ⇔  recent × 21 × 10 > 18 × prev × 7
        if (recent * 21 * 10 <= SPIKE_RATIO_X10 * prev * 7) return emptyList()
        val ratioX10 = recent * 21 * 10 / (prev * 7)
        return listOf(Flag(FlagCode.PRE_LOAN_SPIKE, null, 10, "Last 7 days average ${ratioX10 / 10}.${ratioX10 % 10}× the previous 21 days (> 1.8×)"))
    }

    // ---- P2 ----

    /** Cash share of the last 7 days vs. daily cash shares of the 28 days before: > 3σ (σ ≥ 2 pp). −5. */
    fun cashShareShift(input: PlausibilityInput): List<Flag> {
        val recentFrom = input.to.minusDays(6)
        val histFrom = recentFrom.minusDays(28)
        val sales = input.view.sales.filter { it.type == EntryType.SALE }
        val hist = sales.filter { inRange(it.day, histFrom, recentFrom.minusDays(1)) }.groupBy { it.day }
            .values.mapNotNull { d -> d.sumOf { it.amountPaise }.takeIf { it > 0 }?.let { tot -> d.sumOf { it.cashPaise } * 10000.0 / tot } }
        if (hist.size < MIN_HISTORY_DAYS) return emptyList()
        val recent = sales.filter { inRange(it.day, recentFrom, input.to) }
        val tot = recent.sumOf { it.amountPaise }
        if (tot == 0L) return emptyList()
        val share = recent.sumOf { it.cashPaise } * 10000.0 / tot
        val mean = hist.average()
        val sd = maxOf(200.0, sqrt(hist.sumOf { (it - mean) * (it - mean) } / hist.size))
        if (abs(share - mean) <= 3 * sd) return emptyList()
        return listOf(Flag(FlagCode.CASH_SHARE_SHIFT, null, 5,
            "Cash share ${(share / 100).toInt()}% in the last 7 days vs. usual ${(mean / 100).toInt()}%"))
    }

    /**
     * Operating hours learned from the 28 days before the last 7 (5th–95th percentile of minute-of-day, ±30 min,
     * needs ≥50 sales). > 10 % of last-7-day sales outside them → −5.
     */
    fun offHours(input: PlausibilityInput): List<Flag> {
        val recentFrom = input.to.minusDays(6)
        val histFrom = recentFrom.minusDays(28)
        val sales = input.view.sales.filter(::isSale)
        fun minuteOfDay(s: EffectiveSale) = input.view.minuteOfDay(s.tsMs)
        val hist = sales.filter { inRange(it.day, histFrom, recentFrom.minusDays(1)) }.map(::minuteOfDay).sorted()
        if (hist.size < 50) return emptyList()
        val lo = hist[hist.size * 5 / 100] - 30
        val hi = hist[(hist.size * 95 / 100).coerceAtMost(hist.size - 1)] + 30
        val recent = sales.filter { inRange(it.day, recentFrom, input.to) }
        if (recent.isEmpty()) return emptyList()
        val outside = recent.count { minuteOfDay(it) !in lo..hi }
        if (outside * 10 <= recent.size) return emptyList()
        return listOf(Flag(FlagCode.OFF_HOURS, null, 5,
            "$outside of ${recent.size} recent sales outside usual hours ${hhmm(lo)}–${hhmm(hi)}"))
    }

    private fun hhmm(m: Int) = "%02d:%02d".format(m.coerceIn(0, 1439) / 60, m.coerceIn(0, 1439) % 60)

    /** Timestamps of every entry in seq order, for CLOCK_ROLLBACK. */
    fun clockPoints(rows: List<SeqPayload>): List<ClockPoint> = rows.map { r ->
        when (val p = r.payload) {
            is SalePayload -> ClockPoint(r.seq, p.tsMs, p.monoMs, p.bootId)
            is StockPayload -> ClockPoint(r.seq, p.tsMs, p.monoMs, p.bootId)
            is CorrectionPayload -> ClockPoint(r.seq, p.tsMs, p.monoMs, p.bootId)
            is DayPayload -> ClockPoint(r.seq, p.tsMs, p.monoMs, p.bootId)
            is KeyInitPayload -> ClockPoint(r.seq, p.tsMs, null, null)
        }
    }
}
