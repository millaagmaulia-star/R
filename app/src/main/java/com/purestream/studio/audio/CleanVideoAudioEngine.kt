package com.purestream.studio.audio

import android.content.Context
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.purestream.studio.network.OpenHdStreamCatalog
import com.purestream.studio.network.VideoStreamItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max
import kotlin.math.roundToInt

data class DspSettings(
    val isBypassed: Boolean = false,
    val eqBandsDb: List<Float> = List(10) { 0f }, // -15f .. +15f dB
    val subBassBoostDb: Float = 0f,               // 0f .. 15f (maps 0% .. 100% dual-stage sub-bass)
    val virtualizerStrength: Float = 0f,          // 0f .. 1f (0% .. 100% 3D soundstage)
    val noiseGateDb: Float = -65f,                // -80f .. -20f dB
    val loudnessGainDb: Float = 0f                // 0f .. 8f dB (3.2kHz clarity + loudness)
)

data class PlaybackTelemetry(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isDspEngineReady: Boolean = false,
    val audioCodecLabel: String = "PCM 24-BIT",
    val streamSampleRateHz: Int = 48_000,
    val channelCount: Int = 2,
    val bitrateKbps: Int = 0,
    val preAmpCompensationDb: Float = 0f,
    val usingMirrorFallback: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Application-scoped singleton holding the single persistent Media3 ExoPlayer + 24-bit DSP Engine
 * so playback and DSP state survive screen changes, Mini-Player collapse, and Lock Screen backgrounding.
 */
object AudioEngineHolder {
    @Volatile
    private var instance: CleanVideoAudioEngine? = null

    fun getOrCreate(context: Context): CleanVideoAudioEngine {
        return instance ?: synchronized(this) {
            instance ?: CleanVideoAudioEngine(context.applicationContext).also {
                instance = it
            }
        }
    }

    fun releaseIfCreated() {
        synchronized(this) {
            instance?.release()
            instance = null
        }
    }
}

/**
 * RSPstream's persistent Real-Time 24-Bit Audio DSP Engine.
 * Signal chain (API 28+ DynamicsProcessing + Virtualizer + LoudnessEnhancer):
 *   Input Trim Gain (-0.35 * boost over +4dB, cap -4.5dB)
 *   -> Pre-EQ (Dual-stage 55Hz sub-bass shelf)
 *   -> Transparent MBC + Noise Gate (-80..-20dB)
 *   -> Post-EQ (Stage 2 85Hz sub-bass punch + 10-band EQ [-15..+15dB] + 3.2kHz Clarity Shelf)
 *   -> Master Brickwall Limiter (-1.0dB, 16:1, 2ms/100ms)
 *   -> 3D Soundstage Virtualizer & Loudness Makeup Gain
 */
@OptIn(UnstableApi::class)
class CleanVideoAudioEngine(private val context: Context) {

    val outputManager = HighResOutputManager(context)

    private val httpDataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent("RSPstream/1.0 (Android; Media3 Hi-Res DSP)")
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
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .setSeekBackIncrementMs(10_000L)
        .setSeekForwardIncrementMs(10_000L)
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _dspSettings = MutableStateFlow(DspSettings())
    val dspSettings: StateFlow<DspSettings> = _dspSettings.asStateFlow()

    private val _telemetry = MutableStateFlow(PlaybackTelemetry())
    val telemetry: StateFlow<PlaybackTelemetry> = _telemetry.asStateFlow()

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var virtualizer: Virtualizer? = null

    // Legacy fallback effects for API < 28 or HAL fallback
    private var legacyEqualizer: Equalizer? = null
    private var legacyBassBoost: BassBoost? = null

    private var currentAudioSessionId: Int = 0
    private var activeVideoItem: VideoStreamItem? = null
    val currentVideoItem: VideoStreamItem?
        get() = activeVideoItem
    private var hasAttemptedMirrorFallback: Boolean = false

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
                currentAudioSessionId = audioSessionId
                attachDspEffects(audioSessionId)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _telemetry.value = _telemetry.value.copy(isPlaying = isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _telemetry.value = _telemetry.value.copy(isBuffering = buffering)
            if (playbackState == Player.STATE_READY) {
                _telemetry.value = _telemetry.value.copy(errorMessage = null)
                val sessionId = player.audioSessionId
                if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId > 0) {
                    if (sessionId != currentAudioSessionId ||
                        (dynamicsProcessing == null && legacyEqualizer == null)
                    ) {
                        currentAudioSessionId = sessionId
                        attachDspEffects(sessionId)
                    }
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            updateAudioTrackTelemetry(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            // Automatic fallback to verified CORS/HTTP-safe direct MP4 mirror if remote stream fails
            val item = activeVideoItem
            if (!hasAttemptedMirrorFallback && item != null && item.videoId.isBlank()) {
                val mirror = OpenHdStreamCatalog.featured.firstOrNull {
                    it.streamUrl.endsWith(".mp4", ignoreCase = true) && it.streamUrl != item.streamUrl
                } ?: OpenHdStreamCatalog.featured.first()
                hasAttemptedMirrorFallback = true
                _telemetry.value = _telemetry.value.copy(
                    usingMirrorFallback = true,
                    isBuffering = true,
                    errorMessage = null
                )
                prepareMediaItem(
                    item.copy(streamUrl = mirror.streamUrl)
                )
                return
            }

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

    fun playVideoItem(item: VideoStreamItem) {
        activeVideoItem = item
        hasAttemptedMirrorFallback = false
        _telemetry.value = _telemetry.value.copy(
            errorMessage = null,
            usingMirrorFallback = false,
            isBuffering = true
        )
        startBackgroundMediaService()
        prepareMediaItem(item)
    }

    private fun prepareMediaItem(item: VideoStreamItem) {
        val metadata = MediaMetadata.Builder()
            .setTitle(item.title)
            .setArtist(item.channel)
            .setDisplayTitle(item.title)
            .setSubtitle(item.channel)
            .apply {
                if (item.thumbnailUrl.isNotBlank()) {
                    setArtworkUri(Uri.parse(item.thumbnailUrl))
                }
            }
            .build()

        val builder = MediaItem.Builder()
            .setMediaId(item.id)
            .setUri(item.streamUrl)
            .setMediaMetadata(metadata)

        if (item.streamUrl.contains(".m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

        player.setMediaItem(builder.build())
        player.prepare()
        player.playWhenReady = true
    }

    fun enterYouTubeEmbedMode(item: VideoStreamItem) {
        activeVideoItem = item
        player.pause()
        player.clearMediaItems()
        _telemetry.value = PlaybackTelemetry(
            isPlaying = false,
            isBuffering = true,
            isDspEngineReady = false,
            audioCodecLabel = "YT EMBED",
            streamSampleRateHz = 48_000,
            channelCount = 2,
            bitrateKbps = 256,
            preAmpCompensationDb = 0f,
            errorMessage = null
        )
    }

    fun setYouTubeEmbedPlaybackState(
        isPlaying: Boolean,
        isBuffering: Boolean,
        errorMessage: String? = null
    ) {
        _telemetry.value = _telemetry.value.copy(
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            audioCodecLabel = "YT EMBED",
            streamSampleRateHz = 48_000,
            channelCount = 2,
            bitrateKbps = 256,
            errorMessage = errorMessage
        )
    }

    fun togglePlayPause() {
        if (player.isPlaying) {
            player.pause()
        } else {
            startBackgroundMediaService()
            player.play()
        }
    }

    private fun startBackgroundMediaService() {
        try {
            val intent = Intent(context, PureStreamMediaService::class.java)
            context.startService(intent)
        } catch (_: Throwable) {
        }
    }

    fun applyDspSettings(settings: DspSettings) {
        val normalizedBands = if (settings.eqBandsDb.size == 10) {
            settings.eqBandsDb.map { it.coerceIn(-15f, 15f) }
        } else {
            List(10) { idx -> settings.eqBandsDb.getOrElse(idx) { 0f }.coerceIn(-15f, 15f) }
        }
        val clean = settings.copy(
            eqBandsDb = normalizedBands,
            subBassBoostDb = settings.subBassBoostDb.coerceIn(0f, 15f),
            virtualizerStrength = settings.virtualizerStrength.coerceIn(0f, 1f),
            noiseGateDb = settings.noiseGateDb.coerceIn(-80f, -20f),
            loudnessGainDb = settings.loudnessGainDb.coerceIn(0f, 8f)
        )
        _dspSettings.value = clean
        pushDspParametersToEffects(clean)
    }

    fun setSampleRate(sampleRateHz: Int) {
        outputManager.setSampleRate(sampleRateHz)
    }

    private fun attachDspEffects(sessionId: Int) {
        releaseEffects()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            attachDynamicsProcessing(sessionId)
        }
        if (dynamicsProcessing == null) {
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

        _telemetry.value = _telemetry.value.copy(
            isDspEngineReady = dynamicsProcessing != null || legacyEqualizer != null
        )
        pushDspParametersToEffects(_dspSettings.value)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun attachDynamicsProcessing(sessionId: Int) {
        try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true,
                EQ_BAND_UPPER_CUTOFFS.size,
                true,
                MBC_CROSSOVER_FREQUENCIES.size,
                true,
                EQ_BAND_UPPER_CUTOFFS.size,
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
        val subBassFraction = (settings.subBassBoostDb / 15f).coerceIn(0f, 1f)

        // Stage 1: Low-shelf sub-bass (55Hz -> 31Hz + 62Hz up to +15dB)
        // Stage 2: Punch peaking sub-bass (85Hz -> 125Hz up to +9dB)
        val stage1SubShelfPre = FloatArray(10) { idx ->
            when (idx) {
                0 -> subBassFraction * 7.5f  // 31 Hz
                1 -> subBassFraction * 6.5f  // 62 Hz
                else -> 0f
            }
        }

        val postEqTargets = FloatArray(10) { idx ->
            val userEq = settings.eqBandsDb.getOrElse(idx) { 0f }
            val subBoostPost = when (idx) {
                0 -> subBassFraction * 7.5f  // Total 31Hz = +15 dB at 100%
                1 -> subBassFraction * 8.5f  // Total 62Hz = +15 dB at 100%
                2 -> subBassFraction * 9.0f  // Stage 2 85-125Hz punch = +9 dB at 100%
                else -> 0f
            }
            // Vocal Clarity & Air (3200Hz high-shelf up to +8dB) + Soundstage Air
            val clarityBoost = when (idx) {
                6 -> settings.loudnessGainDb * 0.35f
                7 -> settings.loudnessGainDb * 0.80f + settings.virtualizerStrength * 1.5f
                8 -> settings.loudnessGainDb * 0.90f + settings.virtualizerStrength * 2.5f
                9 -> settings.loudnessGainDb * 0.85f + settings.virtualizerStrength * 2.5f
                else -> 0f
            }
            (userEq + subBoostPost + clarityBoost).coerceIn(-15f, 18f)
        }

        // Gentle Input Trim (-0.35 * boost over +4dB, capped at -4.5dB) to preserve punch
        val totalPeakBoost = (0 until 10).maxOf { idx ->
            stage1SubShelfPre[idx] + postEqTargets[idx]
        }.coerceAtLeast(0f)

        val preAmpGainDb = if (active && totalPeakBoost > 4.0f) {
            (-0.35f * (totalPeakBoost - 4.0f)).coerceAtLeast(-4.5f)
        } else {
            0f
        }

        _telemetry.value = _telemetry.value.copy(
            preAmpCompensationDb = preAmpGainDb,
            isDspEngineReady = active && (dynamicsProcessing != null || legacyEqualizer != null)
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                try {
                    dp.enabled = active
                    if (active) {
                        dp.setInputGainAllChannelsTo(preAmpGainDb)

                        EQ_BAND_UPPER_CUTOFFS.forEachIndexed { index, cutoffHz ->
                            dp.setPreEqBandAllChannelsTo(
                                index,
                                DynamicsProcessing.EqBand(true, cutoffHz, stage1SubShelfPre[index])
                            )
                            dp.setPostEqBandAllChannelsTo(
                                index,
                                DynamicsProcessing.EqBand(true, cutoffHz, postEqTargets[index])
                            )
                        }

                        // Transparent MBC (threshold = -2dB, soft 1.2 ratio) so EQ boosts are NOT squashed,
                        // while preserving the adjustable Noise Gate (-80..-20dB).
                        val expanderRatio = if (settings.noiseGateDb > -78f) 2.2f else 1.05f
                        MBC_CROSSOVER_FREQUENCIES.forEachIndexed { index, cutoff ->
                            val mbcBand = DynamicsProcessing.MbcBand(
                                true,
                                cutoff,
                                5.0f,                  // attackTime ms
                                80.0f,                 // releaseTime ms
                                1.2f,                  // transparent ratio
                                -2.0f,                 // high threshold dB
                                6.0f,                  // kneeWidth dB
                                settings.noiseGateDb,  // configurable noise gate (-80..-20 dB)
                                expanderRatio,         // expander ratio
                                0.0f,
                                0.0f
                            )
                            dp.setMbcBandAllChannelsTo(index, mbcBand)
                        }

                        // Master Brickwall Limiter (threshold = -1.0dB, ratio = 16:1, attack = 2ms, release = 100ms)
                        val brickwallLimiter = DynamicsProcessing.Limiter(
                            true,
                            true,
                            0,
                            2.0f,    // attackTime ms
                            100.0f,  // releaseTime ms
                            16.0f,   // ratio
                            -1.0f,   // threshold dB
                            0.0f     // postGain dB
                        )
                        dp.setLimiterAllChannelsTo(brickwallLimiter)
                    }
                } catch (_: Throwable) {
                }
            }
        }

        if (dynamicsProcessing == null) {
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
                            val nearestIdx = EQ_BAND_CENTERS_HZ.indices.minByOrNull { idx ->
                                kotlin.math.abs(EQ_BAND_CENTERS_HZ[idx] - centerHz)
                            } ?: 0
                            val targetMb = ((stage1SubShelfPre[nearestIdx] + postEqTargets[nearestIdx]) * 100f)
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
                    bb.enabled = active && subBassFraction > 0.02f
                    if (bb.strengthSupported) {
                        val strength = (subBassFraction * 1000f)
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
                    le.setTargetGain((settings.loudnessGainDb * 100f).roundToInt().coerceIn(0, 800))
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
        outputManager.release()
        releaseEffects()
        player.release()
    }

    companion object {
        // Upper cutoff edges for Android DynamicsProcessing so each band centers accurately on 31..16kHz
        val EQ_BAND_UPPER_CUTOFFS = floatArrayOf(
            45f, 90f, 180f, 350f, 700f, 1400f, 2800f, 5600f, 11200f, 20000f
        )

        val EQ_BAND_CENTERS_HZ = floatArrayOf(
            31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
        )

        val EQ_BAND_LABELS = listOf(
            "31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K"
        )

        private val MBC_CROSSOVER_FREQUENCIES = floatArrayOf(250f, 4000f, 20000f)
    }
}
