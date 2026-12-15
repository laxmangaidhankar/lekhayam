package com.dhandrishti.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One signed, hash-chained ledger row. Insert-only (spec §5.3). */
@Entity(tableName = "ledger", indices = [Index(value = ["seq"], unique = true)])
data class LedgerEntity(
    @PrimaryKey val seq: Long,
    val entryId: String,
    val type: String,
    /** Canonical JSON: the exact UTF-8 bytes that were hashed. */
    val payloadJson: String,
    val payloadHashHex: String,
    val prevHashHex: String,
    val entryHashHex: String,
    /** P1363 r||s signature, base64url. */
    val sigB64u: String,
    val createdTsMs: Long,
)

/** Local-only notes. NOT signed, never exported. */
@Entity(tableName = "local_notes")
data class LocalNoteEntity(@PrimaryKey val entryId: String, val asrText: String?, val customerName: String?)

@Entity(tableName = "customers")
data class CustomerEntity(@PrimaryKey val id: String, val displayName: String, val createdTsMs: Long)

@Entity(tableName = "serial_seen")
data class SerialSeenEntity(@PrimaryKey val serialHash: String, val firstSeq: Long, val lastTsMs: Long, val count: Int)

@Entity(tableName = "flags")
data class FlagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seq: Long?,
    val code: String,
    val severity: Int,
    val detail: String,
    val tsMs: Long,
)

@Entity(tableName = "price_list")
data class PriceEntity(@PrimaryKey val itemCode: String, val nameMr: String, val nameHi: String, val ratePaisePerKg: Long)

@Entity(tableName = "unmatched")
data class UnmatchedEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tsMs: Long,
    val signalsJson: String,
    val reason: String,
    val resolved: Boolean = false,
)
