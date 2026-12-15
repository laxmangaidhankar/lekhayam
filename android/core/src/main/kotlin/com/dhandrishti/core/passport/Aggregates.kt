package com.dhandrishti.core.passport

import com.dhandrishti.core.ledger.LedgerView
import com.dhandrishti.core.model.CaptureSource
import com.dhandrishti.core.model.EntryType
import java.time.LocalDate

/** Period metrics for the passport (spec §11.1). Integer arithmetic only. */
object Aggregates {
    data class Result(val metrics: Metrics, val manualShareBp: Int, val dailySales: Map<LocalDate, Long>)

    fun compute(view: LedgerView, from: LocalDate, to: LocalDate): Result {
        val inPeriod = view.sales.filter { !it.day.isBefore(from) && !it.day.isAfter(to) }
        val salesLike = inPeriod.filter { it.type == EntryType.SALE || it.type == EntryType.UDHAAR_GIVEN }
        val daily = salesLike.groupBy { it.day }.mapValues { (_, l) -> l.sumOf { it.amountPaise } }.toSortedMap()
        val total = daily.values.sum()
        val activeDays = daily.size
        val sorted = daily.values.sorted()
        val cash = inPeriod.filter { it.type == EntryType.SALE }.sumOf { it.cashPaise }
        val upi = inPeriod.filter { it.type == EntryType.SALE }.sumOf { it.upiPaise }
        val given = inPeriod.filter { it.type == EntryType.UDHAAR_GIVEN }.sumOf { it.amountPaise }
        val repaid = inPeriod.filter { it.type == EntryType.UDHAAR_REPAID }.sumOf { it.amountPaise }
        val outstanding = view.udhaarBalances().values.sumOf { maxOf(0L, it) }
        val manual = salesLike.filter { it.source == CaptureSource.MANUAL }.sumOf { it.amountPaise }
        val stock = view.stock.filter { !it.day.isBefore(from) && !it.day.isAfter(to) }.sumOf { it.amountPaise }

        val metrics = Metrics(
            activeDays = activeDays,
            totalSalesPaise = total,
            avgDailySalesPaise = if (activeDays == 0) 0 else total / activeDays,
            medianDailySalesPaise = median(sorted),
            p10DailySalesPaise = percentileNearestRank(sorted, 10),
            salesCount = salesLike.size,
            cashShareBp = bp(cash, cash + upi),
            upiShareBp = if (cash + upi == 0L) 0 else 10000 - bp(cash, cash + upi),
            stockPurchasesPaise = stock,
            udhaarOutstandingPaise = outstanding,
            udhaarRepaymentBp = minOf(10000, bp(repaid, given)),
        )
        return Result(metrics, bp(manual, total), daily)
    }

    fun bp(part: Long, whole: Long): Int = if (whole <= 0L) 0 else (part * 10000 / whole).toInt()

    fun median(sorted: List<Long>): Long = when {
        sorted.isEmpty() -> 0
        sorted.size % 2 == 1 -> sorted[sorted.size / 2]
        else -> (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
    }

    /** Nearest-rank percentile: rank = ceil(p/100 × n). */
    fun percentileNearestRank(sorted: List<Long>, p: Int): Long {
        if (sorted.isEmpty()) return 0
        val rank = (p * sorted.size + 99) / 100
        return sorted[(rank - 1).coerceIn(0, sorted.size - 1)]
    }
}
