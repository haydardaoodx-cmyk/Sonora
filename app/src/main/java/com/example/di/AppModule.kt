package com.example.di

import android.content.Context
import com.example.core.audio.playback.SonoraPlayerController
import com.example.core.library.data.LibraryRepository
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.prefs.SettingsRepository
import com.example.core.library.scanner.MediaStoreScanner
import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SonoraDatabase =
        SonoraDatabase.build(context)

    @Provides
    @Singleton
    fun provideSettingsRepository(@ApplicationContext context: Context): SettingsRepository =
        SettingsRepository(context)

    @Provides
    @Singleton
    fun provideMediaStoreScanner(@ApplicationContext context: Context): MediaStoreScanner =
        MediaStoreScanner(context)

    @Provides
    @Singleton
    fun provideLibraryRepository(
        @ApplicationContext context: Context,
        database: SonoraDatabase,
        scanner: MediaStoreScanner,
        settingsRepository: SettingsRepository
    ): LibraryRepository = LibraryRepository(database, scanner, settingsRepository, context)

    @Provides
    @Singleton
    fun providePlayerController(
        @ApplicationContext context: Context,
        database: SonoraDatabase
    ): SonoraPlayerController = SonoraPlayerController(context, database)
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkerEntryPoint {
    fun libraryRepository(): LibraryRepository
    fun database(): SonoraDatabase
}
