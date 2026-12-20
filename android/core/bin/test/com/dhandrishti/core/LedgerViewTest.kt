package com.dhandrishti.core

import com.dhandrishti.core.ledger.LedgerView
import com.dhandrishti.core.ledger.SeqPayload
import com.dhandrishti.core.model.CaptureSource
import com.dhandrishti.core.model.CorrectionPayload
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.Evidence
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.model.SalePayload
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class LedgerViewTest {
    private val day0 = LocalDate.of(2026, 12, 1)
    private val t0 = day0.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() + 36_000_000

    private fun sale(type: EntryType, amount: Long, mode: PaymentMode, upi: Long = 0, cust: String? = null, src: CaptureSource = CaptureSource.AUTO) =
        SalePayload(type, t0, 0, "b", amount, mode, upiPaise = upi, customerId = cust, source = src, confidenceBp = 9000, evidence = Evidence())

    @Test fun totalsAndCorrections() {
        val rows = listOf(
            SeqPayload(1, sale(EntryType.SALE, 12000, PaymentMode.CASH)),
            SeqPayload(2, sale(EntryType.SALE, 8000, PaymentMode.UPI)),
            SeqPayload(3, sale(EntryType.SALE, 30000, PaymentMode.MIXED, upi = 10000)),
            SeqPayload(4, sale(EntryType.UDHAAR_GIVEN, 5000, PaymentMode.UDHAAR, cust = "c1")),
            SeqPayload(5, sale(EntryType.UDHAAR_REPAID, 2000, PaymentMode.CASH, cust = "c1")),
            SeqPayload(6, sale(EntryType.SALE, 99900, PaymentMode.CASH, src = CaptureSource.MANUAL)),
            SeqPayload(7, CorrectionPayload(EntryType.CORRECTION, t0, 0, "b", 6, CorrectionPayload.VOID, reason = "typo")),
            SeqPayload(8, CorrectionPayload(EntryType.CORRECTION, t0, 0, "b", 1, CorrectionPayload.AMEND, 15000, "wrong amount")),
        )
        val v = LedgerView(rows, ZoneOffset.UTC)
        val t = v.totalsFor(day0)
        assertEquals(15000L + 20000L, t.cashPaise)
        assertEquals(8000L + 10000L, t.upiPaise)
        assertEquals(5000L, t.udhaarGivenPaise)
        assertEquals(2000L, t.udhaarRepaidPaise)
        assertEquals(4, t.salesCount)
        assertEquals(mapOf("c1" to 3000L), v.udhaarBalances())
        assertEquals(0, v.manualCount)
    }
}
