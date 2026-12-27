package com.example.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import androidx.compose.runtime.Immutable

@Immutable
data class UsbBitPerfectStatus(
    val apiSupported: Boolean,
    val dacConnected: Boolean,
    val dacName: String?,
    val mixerSupportsBitPerfect: Boolean,
    val requestedEnabled: Boolean,
    val confirmedActive: Boolean,
    val confirmedSampleRateHz: Int?,
    val confirmedEncodingLabel: String?,
    val explanation: String
)

/**
 * Honest Android 14+ (API 34) USB bit-perfect mixer manager using
 * [AudioManager.getSupportedMixerAttributes] and [AudioManager.setPreferredMixerAttributes]
 * with [AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT].
 * Never claims active unless the Android audio framework confirms the bit-perfect mixer.
 */
object UsbBitPerfectManager {

    fun queryAndApply(
        context: Context,
        requestEnable: Boolean,
        preferredSampleRateHz: Int? = null
    ): UsbBitPerfectStatus {
        val audioManager = context.getSystemService(AudioManager::class.java)
            ?: return UsbBitPerfectStatus(
                apiSupported = false,
                dacConnected = false,
                dacName = null,
                mixerSupportsBitPerfect = false,
                requestedEnabled = requestEnable,
                confirmedActive = false,
                confirmedSampleRateHz = null,
                confirmedEncodingLabel = null,
                explanation = "AudioManager unavailable on this device."
            )

        val usbDevice = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull {
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return UsbBitPerfectStatus(
                apiSupported = false,
                dacConnected = usbDevice != null,
                dacName = usbDevice?.productName?.toString(),
                mixerSupportsBitPerfect = false,
                requestedEnabled = requestEnable,
                confirmedActive = false,
                confirmedSampleRateHz = null,
                confirmedEncodingLabel = null,
                explanation = "Android 14 (API 34) or newer is required for OS USB bit-perfect audio mixer control. Current device is API ${Build.VERSION.SDK_INT}."
            )
        }

        if (usbDevice == null) {
            return UsbBitPerfectStatus(
                apiSupported = true,
                dacConnected = false,
                dacName = null,
                mixerSupportsBitPerfect = false,
                requestedEnabled = requestEnable,
                confirmedActive = false,
                confirmedSampleRateHz = null,
                confirmedEncodingLabel = null,
                explanation = "No USB DAC or USB headset is currently connected."
            )
        }

        val dacName = usbDevice.productName?.toString().orEmpty().ifBlank { "USB Audio Device" }
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val supportedMixers = runCatching {
            audioManager.getSupportedMixerAttributes(usbDevice)
        }.getOrDefault(emptyList())

        val bitPerfectCandidates = supportedMixers.filter {
            it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
        }

        if (bitPerfectCandidates.isEmpty()) {
            return UsbBitPerfectStatus(
                apiSupported = true,
                dacConnected = true,
                dacName = dacName,
                mixerSupportsBitPerfect = false,
                requestedEnabled = requestEnable,
                confirmedActive = false,
                confirmedSampleRateHz = null,
                confirmedEncodingLabel = null,
                explanation = "$dacName is connected, but this Android build or DAC driver does not advertise a bit-perfect mixer attribute."
            )
        }

        if (!requestEnable) {
            runCatching { audioManager.clearPreferredMixerAttributes(attrs, usbDevice) }
            return UsbBitPerfectStatus(
                apiSupported = true,
                dacConnected = true,
                dacName = dacName,
                mixerSupportsBitPerfect = true,
                requestedEnabled = false,
                confirmedActive = false,
                confirmedSampleRateHz = null,
                confirmedEncodingLabel = null,
                explanation = "Ready for bit-perfect playback on $dacName."
            )
        }

        val chosen = preferredSampleRateHz?.let { rate ->
            bitPerfectCandidates.firstOrNull { it.format.sampleRate == rate }
        } ?: bitPerfectCandidates.maxByOrNull { it.format.sampleRate }
            ?: bitPerfectCandidates.first()

        val applied = runCatching {
            audioManager.setPreferredMixerAttributes(attrs, usbDevice, chosen)
        }.getOrDefault(false)

        val confirmed = if (applied) {
            runCatching {
                audioManager.getPreferredMixerAttributes(attrs, usbDevice)
                    ?.takeIf { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
            }.getOrNull()
        } else {
            null
        }

        return if (confirmed != null) {
            val rate = confirmed.format.sampleRate
            val enc = encodingLabel(confirmed.format.encoding)
            UsbBitPerfectStatus(
                apiSupported = true,
                dacConnected = true,
                dacName = dacName,
                mixerSupportsBitPerfect = true,
                requestedEnabled = true,
                confirmedActive = true,
                confirmedSampleRateHz = rate,
                confirmedEncodingLabel = enc,
                explanation = "Confirmed bit-perfect output on $dacName (${rate / 1000.0} kHz · $enc). EQ, ReplayGain, crossfade, and software volume are bypassed."
            )
        } else {
            UsbBitPerfectStatus(
                apiSupported = true,
                dacConnected = true,
                dacName = dacName,
                mixerSupportsBitPerfect = true,
                requestedEnabled = true,
                confirmedActive = false,
                confirmedSampleRateHz = null,
                confirmedEncodingLabel = null,
                explanation = "Android declined the bit-perfect mixer request for $dacName. Standard audio path remains active."
            )
        }
    }

    private fun encodingLabel(encoding: Int): String = when (encoding) {
        AudioFormat.ENCODING_PCM_16BIT -> "16-bit PCM"
        AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24-bit PCM"
        AudioFormat.ENCODING_PCM_32BIT -> "32-bit PCM"
        AudioFormat.ENCODING_PCM_FLOAT -> "32-bit Float"
        else -> "PCM"
    }
}
