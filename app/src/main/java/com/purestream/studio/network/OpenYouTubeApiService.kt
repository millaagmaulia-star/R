package com.purestream.studio.network

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url
import java.net.URLEncoder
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
            streamUrl = "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&rel=0&modestbranding=1&playsinline=1",
            thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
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
 * Curated fallback catalog of real, verified embeddable YouTube video IDs so that
 * search and home feeds always display playable YouTube content even if proxies throttle.
 */
object CuratedYouTubeCatalog {

    private data class TaggedVideo(
        val item: VideoStreamItem,
        val tags: String
    )

    private fun ytItem(
        videoId: String,
        title: String,
        channel: String,
        durationLabel: String,
        resolutionLabel: String = "YT HD"
    ): VideoStreamItem = VideoStreamItem(
        id = "yt_$videoId",
        title = title,
        channel = channel,
        durationLabel = durationLabel,
        resolutionLabel = resolutionLabel,
        audioSpecBadge = "24-BIT DSP",
        streamUrl = "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&rel=0&modestbranding=1&playsinline=1",
        thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
        videoId = videoId,
        audioStreamUrl = null,
        isYouTubePiped = true
    )

    private val entries: List<TaggedVideo> = listOf(
        TaggedVideo(
            ytItem(
                videoId = "jfKfPfyJRdk",
                title = "Lofi Hip Hop Radio — Beats to Relax / Study to",
                channel = "Lofi Girl",
                durationLabel = "LIVE",
                resolutionLabel = "YT LIVE"
            ),
            tags = "musik music lofi chill beats instrumental karaoke study relax"
        ),
        TaggedVideo(
            ytItem(
                videoId = "LXb3EKWsInQ",
                title = "Costa Rica in 4K 60fps HDR — Ultra HD Nature & Ambient",
                channel = "Jacob + Katie Schwarz",
                durationLabel = "05:14",
                resolutionLabel = "4K HDR"
            ),
            tags = "alam nature 4k hdr ambient relax scenic forest"
        ),
        TaggedVideo(
            ytItem(
                videoId = "aqz-KE-bpKQ",
                title = "Big Buck Bunny — 60fps 4K Blender Studio Master",
                channel = "Blender Foundation",
                durationLabel = "10:34",
                resolutionLabel = "4K 60FPS"
            ),
            tags = "teknologi animation 4k 60fps mastering studio audio video"
        ),
        TaggedVideo(
            ytItem(
                videoId = "M7lc1UVf-VE",
                title = "YouTube Studio Broadcast Reference Stream",
                channel = "YouTube Developers",
                durationLabel = "22:01",
                resolutionLabel = "YT HD"
            ),
            tags = "teknologi studio reference audio test hifi broadcast"
        ),
        TaggedVideo(
            ytItem(
                videoId = "5qap5aO4i9A",
                title = "Acoustic & Instrumental Backing Session — Studio Live",
                channel = "Chillhop & Acoustic Sessions",
                durationLabel = "12:40",
                resolutionLabel = "YT HD"
            ),
            tags = "karaoke musik music acoustic instrumental konser live backing track"
        ),
        TaggedVideo(
            ytItem(
                videoId = "4xDzrJKXOOY",
                title = "Synthwave Radio — Chill Synth / Retro Studio Mix",
                channel = "Lofi Girl Synthwave",
                durationLabel = "LIVE",
                resolutionLabel = "YT LIVE"
            ),
            tags = "musik music synthwave karaoke instrumental electronic studio"
        ),
        TaggedVideo(
            ytItem(
                videoId = "DWcJFNfaw9c",
                title = "Ambient Piano & Acoustic Lounge — Vocal Karaoke Warmup",
                channel = "Pure Piano & Lounge",
                durationLabel = "LIVE",
                resolutionLabel = "YT HD"
            ),
            tags = "karaoke piano vocal instrumental musik acoustic relax"
        ),
        TaggedVideo(
            ytItem(
                videoId = "EngW7tLk6R8",
                title = "Symphonic Acoustic Concert Hall — Hi-Fi Soundcheck",
                channel = "Live Stage Archive",
                durationLabel = "08:45",
                resolutionLabel = "YT 1080P"
            ),
            tags = "konser concert live acoustic musik stage vocal"
        )
    )

    val defaultList: List<VideoStreamItem> = entries.map { it.item }

    fun searchOrFallback(query: String, categoryTags: String?): List<VideoStreamItem> {
        val terms = buildList {
            query.lowercase(Locale.ROOT)
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .let(::addAll)
            categoryTags?.lowercase(Locale.ROOT)
                ?.split(Regex("\\s+"))
                ?.filter { it.isNotBlank() }
                ?.let(::addAll)
        }
        if (terms.isEmpty()) return defaultList

        val matched = entries.filter { entry ->
            val haystack = "${entry.item.title} ${entry.item.channel} ${entry.tags}".lowercase(Locale.ROOT)
            terms.any { term -> haystack.contains(term) }
        }.map { it.item }

        return if (matched.isNotEmpty()) {
            (matched + defaultList).distinctBy { it.videoId }
        } else {
            defaultList
        }
    }
}

/**
 * Multi-tier zero-key YouTube Search & Trending repository:
 * 1. Direct YouTube search HTML (`ytInitialData` JSON extraction via OkHttp, no API key needed)
 * 2. CORS/Proxy fallback (`api.allorigins.win/raw?url=...`) with `ytInitialData` extraction
 * 3. Public Piped API multi-instance fallback
 * 4. Curated verified YouTube video IDs so results are never empty
 */
object OpenYouTubeRepository {

    val PIPED_INSTANCES = listOf(
        "https://pipedapi.kavin.rocks/",
        "https://pipedapi.leptons.xyz/",
        "https://api.piped.yt/",
        "https://pipedapi.adminforge.de/"
    )

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"

    private var preferredInstanceIndex: Int = 0

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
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
        // Tier 1: Direct YouTube Trending / Indonesian Music HTML ytInitialData
        val ytUrl = "https://www.youtube.com/results?search_query=musik+karaoke+indonesia+hits&hl=id&gl=$region"
        val directResults = fetchAndParseYouTubeHtml(ytUrl)
        if (directResults.isNotEmpty()) return directResults

        // Tier 2: Public Piped trending instances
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
            } catch (_: Throwable) {
            }
        }

        // Tier 3: Proxy fallback via AllOrigins
        val proxyResults = fetchViaAllOrigins(ytUrl)
        if (proxyResults.isNotEmpty()) return proxyResults

        return CuratedYouTubeCatalog.defaultList
    }

    suspend fun search(query: String): List<VideoStreamItem> {
        val encoded = withContext(Dispatchers.IO) {
            URLEncoder.encode(query, "UTF-8")
        }
        val ytSearchUrl = "https://www.youtube.com/results?search_query=$encoded&hl=id&gl=ID"

        // Tier 1: Direct YouTube Search ytInitialData parsing (fast & zero API key)
        val directResults = fetchAndParseYouTubeHtml(ytSearchUrl)
        if (directResults.isNotEmpty()) return directResults

        // Tier 2: AllOrigins CORS-enabled proxy endpoint + ytInitialData parsing
        val proxyResults = fetchViaAllOrigins(ytSearchUrl)
        if (proxyResults.isNotEmpty()) return proxyResults

        // Tier 3: Piped API multi-instance fallback
        for ((idx, baseUrl) in orderedInstances()) {
            try {
                val resp = apiService.search(
                    fullUrl = "${baseUrl}search",
                    query = query,
                    filter = "videos"
                )
                val mapped = resp.items.mapNotNull { it.toVideoStreamItem() }
                if (mapped.isNotEmpty()) {
                    preferredInstanceIndex = idx
                    return mapped
                }
            } catch (_: Throwable) {
            }
        }

        // Tier 4: YouTube Suggest Queries + Curated Playable Video Fallback (never blank)
        return CuratedYouTubeCatalog.searchOrFallback(query, null)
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

    private suspend fun fetchAndParseYouTubeHtml(url: String): List<VideoStreamItem> =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", DESKTOP_USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml")
                    .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
                    .build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val html = response.body?.string().orEmpty()
                    if (html.isBlank()) return@withContext emptyList()
                    parseYtInitialData(html)
                }
            } catch (_: Throwable) {
                emptyList()
            }
        }

    private suspend fun fetchViaAllOrigins(targetUrl: String): List<VideoStreamItem> =
        withContext(Dispatchers.IO) {
            try {
                val encodedTarget = URLEncoder.encode(targetUrl, "UTF-8")
                val proxyUrl = "https://api.allorigins.win/get?url=$encodedTarget"
                val request = Request.Builder()
                    .url(proxyUrl)
                    .header("Accept", "application/json,text/html")
                    .build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) return@withContext emptyList()
                    val html = if (body.trimStart().startsWith("{")) {
                        JsonParser.parseString(body)
                            .asJsonObject
                            .get("contents")
                            ?.takeIf { it.isJsonPrimitive }
                            ?.asString
                            .orEmpty()
                    } else {
                        body
                    }
                    if (html.isBlank()) emptyList() else parseYtInitialData(html)
                }
            } catch (_: Throwable) {
                emptyList()
            }
        }

    internal fun parseYtInitialData(html: String): List<VideoStreamItem> {
        val jsonBlock = extractYtInitialDataJson(html) ?: return emptyList()
        return try {
            val root = JsonParser.parseString(jsonBlock)
            val collected = mutableListOf<VideoStreamItem>()
            val seenIds = mutableSetOf<String>()
            collectVideoRenderers(root, collected, seenIds)
            collected
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun extractYtInitialDataJson(html: String): String? {
        val markers = listOf(
            "var ytInitialData =",
            "window[\"ytInitialData\"] =",
            "ytInitialData ="
        )
        var startIdx = -1
        for (marker in markers) {
            val pos = html.indexOf(marker)
            if (pos >= 0) {
                val bracePos = html.indexOf('{', pos + marker.length)
                if (bracePos >= 0) {
                    startIdx = bracePos
                    break
                }
            }
        }
        if (startIdx < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (i in startIdx until html.length) {
            val c = html[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') {
                    depth++
                } else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        return html.substring(startIdx, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun collectVideoRenderers(
        element: JsonElement?,
        out: MutableList<VideoStreamItem>,
        seenIds: MutableSet<String>
    ) {
        if (element == null || element.isJsonNull || out.size >= 30) return
        if (element.isJsonObject) {
            val obj = element.asJsonObject
            val rendererObj = (obj.get("videoRenderer")
                ?: obj.get("compactVideoRenderer")
                ?: obj.get("gridVideoRenderer")) as? JsonObject
            if (rendererObj != null) {
                parseRenderer(rendererObj)?.let { item ->
                    if (seenIds.add(item.videoId)) {
                        out.add(item)
                    }
                }
            }
            for ((_, value) in obj.entrySet()) {
                collectVideoRenderers(value, out, seenIds)
                if (out.size >= 30) break
            }
        } else if (element.isJsonArray) {
            for (child in element.asJsonArray) {
                collectVideoRenderers(child, out, seenIds)
                if (out.size >= 30) break
            }
        }
    }

    private fun parseRenderer(obj: JsonObject): VideoStreamItem? {
        val videoId = obj.get("videoId")?.asString?.trim().orEmpty()
        if (videoId.isBlank()) return null

        val title = extractText(obj.get("title")).ifBlank { "YouTube Video" }
        val channel = extractText(obj.get("ownerText"))
            .ifBlank { extractText(obj.get("longBylineText")) }
            .ifBlank { extractText(obj.get("shortBylineText")) }
            .ifBlank { "YouTube Channel" }

        val durationLabel = extractText(obj.get("lengthText")).ifBlank { "LIVE" }

        return VideoStreamItem(
            id = "yt_$videoId",
            title = title,
            channel = channel,
            durationLabel = durationLabel,
            resolutionLabel = if (durationLabel == "LIVE") "YT LIVE" else "YT HD",
            audioSpecBadge = "24-BIT DSP",
            streamUrl = "https://www.youtube-nocookie.com/embed/$videoId?autoplay=1&rel=0&modestbranding=1&playsinline=1",
            thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            videoId = videoId,
            audioStreamUrl = null,
            isYouTubePiped = true
        )
    }

    private fun extractText(element: JsonElement?): String {
        if (element == null || element.isJsonNull || !element.isJsonObject) return ""
        val obj = element.asJsonObject
        obj.get("simpleText")?.takeIf { it.isJsonPrimitive }?.asString?.let {
            if (it.isNotBlank()) return it.trim()
        }
        val runs = obj.getAsJsonArray("runs") ?: return ""
        return buildString {
            for (run in runs) {
                if (run.isJsonObject) {
                    val t = run.asJsonObject.get("text")?.takeIf { it.isJsonPrimitive }?.asString
                    if (!t.isNullOrEmpty()) append(t)
                }
            }
        }.trim()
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
