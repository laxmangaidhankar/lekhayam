package com.dhandrishti.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Append-only ledger access. There is deliberately NO update or delete here:
 * corrections are new CORRECTION entries (spec §5.3). Only the debug tamper
 * simulator touches rows, via raw SQL in TamperSimulator.
 */
@Dao
interface LedgerDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: LedgerEntity)

    @Query("SELECT * FROM ledger ORDER BY seq DESC LIMIT 1")
    suspend fun head(): LedgerEntity?

    @Query("SELECT * FROM ledger ORDER BY seq ASC")
    suspend fun all(): List<LedgerEntity>

    @Query("SELECT * FROM ledger ORDER BY seq DESC")
    fun observeAll(): Flow<List<LedgerEntity>>

    @Query("SELECT * FROM ledger WHERE seq = :seq")
    suspend fun bySeq(seq: Long): LedgerEntity?

    @Query("SELECT * FROM ledger WHERE entryId = :id")
    suspend fun byEntryId(id: String): LedgerEntity?

    @Query("SELECT COUNT(*) FROM ledger")
    fun observeCount(): Flow<Int>
}

@Dao
interface LocalNoteDao {
    @Upsert suspend fun upsert(note: LocalNoteEntity)
    @Query("SELECT * FROM local_notes WHERE entryId = :id") suspend fun get(id: String): LocalNoteEntity?
    @Query("SELECT * FROM local_notes") fun observeAll(): Flow<List<LocalNoteEntity>>
}

@Dao
interface CustomerDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(c: CustomerEntity)
    @Query("SELECT * FROM customers ORDER BY displayName") suspend fun all(): List<CustomerEntity>
    @Query("SELECT * FROM customers ORDER BY displayName") fun observeAll(): Flow<List<CustomerEntity>>
    @Query("SELECT * FROM customers WHERE id = :id") suspend fun get(id: String): CustomerEntity?
}

@Dao
interface SerialSeenDao {
    @Query("SELECT * FROM serial_seen WHERE serialHash = :h") suspend fun get(h: String): SerialSeenEntity?
    @Upsert suspend fun upsert(e: SerialSeenEntity)
    @Query("SELECT * FROM serial_seen") suspend fun all(): List<SerialSeenEntity>
}

@Dao
interface FlagDao {
    @Insert suspend fun insert(f: FlagEntity)
    @Query("DELETE FROM flags") suspend fun clear()
    @Query("SELECT * FROM flags ORDER BY tsMs DESC") fun observeAll(): Flow<List<FlagEntity>>
    @Query("SELECT * FROM flags ORDER BY tsMs DESC") suspend fun all(): List<FlagEntity>
}

@Dao
interface PriceDao {
    @Upsert suspend fun upsert(p: PriceEntity)
    @Query("SELECT * FROM price_list ORDER BY itemCode") suspend fun all(): List<PriceEntity>
    @Query("SELECT * FROM price_list ORDER BY itemCode") fun observeAll(): Flow<List<PriceEntity>>
}

@Dao
interface UnmatchedDao {
    @Insert suspend fun insert(u: UnmatchedEntity): Long
    @Query("UPDATE unmatched SET resolved = 1 WHERE id = :id") suspend fun markResolved(id: Long)
    @Query("SELECT * FROM unmatched WHERE resolved = 0 ORDER BY tsMs DESC") fun observeOpen(): Flow<List<UnmatchedEntity>>
}
