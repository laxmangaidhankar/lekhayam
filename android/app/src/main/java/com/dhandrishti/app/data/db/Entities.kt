package com.dhandrishti.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One record-book row. Insert-only; corrections are new rows. */
@Entity(tableName = "ledger", indices = [Index(value = ["seq"], unique = true)])
data class LedgerEntity(
    @PrimaryKey val seq: Long,
    val entryId: String,
    val type: String,
    val payloadJson: String,
    val createdTsMs: Long,
)

/** Local-only notes. NOT signed, never exported. */
@Entity(tableName = "local_notes")
data class LocalNoteEntity(@PrimaryKey val entryId: String, val asrText: String?, val customerName: String?)

@Entity(tableName = "customers")
data class CustomerEntity(@PrimaryKey val id: String, val displayName: String, val createdTsMs: Long)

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
