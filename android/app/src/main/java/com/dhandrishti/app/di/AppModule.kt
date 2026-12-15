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
        Room.databaseBuilder(ctx, AppDatabase::class.java, AppDatabase.NAME).build()

    @Provides fun ledgerDao(db: AppDatabase) = db.ledgerDao()
    @Provides fun localNoteDao(db: AppDatabase) = db.localNoteDao()
    @Provides fun customerDao(db: AppDatabase) = db.customerDao()
    @Provides fun serialSeenDao(db: AppDatabase) = db.serialSeenDao()
    @Provides fun flagDao(db: AppDatabase) = db.flagDao()
    @Provides fun priceDao(db: AppDatabase) = db.priceDao()
    @Provides fun unmatchedDao(db: AppDatabase) = db.unmatchedDao()
}
