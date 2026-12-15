package com.dhandrishti.core.ledger

import com.dhandrishti.core.model.CaptureSource
import com.dhandrishti.core.model.CorrectionPayload
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.Evidence
import com.dhandrishti.core.model.LedgerPayload
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.model.SalePayload
import com.dhandrishti.core.model.StockPayload
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A decoded ledger row. */
data class SeqPayload(val seq: Long, val payload: LedgerPayload)

/** A sale/udhaar entry after CORRECTION entries have been applied. */
data class EffectiveSale(
    val seq: Long,
    val type: EntryType,
    val tsMs: Long,
    val day: LocalDate,
    val amountPaise: Long,
    val mode: PaymentMode,
    val cashPaise: Long,
    val upiPaise: Long,
    val source: CaptureSource,
    val customerId: String?,
    val confidenceBp: Int,
    val evidence: Evidence,
    val amended: Boolean,
    val items: List<com.dhandrishti.core.model.ItemLine> = emptyList(),
)

data class EffectiveStock(val seq: Long, val tsMs: Long, val day: LocalDate, val amountPaise: Long)

data class DayTotals(
    val cashPaise: Long = 0,
    val upiPaise: Long = 0,
    val udhaarGivenPaise: Long = 0,
    val udhaarRepaidPaise: Long = 0,
    val salesCount: Int = 0,
) {
    /** Sales value = goods sold today, paid now (cash/UPI) or on credit. */
    val salesPaise: Long get() = cashPaise + upiPaise + udhaarGivenPaise
}

/** Applies corrections and derives effective entries. Pure and deterministic. */
class LedgerView(rows: List<SeqPayload>, private val zone: ZoneId) {
    val sales: List<EffectiveSale>
    val stock: List<EffectiveStock>
    val manualCount: Int

    init {
        val voided = HashSet<Long>()
        val amended = HashMap<Long, Long>()
        for (r in rows) {
            val p = r.payload
            if (p is CorrectionPayload) when (p.action) {
                CorrectionPayload.VOID -> voided += p.targetSeq
                CorrectionPayload.AMEND -> p.newAmountPaise?.let { amended[p.targetSeq] = it }
            }
        }
        sales = rows.mapNotNull { r ->
            val p = r.payload as? SalePayload ?: return@mapNotNull null
            if (r.seq in voided) return@mapNotNull null
            val amount = amended[r.seq] ?: p.amountPaise
            val (cash, upi) = split(p, amount)
            EffectiveSale(r.seq, p.type, p.tsMs, day(p.tsMs), amount, p.mode, cash, upi, p.source, p.customerId, p.confidenceBp, p.evidence, r.seq in amended, p.items)
        }
        stock = rows.mapNotNull { r ->
            val p = r.payload as? StockPayload ?: return@mapNotNull null
            if (r.seq in voided) return@mapNotNull null
            EffectiveStock(r.seq, p.tsMs, day(p.tsMs), amended[r.seq] ?: p.amountPaise)
        }
        manualCount = sales.count { it.source == CaptureSource.MANUAL }
    }

    fun day(tsMs: Long): LocalDate = Instant.ofEpochMilli(tsMs).atZone(zone).toLocalDate()
    fun minuteOfDay(tsMs: Long): Int = Instant.ofEpochMilli(tsMs).atZone(zone).let { it.hour * 60 + it.minute }

    private fun split(p: SalePayload, amount: Long): Pair<Long, Long> = when (p.mode) {
        PaymentMode.CASH -> amount to 0L
        PaymentMode.UPI -> 0L to amount
        PaymentMode.MIXED -> { val upi = minOf(p.upiPaise, amount); (amount - upi) to upi }
        PaymentMode.UDHAAR, PaymentMode.UNKNOWN -> 0L to 0L
    }

    fun totalsFor(day: LocalDate): DayTotals = sales.filter { it.day == day }.fold(DayTotals()) { t, s ->
        when (s.type) {
            EntryType.SALE -> t.copy(cashPaise = t.cashPaise + s.cashPaise, upiPaise = t.upiPaise + s.upiPaise, salesCount = t.salesCount + 1)
            EntryType.UDHAAR_GIVEN -> t.copy(udhaarGivenPaise = t.udhaarGivenPaise + s.amountPaise, salesCount = t.salesCount + 1)
            EntryType.UDHAAR_REPAID -> t.copy(udhaarRepaidPaise = t.udhaarRepaidPaise + s.amountPaise)
            else -> t
        }
    }

    /** Outstanding udhaar per customer id (given − repaid). Entries without a customer go under "". */
    fun udhaarBalances(): Map<String, Long> {
        val m = LinkedHashMap<String, Long>()
        for (s in sales) {
            val k = s.customerId ?: ""
            when (s.type) {
                EntryType.UDHAAR_GIVEN -> m[k] = (m[k] ?: 0) + s.amountPaise
                EntryType.UDHAAR_REPAID -> m[k] = (m[k] ?: 0) - s.amountPaise
                else -> {}
            }
        }
        return m
    }
}
