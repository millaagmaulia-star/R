package com.purestream.studio.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioOutputSpec(
    val deviceName: String = "Internal Speaker",
    val deviceTypeLabel: String = "BUILT-IN",
    val sampleRateHz: Int = 96_000,
    val bitDepthLabel: String = "24-BIT",
    val isExternalDac: Boolean = false,
    val isBitPerfectActive: Boolean = false,
    val supportedSampleRates: List<Int> = listOf(48_000, 96_000, 192_000)
)

/**
 * Inspects connected audio output devices, prioritizes external USB DACs and wired headsets
 * over internal speakers, and configures 24-bit packed AudioMixerAttributes on Android 14+.
 */
class HighResOutputManager(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val mediaAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
        .build()

    private var selectedSampleRateHz: Int = 96_000
    private var lastConfiguredUsbKey: Pair<Int, Int>? = null
    private var lastConfiguredUsbDevice: AudioDeviceInfo? = null

    private val _outputSpec = MutableStateFlow(AudioOutputSpec())
    val outputSpec: StateFlow<AudioOutputSpec> = _outputSpec.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshOutputRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshOutputRoute()
        }
    }

    init {
        refreshOutputRoute()
        audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
    }

    fun setSampleRate(sampleRateHz: Int) {
        if (sampleRateHz !in SUPPORTED_RATES) return
        if (selectedSampleRateHz == sampleRateHz && _outputSpec.value.sampleRateHz == sampleRateHz) return
        selectedSampleRateHz = sampleRateHz
        refreshOutputRoute()
    }

    fun refreshOutputRoute() {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
        val preferredDevice = selectPreferredDevice(outputs)

        val deviceName = preferredDevice?.productName?.toString()?.takeIf { it.isNotBlank() }
            ?: defaultNameForType(preferredDevice?.type)
        val deviceTypeLabel = labelForType(preferredDevice?.type)
        val isExternalDac = preferredDevice?.type in USB_DAC_TYPES
        val isWired = preferredDevice?.type in WIRED_TYPES

        var bitPerfectActive = _outputSpec.value.isBitPerfectActive
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            preferredDevice != null &&
            isExternalDac
        ) {
            val configKey = preferredDevice.id to selectedSampleRateHz
            if (lastConfiguredUsbKey != configKey) {
                bitPerfectActive = configure24BitMixerAttributes(preferredDevice, selectedSampleRateHz)
                lastConfiguredUsbKey = configKey
                lastConfiguredUsbDevice = preferredDevice
            }
        } else {
            clearUsbMixerAttributesIfNeeded()
            bitPerfectActive = false
            lastConfiguredUsbKey = null
            lastConfiguredUsbDevice = null
        }

        val bitLabel = if (isExternalDac || isWired || Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            "24-BIT"
        } else {
            "24-BIT FLOAT"
        }

        _outputSpec.value = AudioOutputSpec(
            deviceName = deviceName,
            deviceTypeLabel = deviceTypeLabel,
            sampleRateHz = selectedSampleRateHz,
            bitDepthLabel = bitLabel,
            isExternalDac = isExternalDac,
            isBitPerfectActive = bitPerfectActive,
            supportedSampleRates = SUPPORTED_RATES
        )
    }

    private fun selectPreferredDevice(devices: List<AudioDeviceInfo>): AudioDeviceInfo? {
        return devices.firstOrNull { it.type in USB_DAC_TYPES }
            ?: devices.firstOrNull { it.type in WIRED_TYPES }
            ?: devices.firstOrNull { it.type in BLUETOOTH_TYPES }
            ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            ?: devices.firstOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun configure24BitMixerAttributes(
        device: AudioDeviceInfo,
        targetSampleRateHz: Int
    ): Boolean {
        if (device.type !in USB_DAC_TYPES) return false
        return try {
            val supported = audioManager.getSupportedMixerAttributes(device)
            if (supported.isEmpty()) return false

            val best24Bit = supported.firstOrNull { attrs ->
                attrs.format.encoding == AudioFormat.ENCODING_PCM_24BIT_PACKED &&
                    attrs.format.sampleRate == targetSampleRateHz
            } ?: supported.firstOrNull { attrs ->
                attrs.format.encoding == AudioFormat.ENCODING_PCM_24BIT_PACKED
            } ?: return false

            val applied = audioManager.setPreferredMixerAttributes(
                mediaAudioAttributes,
                device,
                best24Bit
            )
            applied && best24Bit.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
        } catch (_: Throwable) {
            false
        }
    }

    private fun clearUsbMixerAttributesIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val prevDevice = lastConfiguredUsbDevice ?: return
            try {
                audioManager.clearPreferredMixerAttributes(mediaAudioAttributes, prevDevice)
            } catch (_: Throwable) {
            }
        }
    }

    fun release() {
        clearUsbMixerAttributesIfNeeded()
        try {
            audioManager.unregisterAudioDeviceCallback(deviceCallback)
        } catch (_: Throwable) {
        }
    }

    private fun labelForType(type: Int?): String = when (type) {
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB DAC"
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "WIRED HI-FI"
        AudioDeviceInfo.TYPE_LINE_DIGITAL,
        AudioDeviceInfo.TYPE_HDMI -> "DIGITAL OUT"
        AudioDeviceInfo.TYPE_LINE_ANALOG -> "LINE OUT"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> "WIRELESS"
        else -> "INTERNAL"
    }

    private fun defaultNameForType(type: Int?): String = when (type) {
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_ACCESSORY -> "External USB Audio DAC"
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Studio Headphones"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET -> "Bluetooth Studio Monitor"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI Audio Output"
        else -> "Internal Stereo Speaker"
    }

    companion object {
        val SUPPORTED_RATES = listOf(48_000, 96_000, 192_000)

        private val USB_DAC_TYPES = setOf(
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY
        )

        private val WIRED_TYPES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_LINE_ANALOG,
            AudioDeviceInfo.TYPE_LINE_DIGITAL,
            AudioDeviceInfo.TYPE_HDMI
        )

        private val BLUETOOTH_TYPES = buildSet {
            add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(AudioDeviceInfo.TYPE_BLE_HEADSET)
                add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
            }
        }
    }
}
