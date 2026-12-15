package com.dhandrishti.app.data

import androidx.room.withTransaction
import com.dhandrishti.app.BuildConfig
import com.dhandrishti.app.data.db.AppDatabase
import com.dhandrishti.app.data.db.LedgerDao
import com.dhandrishti.app.data.db.LedgerEntity
import com.dhandrishti.app.security.KeystoreSigner
import com.dhandrishti.core.chain.ChainReport
import com.dhandrishti.core.chain.ChainRow
import com.dhandrishti.core.chain.ChainVerifier
import com.dhandrishti.core.chain.HashChain
import com.dhandrishti.core.crypto.B64u
import com.dhandrishti.core.ledger.LedgerView
import com.dhandrishti.core.ledger.SeqPayload
import com.dhandrishti.core.model.EntryType
import com.dhandrishti.core.model.KeyInitPayload
import com.dhandrishti.core.model.LedgerPayload
import com.dhandrishti.core.model.Payloads
import com.dhandrishti.core.model.SecurityLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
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
 * The only writer of the ledger (spec §6.2). Appends are serialised with a Mutex and run inside a
 * Room transaction: read head → build → hash → sign → insert.
 */
@Singleton
class LedgerRepository @Inject constructor(
    private val db: AppDatabase,
    private val dao: LedgerDao,
    private val signer: KeystoreSigner,
    private val settings: SettingsRepository,
    private val clock: ClockSource,
) {
    private val mutex = Mutex()
    private val _appended = MutableSharedFlow<LedgerEntry>(extraBufferCapacity = 16)

    /** Emits each entry right after it is committed. Plausibility and serial tracking listen here. */
    val appended: SharedFlow<LedgerEntry> = _appended

    val entries: Flow<List<LedgerEntry>> = dao.observeAll()
        .map { list -> list.map { LedgerEntry(it, Payloads.decode(it.payloadJson)) } }
        .flowOn(Dispatchers.Default)

    val zone: ZoneId get() = ZoneId.systemDefault()

    fun view(entries: List<LedgerEntry>): LedgerView =
        LedgerView(entries.mapNotNull { e -> e.payload?.let { SeqPayload(e.entity.seq, it) } }.sortedBy { it.seq }, zone)

    suspend fun snapshotRows(): List<SeqPayload> =
        dao.all().mapNotNull { e -> Payloads.decode(e.payloadJson)?.let { SeqPayload(e.seq, it) } }.sortedBy { it.seq }

    suspend fun snapshotView(): LedgerView = view(dao.all().map { LedgerEntry(it, Payloads.decode(it.payloadJson)) })

    /** Creates the device key and the KEY_INIT genesis entry (seq 0) if they do not exist yet. */
    suspend fun ensureGenesis(): SecurityLevel {
        val level = signer.ensureKey(settings.attestationChallenge())
        mutex.withLock {
            if (dao.head() == null) {
                val p = KeyInitPayload(EntryType.KEY_INIT, System.currentTimeMillis(), signer.fingerprint, level, BuildConfig.VERSION_NAME)
                appendLocked(p)
            }
        }
        return level
    }

    /** Appends a signed entry. Build the payload with [stamp] so tsMs/monoMs/bootId are consistent. */
    suspend fun append(payload: LedgerPayload): LedgerEntity {
        if (dao.head() == null) ensureGenesis()
        return mutex.withLock { appendLocked(payload) }
    }

    suspend fun stamp(): Stamp = clock.now()

    private suspend fun appendLocked(payload: LedgerPayload): LedgerEntity {
        val entity = db.withTransaction {
            val head = dao.head()
            val seq = (head?.seq ?: -1) + 1
            require((seq == 0L) == (payload.type == EntryType.KEY_INIT)) { "seq 0 must be KEY_INIT" }
            val built = HashChain.build(seq, head?.entryHashHex ?: HashChain.GENESIS_PREV_HEX, Payloads.canonicalBytes(payload))
            val sig = signer.sign(built.entryHash)
            LedgerEntity(
                seq = seq, entryId = UUID.randomUUID().toString(), type = payload.type.name,
                payloadJson = built.payloadJson, payloadHashHex = built.payloadHashHex, prevHashHex = built.prevHashHex,
                entryHashHex = built.entryHashHex, sigB64u = B64u.encode(sig), createdTsMs = System.currentTimeMillis(),
            ).also { dao.insert(it) }
        }
        _appended.tryEmit(LedgerEntry(entity, payload))
        return entity
    }

    suspend fun verify(): ChainReport {
        val rows = dao.all().map { ChainRow(it.seq, it.payloadJson, it.payloadHashHex, it.prevHashHex, it.entryHashHex, it.sigB64u) }
        if (!signer.hasKey()) return ChainReport(false, rows.size, rows.lastOrNull()?.entryHashHex)
        return ChainVerifier.verify(rows, signer.publicKeyRaw)
    }

    suspend fun head(): LedgerEntity? = dao.head()
    suspend fun bySeq(seq: Long): LedgerEntity? = dao.bySeq(seq)
}
