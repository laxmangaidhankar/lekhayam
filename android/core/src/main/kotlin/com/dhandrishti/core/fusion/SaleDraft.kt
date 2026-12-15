package com.dhandrishti.core.fusion

import com.dhandrishti.core.model.CaptureSource
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.Evidence
import com.dhandrishti.core.model.ItemLine
import com.dhandrishti.core.model.PaymentMode
import com.dhandrishti.core.model.SalePayload

/** A resolved but not yet committed sale/udhaar entry. */
data class SaleDraft(
    val type: EntryType,
    val mode: PaymentMode,
    val amountPaise: Long,
    val cashPaise: Long = 0,
    val upiPaise: Long = 0,
    val items: List<ItemLine> = emptyList(),
    val customerId: String? = null,
    val customerName: String? = null,
    val confidenceBp: Int,
    val evidence: Evidence = Evidence(),
    val source: CaptureSource = CaptureSource.AUTO,
) {
    fun toPayload(tsMs: Long, monoMs: Long, bootId: String): SalePayload = SalePayload(
        type = type, tsMs = tsMs, monoMs = monoMs, bootId = bootId, amountPaise = amountPaise, mode = mode,
        cashPaise = cashPaise, upiPaise = upiPaise, items = items, customerId = customerId, source = source,
        confidenceBp = confidenceBp.coerceIn(0, 10000), evidence = evidence,
    )

    companion object {
        /** Manual "+" entry (spec §8.3): tagged MANUAL and counted by plausibility. */
        fun manual(type: EntryType, mode: PaymentMode, amountPaise: Long, customerId: String? = null, customerName: String? = null) = SaleDraft(
            type = type, mode = mode, amountPaise = amountPaise,
            cashPaise = if (mode == PaymentMode.CASH) amountPaise else 0,
            upiPaise = if (mode == PaymentMode.UPI) amountPaise else 0,
            customerId = customerId, customerName = customerName, confidenceBp = 10000, source = CaptureSource.MANUAL,
        )
    }
}
