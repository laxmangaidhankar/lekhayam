package com.dhandrishti.app.data

import com.dhandrishti.core.chain.ChainReport
import com.dhandrishti.core.ledger.LedgerView
import com.dhandrishti.core.plausibility.PlausibilityEngine
import com.dhandrishti.core.plausibility.PlausibilityInput
import com.dhandrishti.core.plausibility.TrustResult
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Gathers ledger + local tables and runs the pure plausibility engine (spec §10). */
@Singleton
class TrustService @Inject constructor(private val ledger: LedgerRepository) {
    data class Evaluation(val view: LedgerView, val chain: ChainReport, val trust: TrustResult)

    suspend fun evaluate(from: LocalDate, to: LocalDate): Evaluation {
        val chain = ledger.verify()
        val rows = ledger.snapshotRows()
        val view = com.dhandrishti.core.ledger.LedgerView(rows, ledger.zone)
        val trust = PlausibilityEngine.evaluate(
            PlausibilityInput(view = view, chainValid = chain.valid, chainBrokenAt = chain.firstBadSeq, from = from, to = to,
                replays = com.dhandrishti.core.plausibility.ReplayDetector.find(view),
                clocks = PlausibilityEngine.clockPoints(rows)),
        )
        return Evaluation(view, chain, trust)
    }
}
