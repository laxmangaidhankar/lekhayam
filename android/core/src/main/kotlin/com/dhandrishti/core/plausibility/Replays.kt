package com.dhandrishti.core.plausibility

import com.dhandrishti.core.ledger.LedgerView
import com.dhandrishti.core.model.EntryType

/**
 * REPLAYED_NOTE input (spec §10): an incoming sale whose note `serialHash` was already received in another
 * sale within 24 h. Derived from the signed ledger, so anyone holding the ledger can recompute it.
 * The app also keeps `serial_seen` as a fast index for the live warning.
 */
object ReplayDetector {
    const val WINDOW_MS = 24L * 60 * 60 * 1000

    fun find(view: LedgerView): List<ReplayEvent> {
        val last = HashMap<String, Pair<Long, Long>>() // hash -> (seq, tsMs) of the latest sighting
        val out = ArrayList<ReplayEvent>()
        val incoming = view.sales.filter { it.type == EntryType.SALE || it.type == EntryType.UDHAAR_REPAID }.sortedBy { it.seq }
        for (s in incoming) {
            val hashes = s.evidence.notes.mapNotNull { it.serialHash }.distinct()
            for (h in hashes) {
                val prev = last[h]
                if (prev != null && s.tsMs - prev.second in 0..WINDOW_MS) out += ReplayEvent(s.seq, prev.first)
                last[h] = s.seq to s.tsMs
            }
        }
        return out
    }
}
