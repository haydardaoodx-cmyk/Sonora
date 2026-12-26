package com.example

import android.content.Context
import com.example.core.audio.AudioCapabilitiesDetector
import com.example.core.library.data.LibraryRepository
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.prefs.SettingsRepository
import com.example.core.library.scanner.MediaStoreScanner

/**
 * Manual dependency container for Sonora (clean constructor injection,
 * zero annotation-processor DI overhead, instant cold start).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: SonoraDatabase by lazy { SonoraDatabase.build(appContext) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
    val mediaStoreScanner: MediaStoreScanner by lazy { MediaStoreScanner(appContext) }
    val libraryRepository: LibraryRepository by lazy {
        LibraryRepository(
            database = database,
            scanner = mediaStoreScanner,
            settingsRepository = settingsRepository
        )
    }
    val audioCapabilitiesDetector: AudioCapabilitiesDetector by lazy {
        AudioCapabilitiesDetector(appContext)
    }
    val playerController: com.example.core.audio.playback.SonoraPlayerController by lazy {
        com.example.core.audio.playback.SonoraPlayerController(appContext, database)
    }
}
