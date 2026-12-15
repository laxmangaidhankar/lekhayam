package com.dhandrishti.app.data

import com.dhandrishti.app.data.db.LedgerEntity
import com.dhandrishti.app.data.db.LocalNoteDao
import com.dhandrishti.app.data.db.LocalNoteEntity
import com.dhandrishti.core.fusion.SaleDraft
import com.dhandrishti.core.model.CorrectionPayload
import com.dhandrishti.core.model.EntryType
import javax.inject.Inject
import javax.inject.Singleton

/** Turns drafts into signed ledger entries. Transcripts and names go to local_notes only. */
@Singleton
class EntryWriter @Inject constructor(
    private val ledger: LedgerRepository,
    private val customers: CustomerRepository,
    private val notes: LocalNoteDao,
    private val serialSeen: com.dhandrishti.app.data.db.SerialSeenDao,
) {
    suspend fun commit(draft: SaleDraft, asrText: String? = null): LedgerEntity {
        var d = draft
        if (d.customerId == null && !d.customerName.isNullOrBlank()) d = d.copy(customerId = customers.findOrCreate(d.customerName!!).id)
        val s = ledger.stamp()
        val entity = ledger.append(d.toPayload(s.tsMs, s.monoMs, s.bootId))
        if (asrText != null || d.customerName != null) notes.upsert(LocalNoteEntity(entity.entryId, asrText, d.customerName))
        // serial_seen: fast index of received note hashes for the live replay notice (the flag uses the ledger).
        if (d.type == EntryType.SALE || d.type == EntryType.UDHAAR_REPAID) {
            d.evidence.notes.mapNotNull { it.serialHash }.distinct().forEach { h ->
                val prev = serialSeen.get(h)
                serialSeen.upsert(prev?.copy(lastTsMs = s.tsMs, count = prev.count + 1)
                    ?: com.dhandrishti.app.data.db.SerialSeenEntity(h, entity.seq, s.tsMs, 1))
            }
        }
        return entity
    }

    suspend fun void(targetSeq: Long, reason: String): LedgerEntity {
        val s = ledger.stamp()
        return ledger.append(CorrectionPayload(EntryType.CORRECTION, s.tsMs, s.monoMs, s.bootId, targetSeq, CorrectionPayload.VOID, null, reason))
    }

    suspend fun amend(targetSeq: Long, newAmountPaise: Long, reason: String): LedgerEntity {
        val s = ledger.stamp()
        return ledger.append(CorrectionPayload(EntryType.CORRECTION, s.tsMs, s.monoMs, s.bootId, targetSeq, CorrectionPayload.AMEND, newAmountPaise, reason))
    }
}
