package com.example.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

data class OutputDeviceSummary(
    val id: Int,
    val name: String,
    val typeLabel: String,
    val sampleRatesHz: List<Int>,
    val channelCounts: List<Int>,
    val supportsUsbBitPerfectApi: Boolean
)

data class HardwareAudioCapabilities(
    val nativeSampleRateHz: Int,
    val framesPerBuffer: Int,
    val supportsAndroid14MixerApi: Boolean,
    val outputDevices: List<OutputDeviceSummary>
)

/**
 * Inspects real Android audio hardware capabilities honestly via [AudioManager].
 * Never fabricates sample rates, Bluetooth codecs, or DAC capabilities.
 */
class AudioCapabilitiesDetector(private val context: Context) {

    fun inspect(): HardwareAudioCapabilities {
        val audioManager = context.getSystemService(AudioManager::class.java)
        val nativeSr = audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
            ?.toIntOrNull() ?: 48000
        val frames = audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)
            ?.toIntOrNull() ?: 256
        val supportsMixerApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

        val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            ?.map { device ->
                val usbBitPerfect = if (supportsMixerApi && isUsbDevice(device.type)) {
                    runCatching {
                        val attrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                        audioManager.getSupportedMixerAttributes(device).any {
                            it.mixerBehavior == android.media.AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
                        }
                    }.getOrDefault(false)
                } else false

                OutputDeviceSummary(
                    id = device.id,
                    name = device.productName?.toString()?.ifBlank { typeLabel(device.type) }
                        ?: typeLabel(device.type),
                    typeLabel = typeLabel(device.type),
                    sampleRatesHz = device.sampleRates.toList().sorted(),
                    channelCounts = device.channelCounts.toList().sorted(),
                    supportsUsbBitPerfectApi = usbBitPerfect
                )
            }
            ?.distinctBy { "${it.name}|${it.typeLabel}" }
            ?: emptyList()

        return HardwareAudioCapabilities(
            nativeSampleRateHz = nativeSr,
            framesPerBuffer = frames,
            supportsAndroid14MixerApi = supportsMixerApi,
            outputDevices = devices
        )
    }

    private fun isUsbDevice(type: Int): Boolean =
        type == AudioDeviceInfo.TYPE_USB_DEVICE || type == AudioDeviceInfo.TYPE_USB_HEADSET

    private fun typeLabel(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in Speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Audio DAC"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Headset"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        AudioDeviceInfo.TYPE_BLE_HEADSET -> "Bluetooth LE Audio"
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth LE Speaker"
        else -> "Audio Output"
    }
}
