package com.dhandrishti.core

import com.dhandrishti.core.ledger.LedgerView
import com.dhandrishti.core.ledger.SeqPayload
import com.dhandrishti.core.model.CaptureSource
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.Evidence
import com.dhandrishti.core.model.KeyInitPayload
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.model.SalePayload
import com.dhandrishti.core.model.SecurityLevel
import com.dhandrishti.core.model.StockPayload
import com.dhandrishti.core.plausibility.Band
import com.dhandrishti.core.plausibility.ClockPoint
import com.dhandrishti.core.plausibility.FlagCode
import com.dhandrishti.core.plausibility.PlausibilityEngine
import com.dhandrishti.core.plausibility.PlausibilityInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class PlausibilityTest {
    private val end = LocalDate.of(2026, 12, 31)
    private var seq = 0L
    private val rows = ArrayList<SeqPayload>()

    private fun ts(day: LocalDate, minute: Int, sec: Int = 0) =
        day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() + minute * 60_000L + sec * 1000L

    private fun sale(day: LocalDate, minute: Int, amount: Long = 10000, sec: Int = 0, mode: PaymentMode = PaymentMode.CASH,
                     scene: String? = null, src: CaptureSource = CaptureSource.AUTO) {
        rows += SeqPayload(++seq, SalePayload(EntryType.SALE, ts(day, minute, sec), 0, "b", amount, mode,
            cashPaise = if (mode == PaymentMode.CASH) amount else 0, upiPaise = if (mode == PaymentMode.UPI) amount else 0,
            source = src, confidenceBp = 9000, evidence = Evidence(sceneHash = scene)))
    }

    private fun stock(day: LocalDate, amount: Long) {
        rows += SeqPayload(++seq, StockPayload(EntryType.STOCK_PURCHASE, ts(day, 360), 0, "b", amount, emptyList(), source = CaptureSource.MANUAL))
    }

    private fun input(days: Long = 30) = PlausibilityInput(LedgerView(rows, ZoneOffset.UTC), true, null, end.minusDays(days - 1), end)
    private fun codes(f: List<com.dhandrishti.core.plausibility.Flag>) = f.map { it.code }

    // DUPLICATE_SCENE
    @Test fun duplicateSceneNeedsThreePairs() {
        repeat(2) { sale(end, 600 + it, scene = "ffff0000ffff0000") }
        assertTrue(PlausibilityEngine.duplicateScene(input()).isEmpty())
        sale(end, 700, scene = "ffff0000ffff0001") // 1 bit away → 3 pairs
        assertEquals(listOf(FlagCode.DUPLICATE_SCENE), codes(PlausibilityEngine.duplicateScene(input())))
    }

    @Test fun differentScenesAreFine() {
        listOf("0000000000000000", "ffffffffffffffff", "00000000ffffffff", "ffffffff00000000").forEachIndexed { i, h -> sale(end, 600 + i, scene = h) }
        assertTrue(PlausibilityEngine.duplicateScene(input()).isEmpty())
    }

    // BURST
    @Test fun fiveSalesInAMinuteIsABurst() {
        repeat(4) { sale(end, 600, sec = it * 10) }
        assertTrue(PlausibilityEngine.burst(input()).isEmpty())
        sale(end, 600, sec = 50)
        assertEquals(1, PlausibilityEngine.burst(input()).size)
    }

    @Test fun burstsDoNotOverlapAndAreCapped() {
        repeat(12) { sale(end, 600, sec = it * 4) }
        assertEquals(1, PlausibilityEngine.burst(input()).size)
        for (b in 1..6) repeat(5) { sale(end, 600 + b * 5, sec = it * 5) }
        assertEquals(7, PlausibilityEngine.burst(input()).size)
        val r = PlausibilityEngine.evaluate(input())
        assertEquals(20, r.flags.filter { it.code == FlagCode.BURST }.sumOf { it.penalty }.coerceAtMost(20))
    }

    @Test fun busyVendorHasHigherBurstLimit() {
        for (d in 1L..10L) repeat(6) { sale(end.minusDays(d), 600, sec = it * 5) }
        repeat(5) { sale(end, 600, sec = it * 5) }
        assertTrue(PlausibilityEngine.burst(input(1)).isEmpty()) // today: limit is 6 from history
        repeat(2) { sale(end, 600, sec = 40 + it) }
        assertEquals(1, PlausibilityEngine.burst(input(1)).size) // 7 > 6
    }

    // CLOCK_ROLLBACK
    @Test fun clockRollback() {
        fun run(vararg p: ClockPoint) = PlausibilityEngine.clockRollback(PlausibilityInput(LedgerView(emptyList(), ZoneOffset.UTC), true, null, end, end, clocks = p.toList()))
        assertTrue(run(ClockPoint(1, 1_000_000, 10, "a"), ClockPoint(2, 970_000, 20, "b")).isEmpty()) // 30 s back: tolerated
        assertEquals(2L, run(ClockPoint(1, 1_000_000, 10, "a"), ClockPoint(2, 800_000, 20, "b")).single().seq)
        // same boot: wall moved 10 min, monotonic 1 min → drift 9 min
        assertEquals(2L, run(ClockPoint(1, 0, 0, "a"), ClockPoint(2, 600_000, 60_000, "a")).single().seq)
        // different boots: monotonic restarts, no drift check
        assertTrue(run(ClockPoint(1, 0, 500_000, "a"), ClockPoint(2, 600_000, 1_000, "b")).isEmpty())
        assertTrue(run(ClockPoint(0, 0, null, null), ClockPoint(1, 5_000, 5_000, "a")).isEmpty())
    }

    @Test fun clockPointsFromRows() {
        rows += SeqPayload(0, KeyInitPayload(EntryType.KEY_INIT, 5, "fp", SecurityLevel.SOFTWARE, "1"))
        sale(end, 600)
        val pts = PlausibilityEngine.clockPoints(rows.sortedBy { it.seq })
        assertEquals(listOf(0L, 1L), pts.map { it.seq })
        assertEquals(null, pts[0].monoMs)
        assertEquals("b", pts[1].bootId)
    }

    // STOCK_MISMATCH
    @Test fun stockMismatch() {
        for (d in 0L..6L) stock(end.minusDays(d), 1000)
        sale(end, 600, amount = 20000)
        assertTrue(PlausibilityEngine.stockMismatch(input()).isEmpty()) // 2.9×
        sale(end, 601, amount = 5000)
        assertEquals(listOf(FlagCode.STOCK_MISMATCH), codes(PlausibilityEngine.stockMismatch(input()))) // 3.6×
    }

    @Test fun stockRuleWaitsForSevenDays() {
        for (d in 0L..5L) stock(end.minusDays(d), 100)
        sale(end, 600, amount = 100000)
        assertTrue(PlausibilityEngine.stockMismatch(input()).isEmpty())
    }

    // PRE_LOAN_SPIKE
    @Test fun preLoanSpike() {
        for (d in 7L..27L) sale(end.minusDays(d), 600, amount = 1000)
        for (d in 0L..6L) sale(end.minusDays(d), 600, amount = 1500)
        assertTrue(PlausibilityEngine.preLoanSpike(input()).isEmpty())
        for (d in 0L..6L) sale(end.minusDays(d), 601, amount = 500) // now 2000/day = 2.0×
        assertEquals(listOf(FlagCode.PRE_LOAN_SPIKE), codes(PlausibilityEngine.preLoanSpike(input())))
    }

    @Test fun noSpikeWithoutHistory() {
        for (d in 0L..6L) sale(end.minusDays(d), 600, amount = 5000)
        assertTrue(PlausibilityEngine.preLoanSpike(input()).isEmpty())
    }

    // CASH_SHARE_SHIFT (P2)
    @Test fun cashShareShift() {
        for (d in 7L..34L) { sale(end.minusDays(d), 600, 1000); sale(end.minusDays(d), 601, 1000, mode = PaymentMode.UPI) }
        for (d in 0L..6L) { sale(end.minusDays(d), 600, 1000); sale(end.minusDays(d), 601, 1000, mode = PaymentMode.UPI) }
        assertTrue(PlausibilityEngine.cashShareShift(input(40)).isEmpty())
        for (d in 0L..6L) sale(end.minusDays(d), 602, 8000)
        assertEquals(listOf(FlagCode.CASH_SHARE_SHIFT), codes(PlausibilityEngine.cashShareShift(input(40))))
    }

    // OFF_HOURS (P2)
    @Test fun offHours() {
        for (d in 7L..34L) for (m in listOf(540, 720, 1080)) sale(end.minusDays(d), m) // 09:00, 12:00, 18:00
        for (d in 0L..6L) { sale(end.minusDays(d), 720); sale(end.minusDays(d), 600) }
        sale(end, 1380) // 23:00, 1 of 15
        assertTrue(PlausibilityEngine.offHours(input(40)).isEmpty())
        sale(end.minusDays(1), 1390); sale(end.minusDays(2), 60) // 3 of 17 → 18 %
        assertEquals(listOf(FlagCode.OFF_HOURS), codes(PlausibilityEngine.offHours(input(40))))
    }

    // Whole engine
    @Test fun cleanHistoryScoresHigh() {
        for (d in 0L..20L) { sale(end.minusDays(d), 540 + (d % 5).toInt() * 30, 12000); sale(end.minusDays(d), 800, 8000, mode = PaymentMode.UPI) }
        val r = PlausibilityEngine.evaluate(input())
        assertEquals(emptyList<FlagCode>(), codes(r.flags))
        assertEquals(100, r.score)
        assertEquals(Band.HIGH, r.band)
    }

    @Test fun lowHistoryCapsBandButNoPenalty() {
        sale(end, 600)
        val r = PlausibilityEngine.evaluate(input())
        assertEquals(100, r.score)
        assertEquals(Band.MEDIUM, r.band)
    }
}
