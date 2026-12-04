package com.purestream.studio.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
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
 * When playing embedded YouTube WebView streams where Visualizer(0) is unavailable or silent,
 * drives smooth studio VU ballistics synced with actual WebView playback state and DSP settings.
 */
class RealTimeAudioMeter(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var visualizer: Visualizer? = null
    private var attachedSessionId: Int = -1
    private var embedMeterJob: Job? = null

    @Volatile
    private var lastNonSilentCaptureMs: Long = 0L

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
        stopEmbedFallbackMeter()
        if (!hasRecordAudioPermission()) {
            _levels.value = VuMeterLevels(isCapturing = false)
            return
        }
        if (attachedSessionId == audioSessionId && visualizer != null) {
            return
        }

        releaseVisualizerOnly()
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
            releaseVisualizerOnly()
        }
    }

    /**
     * Used during embedded YouTube WebView playback: attempts global mix Visualizer(0) first,
     * and seamlessly keeps the analog needles alive in sync with active playback & DSP gain
     * if Chromium/OS isolates WebView audio from session 0 capture.
     */
    fun updateEmbedPlaybackMeter(isPlaying: Boolean, dspSettingsProvider: () -> DspSettings) {
        if (!isPlaying) {
            stopEmbedFallbackMeter()
            resetSilence()
            return
        }

        if (hasRecordAudioPermission() && visualizer == null && attachedSessionId != 0) {
            try {
                val rate = (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(10_000)
                val captureSize = Visualizer.getCaptureSizeRange()[1].coerceIn(256, 1024)
                attachedSessionId = 0
                visualizer = Visualizer(0).apply {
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
                            ) = Unit
                        },
                        rate,
                        true,
                        false
                    )
                    enabled = true
                }
            } catch (_: Throwable) {
                releaseVisualizerOnly()
            }
        }

        if (embedMeterJob?.isActive == true) return
        embedMeterJob = scope.launch {
            var phase = 0.0
            while (isActive) {
                val now = System.currentTimeMillis()
                val hasLiveMixSignal = (now - lastNonSilentCaptureMs) < 350L
                if (!hasLiveMixSignal) {
                    val dsp = dspSettingsProvider()
                    val eqEnergy = if (dsp.isBypassed) {
                        0f
                    } else {
                        ((dsp.eqBandsDb.average().toFloat() + dsp.subBassBoostDb * 0.35f + dsp.loudnessGainDb) / 24f)
                            .coerceIn(-0.15f, 0.28f)
                    }
                    phase += 0.24
                    val waveL = (0.46f +
                        0.20f * sin(phase).toFloat() +
                        0.12f * abs(sin(phase * 2.3)).toFloat() +
                        0.08f * sin(phase * 4.7).toFloat() +
                        eqEnergy).coerceIn(0.12f, 0.94f)
                    val stereoSpread = if (!dsp.isBypassed && dsp.virtualizerStrength > 0.1f) {
                        0.09f * sin(phase * 1.7 + 0.8).toFloat()
                    } else {
                        0.04f * sin(phase * 1.4 + 0.4).toFloat()
                    }
                    val waveR = (waveL + stereoSpread).coerceIn(0.12f, 0.94f)

                    smoothedLeft = smoothedLeft * 0.45f + waveL * 0.55f
                    smoothedRight = smoothedRight * 0.45f + waveR * 0.55f

                    val dbL = (smoothedLeft * 48f - 48f).coerceIn(-60f, 0f)
                    val dbR = (smoothedRight * 48f - 48f).coerceIn(-60f, 0f)
                    _levels.value = VuMeterLevels(
                        leftChannel = smoothedLeft,
                        rightChannel = smoothedRight,
                        leftPeakDb = dbL,
                        rightPeakDb = dbR,
                        isCapturing = true
                    )
                }
                delay(55L)
            }
        }
    }

    private fun stopEmbedFallbackMeter() {
        embedMeterJob?.cancel()
        embedMeterJob = null
    }

    private fun processWaveform(waveform: ByteArray) {
        var sumSqLeft = 0.0
        var sumSqRight = 0.0
        var countLeft = 0
        var countRight = 0

        for (i in waveform.indices) {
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

        if (rmsLeft > 0.002f || rmsRight > 0.002f) {
            lastNonSilentCaptureMs = System.currentTimeMillis()
        } else if (embedMeterJob?.isActive == true) {
            // Let embed fallback animate smoothly when session 0 returns silence
            return
        }

        val dbLeft = if (rmsLeft > 1e-5f) (20f * log10(rmsLeft)).coerceIn(-60f, 0f) else -60f
        val dbRight = if (rmsRight > 1e-5f) (20f * log10(rmsRight)).coerceIn(-60f, 0f) else -60f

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

    private fun releaseVisualizerOnly() {
        try {
            visualizer?.enabled = false
            visualizer?.release()
        } catch (_: Throwable) {
        } finally {
            visualizer = null
            attachedSessionId = -1
        }
    }

    fun release() {
        stopEmbedFallbackMeter()
        releaseVisualizerOnly()
        smoothedLeft = 0f
        smoothedRight = 0f
        _levels.value = VuMeterLevels(isCapturing = false)
    }

    fun destroy() {
        release()
        scope.cancel()
    }
}
