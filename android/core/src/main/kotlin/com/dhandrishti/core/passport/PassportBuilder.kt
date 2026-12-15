package com.dhandrishti.core.passport

import com.dhandrishti.core.chain.ChainReport
import com.dhandrishti.core.ledger.LedgerView
import com.dhandrishti.core.plausibility.TrustResult
import java.time.LocalDate

/** Builds the passport payload from the ledger, chain report and trust result (spec §11). */
object PassportBuilder {
    fun build(
        view: LedgerView,
        from: LocalDate,
        to: LocalDate,
        vendor: Vendor,
        chain: ChainReport,
        trust: TrustResult,
        device: Device,
        nowMs: Long,
        pid: String,
        challenge: String? = null,
    ): Passport {
        require(chain.valid && !trust.passportBlocked) { "Passport blocked: ledger chain is broken" }
        val agg = Aggregates.compute(view, from, to)
        return Passport(
            pid = pid,
            issuedAtMs = nowMs,
            expiresAtMs = nowMs + PassportSigning.EXPIRY_MS,
            period = Period(from.toString(), to.toString()),
            vendor = vendor,
            metrics = agg.metrics,
            integrity = Integrity(
                chainValid = chain.valid,
                chainLength = chain.length,
                chainHeadHash = chain.headHashHex ?: "",
                manualShareBp = agg.manualShareBp,
                flags = trust.counts(),
                trustScore = trust.score,
                band = trust.band.name,
            ),
            device = device,
            challenge = challenge,
        )
    }
}
