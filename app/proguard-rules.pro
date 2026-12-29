# Sonora R8 / ProGuard Keep Rules for Play Release

# Preserve line numbers for local crash handler stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Hilt & Dagger
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
-dontwarn dagger.hilt.**
-dontwarn javax.inject.**

# Room entities, DAOs & generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.core.library.data.db.** { *; }
-dontwarn androidx.room.paging.**

# Media3 / ExoPlayer / MediaSession
-keep class androidx.media3.** { *; }
-keep interface androidx.media3.** { *; }
-keep class com.example.core.audio.playback.SonoraPlaybackService { *; }
-keep class com.example.core.audio.dsp.** { *; }
-dontwarn androidx.media3.exoplayer.dash.**
-dontwarn androidx.media3.exoplayer.hls.**
-dontwarn androidx.media3.exoplayer.smoothstreaming.**
-dontwarn androidx.media3.exoplayer.rtsp.**
-dontwarn androidx.media3.decoder.**

# Widgets, Receivers, TileService, Workers
-keep class com.example.core.companion.SonoraWidgetProvider { *; }
-keep class com.example.core.companion.SonoraTileService { *; }
-keep class com.example.core.companion.AutomationReceiver { *; }
-keep class com.example.core.companion.AlarmReceiver { *; }
-keep class com.example.core.library.scanner.LibraryScanWorker { *; }
-keep class com.example.core.library.scanner.ArtworkCacheWorker { *; }
-keep class com.example.core.library.data.db.TrackArtCacheEntity { *; }

# DataStore & Coroutines
-keep class androidx.datastore.** { *; }
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# Coil 3
-keep class coil3.** { *; }
-dontwarn coil3.**

# Haze, Backdrop, Cloudy, TagLib, MaterialKolor & Reorderable
-keep class dev.chrisbanes.haze.** { *; }
-dontwarn dev.chrisbanes.haze.**
-keep class com.kyant.backdrop.** { *; }
-dontwarn com.kyant.backdrop.**
-keep class com.skydoves.cloudy.** { *; }
-dontwarn com.skydoves.cloudy.**
-keep class com.kyant.taglib.** { *; }
-dontwarn com.kyant.taglib.**
-keep class com.materialkolor.** { *; }
-dontwarn com.materialkolor.**
-keep class sh.calvin.reorderable.** { *; }
-dontwarn sh.calvin.reorderable.**

# JSON / Org JSON & Palette
-dontwarn org.json.**
-keep class androidx.palette.** { *; }
-keep class androidx.graphics.shapes.** { *; }

# Preserve enum values used by DataStore persistence
-keepclassmembers enum com.example.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
