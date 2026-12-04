package com.purestream.studio.network

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.Locale
import java.util.concurrent.TimeUnit

data class PipedSearchResponse(
    val items: List<PipedStreamItem> = emptyList(),
    val nextpage: String? = null
)

data class PipedStreamItem(
    val url: String = "",
    val type: String? = null,
    val title: String = "",
    val thumbnail: String = "",
    val uploaderName: String? = null,
    val uploader: String? = null,
    val duration: Long = 0L,
    val views: Long = 0L,
    val uploadedDate: String? = null
) {
    fun extractVideoId(): String {
        val raw = url.trim()
        if (raw.isEmpty()) return ""
        return when {
            raw.contains("v=") -> raw.substringAfter("v=").substringBefore("&")
            raw.contains("/shorts/") -> raw.substringAfter("/shorts/").substringBefore("?")
            else -> raw.substringAfterLast("/").substringBefore("?")
        }
    }

    fun toVideoStreamItem(): VideoStreamItem? {
        val videoId = extractVideoId()
        if (videoId.isBlank()) return null
        val isPlayableType = type == null ||
            type.equals("stream", ignoreCase = true) ||
            type.equals("video", ignoreCase = true)
        if (!isPlayableType) return null

        val durSec = duration.coerceAtLeast(0L)
        val durationLabel = if (durSec <= 0L) {
            "LIVE"
        } else {
            val hours = durSec / 3600
            val mins = (durSec % 3600) / 60
            val secs = durSec % 60
            if (hours > 0) {
                String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }
        }

        val channelName = (uploaderName ?: uploader)
            ?.takeIf { it.isNotBlank() }
            ?: "YouTube Creator"

        return VideoStreamItem(
            id = "yt_$videoId",
            title = title.ifBlank { "Video $videoId" },
            channel = channelName,
            durationLabel = durationLabel,
            resolutionLabel = "YT HD",
            audioSpecBadge = "24-BIT DSP",
            streamUrl = "",
            thumbnailUrl = normalizeHttpsUrl(thumbnail),
            videoId = videoId,
            audioStreamUrl = null,
            isYouTubePiped = true
        )
    }
}

data class PipedStreamsResponse(
    val title: String? = null,
    val uploader: String? = null,
    val uploaderName: String? = null,
    val duration: Long = 0L,
    val thumbnailUrl: String? = null,
    val hls: String? = null,
    val dash: String? = null,
    @SerializedName("videoStreams") val videoStreams: List<PipedMediaStream> = emptyList(),
    @SerializedName("audioStreams") val audioStreams: List<PipedMediaStream> = emptyList()
)

data class PipedMediaStream(
    val url: String? = null,
    val format: String? = null,
    val quality: String? = null,
    val mimeType: String? = null,
    val codec: String? = null,
    val bitrate: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val fps: Int = 0,
    val videoOnly: Boolean = false
)

data class ResolvedStreamResult(
    val videoUrl: String,
    val audioUrl: String? = null,
    val resolutionLabel: String = "HD"
)

interface OpenYouTubeApiService {

    @GET
    suspend fun search(
        @Url fullUrl: String,
        @Query("q") query: String,
        @Query("filter") filter: String = "videos"
    ): PipedSearchResponse

    @GET
    suspend fun getTrending(
        @Url fullUrl: String,
        @Query("region") region: String = "ID"
    ): List<PipedStreamItem>

    @GET
    suspend fun getStreams(
        @Url fullUrl: String
    ): PipedStreamsResponse
}

/**
 * Multi-instance Piped YouTube search and stream resolver with automatic fallback
 * across public Piped API servers and zero API key requirements.
 */
object OpenYouTubeRepository {

    val PIPED_INSTANCES = listOf(
        "https://pipedapi.kavin.rocks/",
        "https://pipedapi.leptons.xyz/",
        "https://api.piped.yt/",
        "https://pipedapi.adminforge.de/"
    )

    private var preferredInstanceIndex: Int = 0

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "PureStreamStudio/1.0 (Android; Media3 Hi-Res DSP)")
                .build()
            chain.proceed(request)
        }
        .addInterceptor(loggingInterceptor)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val apiService: OpenYouTubeApiService by lazy {
        Retrofit.Builder()
            .baseUrl(PIPED_INSTANCES.first())
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenYouTubeApiService::class.java)
    }

    private fun orderedInstances(): List<Pair<Int, String>> {
        val total = PIPED_INSTANCES.size
        return (0 until total).map { offset ->
            val idx = (preferredInstanceIndex + offset) % total
            idx to PIPED_INSTANCES[idx]
        }
    }

    suspend fun getTrending(region: String = "ID"): List<VideoStreamItem> {
        var lastError: Throwable? = null
        for ((idx, baseUrl) in orderedInstances()) {
            try {
                val rawList = apiService.getTrending(
                    fullUrl = "${baseUrl}trending",
                    region = region
                )
                val mapped = rawList.mapNotNull { it.toVideoStreamItem() }
                if (mapped.isNotEmpty()) {
                    preferredInstanceIndex = idx
                    return mapped
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IllegalStateException("All Piped trending instances failed")
    }

    suspend fun search(query: String): List<VideoStreamItem> {
        var lastError: Throwable? = null
        for ((idx, baseUrl) in orderedInstances()) {
            try {
                val resp = apiService.search(
                    fullUrl = "${baseUrl}search",
                    query = query,
                    filter = "videos"
                )
                val mapped = resp.items.mapNotNull { it.toVideoStreamItem() }
                preferredInstanceIndex = idx
                return mapped
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IllegalStateException("All Piped search instances failed")
    }

    suspend fun getStreams(videoId: String): ResolvedStreamResult {
        var lastError: Throwable? = null
        for ((idx, baseUrl) in orderedInstances()) {
            try {
                val resp = apiService.getStreams(fullUrl = "${baseUrl}streams/$videoId")
                val resolved = selectBestStreams(resp)
                if (resolved != null) {
                    preferredInstanceIndex = idx
                    return resolved
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: IllegalStateException("No playable stream found for $videoId")
    }

    private fun selectBestStreams(resp: PipedStreamsResponse): ResolvedStreamResult? {
        val hlsUrl = resp.hls?.trim()?.takeIf { it.isNotEmpty() }
        if (hlsUrl != null) {
            return ResolvedStreamResult(
                videoUrl = normalizeHttpsUrl(hlsUrl),
                audioUrl = null,
                resolutionLabel = "HLS HD"
            )
        }

        val bestAudio = resp.audioStreams
            .filter { !it.url.isNullOrBlank() }
            .sortedWith(
                compareByDescending<PipedMediaStream> {
                    it.mimeType?.contains("mp4", ignoreCase = true) == true ||
                        it.format.equals("M4A", ignoreCase = true)
                }.thenByDescending { it.bitrate }
            )
            .firstOrNull()

        // Prefer 1080p/720p H.264 MP4 video stream paired with highest-bitrate audio stream
        val bestVideoOnly = resp.videoStreams
            .filter { !it.url.isNullOrBlank() && it.videoOnly }
            .sortedWith(
                compareByDescending<PipedMediaStream> {
                    it.mimeType?.contains("mp4", ignoreCase = true) == true ||
                        it.format.equals("MPEG_4", ignoreCase = true)
                }.thenByDescending {
                    val h = it.height
                    if (h in 360..1080) h else 0
                }.thenByDescending { it.bitrate }
            )
            .firstOrNull()

        if (bestVideoOnly?.url != null && bestAudio?.url != null) {
            val qLabel = bestVideoOnly.quality?.takeIf { it.isNotBlank() }
                ?: if (bestVideoOnly.height > 0) "${bestVideoOnly.height}p" else "HD"
            return ResolvedStreamResult(
                videoUrl = normalizeHttpsUrl(bestVideoOnly.url),
                audioUrl = normalizeHttpsUrl(bestAudio.url),
                resolutionLabel = qLabel
            )
        }

        // Fallback to muxed (video + audio) stream
        val bestMuxed = resp.videoStreams
            .filter { !it.url.isNullOrBlank() && !it.videoOnly }
            .sortedWith(
                compareByDescending<PipedMediaStream> {
                    it.mimeType?.contains("mp4", ignoreCase = true) == true
                }.thenByDescending { it.height }
                    .thenByDescending { it.bitrate }
            )
            .firstOrNull()

        if (bestMuxed?.url != null) {
            val qLabel = bestMuxed.quality?.takeIf { it.isNotBlank() } ?: "HD"
            return ResolvedStreamResult(
                videoUrl = normalizeHttpsUrl(bestMuxed.url),
                audioUrl = null,
                resolutionLabel = qLabel
            )
        }

        // Last resort: audio-only stream if no video stream was returned
        if (bestAudio?.url != null) {
            return ResolvedStreamResult(
                videoUrl = normalizeHttpsUrl(bestAudio.url),
                audioUrl = null,
                resolutionLabel = "AUDIO"
            )
        }

        return null
    }
}
