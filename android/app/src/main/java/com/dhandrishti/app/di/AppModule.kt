package com.dhandrishti.app.di

import android.content.Context
import androidx.room.Room
import com.dhandrishti.app.data.db.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun db(@ApplicationContext ctx: Context): AppDatabase =
        Room.databaseBuilder(ctx, AppDatabase::class.java, AppDatabase.NAME)
            // v1 → v2 removed the hash-chain columns; test data from v1 is not kept.
            .fallbackToDestructiveMigration(dropAllTables = true).build()

    @Provides fun ledgerDao(db: AppDatabase) = db.ledgerDao()
    @Provides fun localNoteDao(db: AppDatabase) = db.localNoteDao()
    @Provides fun customerDao(db: AppDatabase) = db.customerDao()
    @Provides fun priceDao(db: AppDatabase) = db.priceDao()
    @Provides fun unmatchedDao(db: AppDatabase) = db.unmatchedDao()
}
