package com.purestream.studio.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.log10
import kotlin.math.sqrt

data class VuMeterLevels(
    val leftChannel: Float = 0f,
    val rightChannel: Float = 0f,
    val leftPeakDb: Float = -60f,
    val rightPeakDb: Float = -60f,
    val isCapturing: Boolean = false
)

/**
 * Captures real-time PCM waveform bytes from ExoPlayer's audioSessionId using Visualizer
 * and computes normalized stereo RMS levels (0.0f..1.0f) for the dual analog VU needles.
 */
class RealTimeAudioMeter(private val context: Context) {

    private var visualizer: Visualizer? = null
    private var attachedSessionId: Int = 0

    private val _levels = MutableStateFlow(VuMeterLevels())
    val levels: StateFlow<VuMeterLevels> = _levels.asStateFlow()

    private var smoothedLeft = 0f
    private var smoothedRight = 0f

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (!hasRecordAudioPermission()) {
            _levels.value = VuMeterLevels(isCapturing = false)
            return
        }
        if (attachedSessionId == audioSessionId && visualizer != null) {
            return
        }

        release()
        attachedSessionId = audioSessionId

        try {
            val rate = (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(10_000)
            val captureSizeRange = Visualizer.getCaptureSizeRange()
            val captureSize = captureSizeRange[1].coerceIn(256, 1024)

            visualizer = Visualizer(audioSessionId).apply {
                this.captureSize = captureSize
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            vis: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (waveform != null && waveform.isNotEmpty()) {
                                processWaveform(waveform)
                            }
                        }

                        override fun onFftDataCapture(
                            vis: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            // Waveform-only metering
                        }
                    },
                    rate,
                    true,
                    false
                )
                enabled = true
            }
            _levels.value = _levels.value.copy(isCapturing = true)
        } catch (_: Throwable) {
            release()
        }
    }

    private fun processWaveform(waveform: ByteArray) {
        var sumSqLeft = 0.0
        var sumSqRight = 0.0
        var countLeft = 0
        var countRight = 0

        for (i in waveform.indices) {
            // Android Visualizer waveform is unsigned 8-bit PCM centered at 128
            val centered = ((waveform[i].toInt() and 0xFF) - 128) / 128.0
            val sq = centered * centered
            if (i % 2 == 0) {
                sumSqLeft += sq
                countLeft++
            } else {
                sumSqRight += sq
                countRight++
            }
        }

        val rmsLeft = if (countLeft > 0) sqrt(sumSqLeft / countLeft).toFloat() else 0f
        val rmsRight = if (countRight > 0) sqrt(sumSqRight / countRight).toFloat() else 0f

        val dbLeft = if (rmsLeft > 1e-5f) (20f * log10(rmsLeft)).coerceIn(-60f, 0f) else -60f
        val dbRight = if (rmsRight > 1e-5f) (20f * log10(rmsRight)).coerceIn(-60f, 0f) else -60f

        // Map -48 dB .. 0 dB to 0.0f .. 1.0f with realistic analog ballistics
        val normLeft = ((dbLeft + 48f) / 48f).coerceIn(0f, 1f)
        val normRight = ((dbRight + 48f) / 48f).coerceIn(0f, 1f)

        smoothedLeft = if (normLeft > smoothedLeft) {
            smoothedLeft * 0.35f + normLeft * 0.65f
        } else {
            smoothedLeft * 0.78f + normLeft * 0.22f
        }

        smoothedRight = if (normRight > smoothedRight) {
            smoothedRight * 0.35f + normRight * 0.65f
        } else {
            smoothedRight * 0.78f + normRight * 0.22f
        }

        _levels.value = VuMeterLevels(
            leftChannel = smoothedLeft,
            rightChannel = smoothedRight,
            leftPeakDb = dbLeft,
            rightPeakDb = dbRight,
            isCapturing = true
        )
    }

    fun resetSilence() {
        smoothedLeft = 0f
        smoothedRight = 0f
        _levels.value = _levels.value.copy(
            leftChannel = 0f,
            rightChannel = 0f,
            leftPeakDb = -60f,
            rightPeakDb = -60f
        )
    }

    fun release() {
        try {
            visualizer?.enabled = false
            visualizer?.release()
        } catch (_: Throwable) {
        } finally {
            visualizer = null
            attachedSessionId = 0
            smoothedLeft = 0f
            smoothedRight = 0f
            _levels.value = VuMeterLevels(isCapturing = false)
        }
    }
}
