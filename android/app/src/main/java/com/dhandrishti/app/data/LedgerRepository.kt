package com.dhandrishti.app.data

import com.dhandrishti.app.data.db.LedgerDao
import com.dhandrishti.app.data.db.LedgerEntity
import com.dhandrishti.core.ledger.LedgerView
import com.dhandrishti.core.ledger.SeqPayload
import com.dhandrishti.core.model.LedgerPayload
import com.dhandrishti.core.model.Payloads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class LedgerEntry(val entity: LedgerEntity, val payload: LedgerPayload?)

/**
 * The record book. Entries are only added: a mistake is fixed with a new CORRECTION entry, so the history
 * of what was recorded stays visible. Entry numbers (seq) start at 1 and are the receipt numbers.
 */
@Singleton
class LedgerRepository @Inject constructor(
    private val dao: LedgerDao,
    private val clock: ClockSource,
) {
    private val mutex = Mutex()

    val entries: Flow<List<LedgerEntry>> = dao.observeAll()
        .map { list -> list.map { LedgerEntry(it, Payloads.decode(it.payloadJson)) } }
        .flowOn(Dispatchers.Default)

    val zone: ZoneId get() = ZoneId.systemDefault()

    fun view(entries: List<LedgerEntry>): LedgerView =
        LedgerView(entries.mapNotNull { e -> e.payload?.let { SeqPayload(e.entity.seq, it) } }.sortedBy { it.seq }, zone)

    suspend fun snapshotView(): LedgerView = view(dao.all().map { LedgerEntry(it, Payloads.decode(it.payloadJson)) })

    suspend fun append(payload: LedgerPayload): LedgerEntity = mutex.withLock {
        val seq = (dao.head()?.seq ?: 0) + 1
        LedgerEntity(
            seq = seq, entryId = UUID.randomUUID().toString(), type = payload.type.name,
            payloadJson = Payloads.canonicalBytes(payload).toString(Charsets.UTF_8), createdTsMs = System.currentTimeMillis(),
        ).also { dao.insert(it) }
    }

    suspend fun stamp(): Stamp = clock.now()
    suspend fun bySeq(seq: Long): LedgerEntity? = dao.bySeq(seq)
}
