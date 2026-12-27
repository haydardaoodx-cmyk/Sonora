package com.example.core.audio.codec

import android.os.Build

/**
 * Stage E: Honest runtime detection for Media3's optional FFmpeg NDK audio decoder
 * (`androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer`).
 *
 * When native FFmpeg libraries (`libffmpegJNI.so`) are compiled for arm64-v8a / armeabi-v7a
 * and bundled in the APK, Media3 can decode exotic formats beyond Android's platform codecs.
 * Until those native binaries are built into the project, this object accurately reports
 * which formats use Android/Media3 built-in decoders vs. which require the FFmpeg NDK extension.
 */
data class CodecSupportEntry(
    val extension: String,
    val label: String,
    val builtInSupported: Boolean,
    val requiresFfmpeg: Boolean
)

data class FfmpegRuntimeStatus(
    val isRendererPresent: Boolean,
    val isNativeLibraryLoaded: Boolean,
    val supportedAbis: List<String>,
    val targetFfmpegAbis: List<String> = listOf("arm64-v8a", "armeabi-v7a"),
    val detail: String
) {
    val isFullyActive: Boolean get() = isRendererPresent && isNativeLibraryLoaded
}

object FfmpegDecoderSupport {

    private const val FFMPEG_RENDERER_CLASS = "androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer"

    val formatMatrix: List<CodecSupportEntry> = listOf(
        CodecSupportEntry("mp3", "MP3", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("flac", "FLAC", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("wav", "WAV / PCM", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("m4a", "AAC / M4A", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("ogg", "Ogg Vorbis", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("opus", "Opus", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("amr", "AMR", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("alac", "ALAC", builtInSupported = false, requiresFfmpeg = true),
        CodecSupportEntry("wma", "WMA", builtInSupported = false, requiresFfmpeg = true),
        CodecSupportEntry("ape", "Monkey's Audio (APE)", builtInSupported = false, requiresFfmpeg = true),
        CodecSupportEntry("wv", "WavPack (WV)", builtInSupported = false, requiresFfmpeg = true),
        CodecSupportEntry("mpc", "Musepack (MPC)", builtInSupported = false, requiresFfmpeg = true),
        CodecSupportEntry("tta", "True Audio (TTA)", builtInSupported = false, requiresFfmpeg = true),
        CodecSupportEntry("ac3", "AC-3 / E-AC-3", builtInSupported = false, requiresFfmpeg = true)
    )

    fun detect(): FfmpegRuntimeStatus {
        val abis = runCatching { Build.SUPPORTED_ABIS?.toList().orEmpty() }.getOrDefault(emptyList())
        val rendererPresent = runCatching {
            Class.forName(FFMPEG_RENDERER_CLASS)
            true
        }.getOrDefault(false)

        val nativeLoaded = if (rendererPresent) {
            runCatching {
                System.loadLibrary("ffmpegJNI")
                true
            }.getOrDefault(false)
        } else false

        val detail = when {
            rendererPresent && nativeLoaded ->
                "Media3 FFmpeg NDK decoder active (${abis.joinToString()})."
            rendererPresent ->
                "FFmpeg renderer class present, but native libffmpegJNI.so is not loaded."
            else ->
                "Optional FFmpeg NDK extension not bundled in this build; using Android/Media3 built-in decoders."
        }

        return FfmpegRuntimeStatus(
            isRendererPresent = rendererPresent,
            isNativeLibraryLoaded = nativeLoaded,
            supportedAbis = abis,
            detail = detail
        )
    }

    fun isBuiltInFormat(extension: String): Boolean =
        formatMatrix.firstOrNull { it.extension.equals(extension, ignoreCase = true) }?.builtInSupported == true
}
