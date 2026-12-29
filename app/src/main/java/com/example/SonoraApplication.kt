package com.example

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.crossfade
import com.example.core.crash.SonoraCrashHandler
import com.example.core.ui.SonoraArtFetcher
import com.example.core.ui.SonoraArtKeyer
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SonoraApplication : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        SonoraCrashHandler.install(this)
        super.onCreate()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(SonoraArtKeyer())
                add(SonoraArtFetcher.Factory(context))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("sonora_art_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .crossfade(false)
            .build()
    }
}
