package com.vault.passmanager.di

import android.content.Context
import androidx.room.Room
import com.vault.passmanager.data.local.EntryDao
import com.vault.passmanager.data.local.VaultDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VaultDatabase {
        return Room.databaseBuilder(
            context,
            VaultDatabase::class.java,
            "vault_cache.db",
        ).build()
    }

    @Provides
    fun provideEntryDao(db: VaultDatabase): EntryDao = db.entryDao()
}
