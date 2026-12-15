package com.dhandrishti.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        LedgerEntity::class, LocalNoteEntity::class, CustomerEntity::class, PriceEntity::class, UnmatchedEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun ledgerDao(): LedgerDao
    abstract fun localNoteDao(): LocalNoteDao
    abstract fun customerDao(): CustomerDao
    abstract fun priceDao(): PriceDao
    abstract fun unmatchedDao(): UnmatchedDao

    companion object { const val NAME = "dhandrishti.db" }
}
