package com.purestream.studio.audio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max
import kotlin.math.roundToInt

data class DspSettings(
    val isBypassed: Boolean = false,
    val eqBandsDb: List<Float> = List(10) { 0f },
    val subBassBoostDb: Float = 0f,       // 0f .. 12f dB
    val virtualizerStrength: Float = 0f,  // 0f .. 1f (0% .. 100%)
    val noiseGateDb: Float = -65f,        // -80f .. -20f dB
    val loudnessGainDb: Float = 0f        // 0f .. 6f dB
)

data class PlaybackTelemetry(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val audioCodecLabel: String = "PCM 24-BIT",
    val streamSampleRateHz: Int = 48_000,
    val channelCount: Int = 2,
    val bitrateKbps: Int = 0,
    val preAmpCompensationDb: Float = 0f,
    val errorMessage: String? = null
)

/**
 * PureStream Studio's core video-streaming & 24-bit Audio DSP Engine.
 * Uses ExoPlayer with HiResAudioRenderersFactory, highest-quality audio track selection,
 * and a multi-stage DynamicsProcessing / LoudnessEnhancer / Virtualizer DSP rack.
 */
@OptIn(UnstableApi::class)
class CleanVideoAudioEngine(private val context: Context) {

    val outputManager = HighResOutputManager(context)
    val audioMeter = RealTimeAudioMeter(context)

    private val httpDataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent("PureStreamStudio/1.0 (Android; Media3)")
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(20_000)

    private val trackSelector = DefaultTrackSelector(context).apply {
        parameters = buildUponParameters()
            .setMaxAudioBitrate(Int.MAX_VALUE)
            .setMaxAudioChannelCount(Int.MAX_VALUE)
            .setExceedAudioConstraintsIfNecessary(true)
            .setAllowAudioMixedMimeTypeAdaptiveness(true)
            .setAllowAudioMixedSampleRateAdaptiveness(true)
            .build()
    }

    val player: ExoPlayer = ExoPlayer.Builder(context, HiResAudioRenderersFactory(context))
        .setMediaSourceFactory(DefaultMediaSourceFactory(httpDataSourceFactory))
        .setTrackSelector(trackSelector)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _dspSettings = MutableStateFlow(DspSettings())
    val dspSettings: StateFlow<DspSettings> = _dspSettings.asStateFlow()

    private val _telemetry = MutableStateFlow(PlaybackTelemetry())
    val telemetry: StateFlow<PlaybackTelemetry> = _telemetry.asStateFlow()

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var virtualizer: Virtualizer? = null

    // Legacy fallback effects for Android API < 28
    private var legacyEqualizer: Equalizer? = null
    private var legacyBassBoost: BassBoost? = null

    private var currentAudioSessionId: Int = 0

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
                currentAudioSessionId = audioSessionId
                attachDspEffects(audioSessionId)
                audioMeter.attachToSession(audioSessionId)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _telemetry.value = _telemetry.value.copy(isPlaying = isPlaying)
            if (!isPlaying) {
                audioMeter.resetSilence()
            } else if (currentAudioSessionId > 0) {
                audioMeter.attachToSession(currentAudioSessionId)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _telemetry.value = _telemetry.value.copy(isBuffering = buffering)
            if (playbackState == Player.STATE_READY) {
                _telemetry.value = _telemetry.value.copy(errorMessage = null)
                val sessionId = player.audioSessionId
                if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId > 0 && sessionId != currentAudioSessionId) {
                    currentAudioSessionId = sessionId
                    attachDspEffects(sessionId)
                    audioMeter.attachToSession(sessionId)
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            updateAudioTrackTelemetry(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            _telemetry.value = _telemetry.value.copy(
                isBuffering = false,
                errorMessage = error.localizedMessage ?: "Stream playback error"
            )
        }
    }

    init {
        player.addListener(playerListener)
        val initialSession = player.audioSessionId
        if (initialSession != C.AUDIO_SESSION_ID_UNSET && initialSession > 0) {
            currentAudioSessionId = initialSession
            attachDspEffects(initialSession)
        }
    }

    fun playStream(streamUrl: String, audioStreamUrl: String? = null) {
        _telemetry.value = _telemetry.value.copy(errorMessage = null, isBuffering = true)
        val mediaSourceFactory = DefaultMediaSourceFactory(httpDataSourceFactory)

        fun buildMediaItem(url: String): MediaItem {
            val builder = MediaItem.Builder().setUri(url)
            if (url.contains(".m3u8", ignoreCase = true)) {
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            return builder.build()
        }

        val videoItem = buildMediaItem(streamUrl)
        if (!audioStreamUrl.isNullOrBlank()) {
            val videoSource = mediaSourceFactory.createMediaSource(videoItem)
            val audioSource = mediaSourceFactory.createMediaSource(buildMediaItem(audioStreamUrl))
            player.setMediaSource(MergingMediaSource(true, videoSource, audioSource))
        } else {
            player.setMediaItem(videoItem)
        }
        player.prepare()
        player.playWhenReady = true
    }

    fun enterYouTubeEmbedMode() {
        player.pause()
        player.clearMediaItems()
        _telemetry.value = PlaybackTelemetry(
            isPlaying = false,
            isBuffering = true,
            audioCodecLabel = "YT HI-FI",
            streamSampleRateHz = 48_000,
            channelCount = 2,
            bitrateKbps = 256,
            preAmpCompensationDb = _telemetry.value.preAmpCompensationDb,
            errorMessage = null
        )
        audioMeter.resetSilence()
    }

    fun setYouTubeEmbedPlaybackState(
        isPlaying: Boolean,
        isBuffering: Boolean,
        errorMessage: String? = null
    ) {
        _telemetry.value = _telemetry.value.copy(
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            audioCodecLabel = "YT HI-FI",
            streamSampleRateHz = 48_000,
            channelCount = 2,
            bitrateKbps = 256,
            errorMessage = errorMessage
        )
        audioMeter.updateEmbedPlaybackMeter(isPlaying = isPlaying) {
            _dspSettings.value
        }
    }

    fun applyDspSettings(settings: DspSettings) {
        val normalizedBands = if (settings.eqBandsDb.size == 10) {
            settings.eqBandsDb.map { it.coerceIn(-12f, 12f) }
        } else {
            List(10) { idx -> settings.eqBandsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f) }
        }
        val clean = settings.copy(
            eqBandsDb = normalizedBands,
            subBassBoostDb = settings.subBassBoostDb.coerceIn(0f, 12f),
            virtualizerStrength = settings.virtualizerStrength.coerceIn(0f, 1f),
            noiseGateDb = settings.noiseGateDb.coerceIn(-80f, -20f),
            loudnessGainDb = settings.loudnessGainDb.coerceIn(0f, 6f)
        )
        _dspSettings.value = clean
        pushDspParametersToEffects(clean)
    }

    fun setSampleRate(sampleRateHz: Int) {
        outputManager.setSampleRate(sampleRateHz)
    }

    fun refreshMeterPermission() {
        if (currentAudioSessionId > 0) {
            audioMeter.attachToSession(currentAudioSessionId)
        } else if (_telemetry.value.audioCodecLabel == "YT HI-FI" && _telemetry.value.isPlaying) {
            audioMeter.updateEmbedPlaybackMeter(isPlaying = true) { _dspSettings.value }
        }
    }

    private fun attachDspEffects(sessionId: Int) {
        releaseEffects()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            attachDynamicsProcessing(sessionId)
        } else {
            attachLegacyEffects(sessionId)
        }

        try {
            loudnessEnhancer = LoudnessEnhancer(sessionId)
        } catch (_: Throwable) {
            loudnessEnhancer = null
        }

        try {
            virtualizer = Virtualizer(0, sessionId)
        } catch (_: Throwable) {
            virtualizer = null
        }

        pushDspParametersToEffects(_dspSettings.value)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun attachDynamicsProcessing(sessionId: Int) {
        try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true,
                EQ_BAND_FREQUENCIES.size,
                true,
                MBC_CROSSOVER_FREQUENCIES.size,
                true,
                EQ_BAND_FREQUENCIES.size,
                true
            ).build()

            dynamicsProcessing = DynamicsProcessing(0, sessionId, config)
        } catch (_: Throwable) {
            dynamicsProcessing = null
        }
    }

    private fun attachLegacyEffects(sessionId: Int) {
        try {
            legacyEqualizer = Equalizer(0, sessionId)
        } catch (_: Throwable) {
            legacyEqualizer = null
        }
        try {
            legacyBassBoost = BassBoost(0, sessionId)
        } catch (_: Throwable) {
            legacyBassBoost = null
        }
    }

    private fun pushDspParametersToEffects(settings: DspSettings) {
        val active = !settings.isBypassed

        // Compute effective 10-band gains including analog Sub-Bass Boost on 31Hz and 62Hz
        val effectiveBands = settings.eqBandsDb.mapIndexed { index, gain ->
            val subBoostContribution = when (index) {
                0 -> settings.subBassBoostDb * 0.90f
                1 -> settings.subBassBoostDb * 0.55f
                2 -> settings.subBassBoostDb * 0.20f
                else -> 0f
            }
            (gain + subBoostContribution).coerceIn(-12f, 15f)
        }

        // Automatic negative InputGain (Pre-Amp) compensation proportional to highest boosted band
        val maxPositiveBoost = effectiveBands.maxOrNull()?.let { max(0f, it) } ?: 0f
        val preAmpGainDb = if (active) -maxPositiveBoost else 0f
        _telemetry.value = _telemetry.value.copy(preAmpCompensationDb = preAmpGainDb)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                try {
                    dp.enabled = active
                    if (active) {
                        dp.setInputGainAllChannelsTo(preAmpGainDb)

                        // Split gain precision cleanly across Pre-EQ and Post-EQ
                        EQ_BAND_FREQUENCIES.forEachIndexed { index, freq ->
                            val bandGain = effectiveBands[index]
                            val preGain = bandGain * 0.6f
                            val postGain = bandGain * 0.4f
                            dp.setPreEqBandAllChannelsTo(
                                index,
                                DynamicsProcessing.EqBand(true, freq, preGain)
                            )
                            dp.setPostEqBandAllChannelsTo(
                                index,
                                DynamicsProcessing.EqBand(true, freq, postGain)
                            )
                        }

                        // Multi-Band Compressor with Noise Gate & Expander to remove background hiss
                        val expanderRatio = if (settings.noiseGateDb > -78f) 2.2f else 1.1f
                        MBC_CROSSOVER_FREQUENCIES.forEachIndexed { index, cutoff ->
                            val mbcBand = DynamicsProcessing.MbcBand(
                                true,
                                cutoff,
                                5.0f,                  // attackTime ms
                                80.0f,                 // releaseTime ms
                                2.2f,                  // compressor ratio
                                -16.0f,                // compressor threshold dB
                                6.0f,                  // kneeWidth dB
                                settings.noiseGateDb,  // configurable noise gate (-80..-20 dB)
                                expanderRatio,         // expander ratio
                                0.0f,                  // preGain dB
                                0.0f                   // postGain dB
                            )
                            dp.setMbcBandAllChannelsTo(index, mbcBand)
                        }

                        // Master Brickwall Limiter (threshold = -1.0f dB, ratio = 12f, attackTime = 1f ms)
                        val brickwallLimiter = DynamicsProcessing.Limiter(
                            true,
                            true,
                            0,
                            1.0f,   // attackTime ms
                            60.0f,  // releaseTime ms
                            12.0f,  // ratio
                            -1.0f,  // threshold dB
                            0.0f    // postGain dB
                        )
                        dp.setLimiterAllChannelsTo(brickwallLimiter)
                    }
                } catch (_: Throwable) {
                }
            }
        } else {
            legacyEqualizer?.let { eq ->
                try {
                    eq.enabled = active
                    if (active) {
                        val range = eq.bandLevelRange
                        val minLevel = range[0].toFloat()
                        val maxLevel = range[1].toFloat()
                        val numBands = eq.numberOfBands.toInt()
                        for (b in 0 until numBands) {
                            val centerHz = eq.getCenterFreq(b.toShort()) / 1000f
                            val nearestIdx = EQ_BAND_FREQUENCIES.indices.minByOrNull { idx ->
                                kotlin.math.abs(EQ_BAND_FREQUENCIES[idx] - centerHz)
                            } ?: 0
                            val targetMb = (effectiveBands[nearestIdx] * 100f)
                                .coerceIn(minLevel, maxLevel)
                                .roundToInt()
                                .toShort()
                            eq.setBandLevel(b.toShort(), targetMb)
                        }
                    }
                } catch (_: Throwable) {
                }
            }
            legacyBassBoost?.let { bb ->
                try {
                    bb.enabled = active && settings.subBassBoostDb > 0.1f
                    if (bb.strengthSupported) {
                        val strength = ((settings.subBassBoostDb / 12f) * 1000f)
                            .roundToInt()
                            .coerceIn(0, 1000)
                            .toShort()
                        bb.setStrength(strength)
                    }
                } catch (_: Throwable) {
                }
            }
        }

        loudnessEnhancer?.let { le ->
            try {
                le.enabled = active && settings.loudnessGainDb > 0.05f
                if (active) {
                    // LoudnessEnhancer expects millibels (1 dB = 100 mB)
                    le.setTargetGain((settings.loudnessGainDb * 100f).roundToInt().coerceIn(0, 600))
                }
            } catch (_: Throwable) {
            }
        }

        virtualizer?.let { virt ->
            try {
                virt.enabled = active && settings.virtualizerStrength > 0.01f
                if (active && virt.strengthSupported) {
                    val strength = (settings.virtualizerStrength * 1000f)
                        .roundToInt()
                        .coerceIn(0, 1000)
                        .toShort()
                    virt.setStrength(strength)
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun updateAudioTrackTelemetry(tracks: Tracks) {
        for (group in tracks.groups) {
            if (group.type == C.TRACK_TYPE_AUDIO && group.isSelected) {
                for (i in 0 until group.length) {
                    if (group.isTrackSelected(i)) {
                        val format = group.getTrackFormat(i)
                        val codec = when {
                            format.sampleMimeType?.contains("flac", true) == true -> "FLAC"
                            format.sampleMimeType?.contains("eac3", true) == true -> "E-AC3"
                            format.sampleMimeType?.contains("ac3", true) == true -> "AC-3"
                            format.sampleMimeType?.contains("opus", true) == true -> "OPUS"
                            format.sampleMimeType?.contains("mp4a", true) == true -> "AAC-LC"
                            else -> format.codecs?.uppercase() ?: "PCM"
                        }
                        _telemetry.value = _telemetry.value.copy(
                            audioCodecLabel = codec,
                            streamSampleRateHz = if (format.sampleRate > 0) format.sampleRate else 48_000,
                            channelCount = if (format.channelCount > 0) format.channelCount else 2,
                            bitrateKbps = if (format.bitrate > 0) format.bitrate / 1000 else 0
                        )
                        return
                    }
                }
            }
        }
    }

    private fun releaseEffects() {
        try {
            dynamicsProcessing?.release()
        } catch (_: Throwable) {
        } finally {
            dynamicsProcessing = null
        }
        try {
            loudnessEnhancer?.release()
        } catch (_: Throwable) {
        } finally {
            loudnessEnhancer = null
        }
        try {
            virtualizer?.release()
        } catch (_: Throwable) {
        } finally {
            virtualizer = null
        }
        try {
            legacyEqualizer?.release()
        } catch (_: Throwable) {
        } finally {
            legacyEqualizer = null
        }
        try {
            legacyBassBoost?.release()
        } catch (_: Throwable) {
        } finally {
            legacyBassBoost = null
        }
    }

    fun release() {
        player.removeListener(playerListener)
        audioMeter.destroy()
        outputManager.release()
        releaseEffects()
        player.release()
    }

    companion object {
        val EQ_BAND_FREQUENCIES = floatArrayOf(
            31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
        )

        val EQ_BAND_LABELS = listOf(
            "31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K"
        )

        private val MBC_CROSSOVER_FREQUENCIES = floatArrayOf(250f, 4000f, 20000f)
    }
}
