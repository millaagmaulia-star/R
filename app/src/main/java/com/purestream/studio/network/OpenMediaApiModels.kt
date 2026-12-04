package com.purestream.studio.network

import android.net.Uri
import java.util.Locale

fun normalizeHttpsUrl(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    return when {
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("http://") -> "https://${trimmed.removePrefix("http://")}"
        else -> trimmed
    }
}

// Wikimedia Commons Video Search API models
data class WikimediaSearchResponse(
    val query: WikimediaQueryResult? = null
)

data class WikimediaQueryResult(
    val pages: Map<String, WikimediaPageItem>? = null
)

data class WikimediaPageItem(
    val pageid: Long = 0,
    val title: String = "",
    val videoinfo: List<WikimediaVideoInfo>? = null,
    val imageinfo: List<WikimediaImageInfo>? = null
)

data class WikimediaVideoInfo(
    val duration: Double? = null,
    val size: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val url: String? = null,
    val thumburl: String? = null,
    val derivatives: List<WikimediaDerivative>? = null
)

data class WikimediaImageInfo(
    val url: String? = null,
    val thumburl: String? = null
)

data class WikimediaDerivative(
    val type: String? = null,
    val src: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val bandwidth: Long? = null
)

// Internet Archive Advanced Search & /metadata/{identifier}/files models
data class ArchiveSearchResponse(
    val response: ArchiveResponseBody? = null
)

data class ArchiveResponseBody(
    val numFound: Int = 0,
    val docs: List<ArchiveDocItem> = emptyList()
)

data class ArchiveDocItem(
    val identifier: String = "",
    val title: String? = null,
    val creator: Any? = null,
    val description: Any? = null,
    val runtime: String? = null
)

data class ArchiveFilesResponse(
    val result: List<ArchiveFileItem> = emptyList(),
    val files: List<ArchiveFileItem> = emptyList()
) {
    fun allFiles(): List<ArchiveFileItem> = if (result.isNotEmpty()) result else files
}

data class ArchiveFileItem(
    val name: String? = null,
    val format: String? = null,
    val source: String? = null,
    val size: String? = null,
    val length: String? = null,
    val width: String? = null,
    val height: String? = null
)

data class VideoStreamItem(
    val id: String,
    val title: String,
    val channel: String,
    val durationLabel: String,
    val resolutionLabel: String,
    val audioSpecBadge: String = "HD 24-BIT DSP",
    val streamUrl: String,
    val thumbnailUrl: String,
    val sourceLabel: String = "ARCHIVE MP4",
    val videoId: String = ""
)

fun WikimediaPageItem.toVideoStreamItem(): VideoStreamItem? {
    val vInfo = videoinfo?.firstOrNull()
    val iInfo = imageinfo?.firstOrNull()
    val derivatives = vInfo?.derivatives.orEmpty().filter { !it.src.isNullOrBlank() }

    val mp4Derivative = derivatives
        .filter {
            it.type?.contains("mp4", ignoreCase = true) == true ||
                it.src?.contains(".mp4", ignoreCase = true) == true
        }
        .sortedByDescending { (it.width ?: 0) * (it.height ?: 0) }
        .firstOrNull { (it.width ?: 0) <= 1920 }
        ?: derivatives
            .filter { it.type?.contains("mp4", ignoreCase = true) == true }
            .maxByOrNull { (it.width ?: 0) * (it.height ?: 0) }

    val webmDerivative = derivatives
        .filter {
            it.type?.contains("webm", ignoreCase = true) == true ||
                it.src?.contains(".webm", ignoreCase = true) == true
        }
        .sortedByDescending { (it.width ?: 0) * (it.height ?: 0) }
        .firstOrNull { (it.width ?: 0) <= 1920 }
        ?: derivatives
            .filter { it.type?.contains("webm", ignoreCase = true) == true }
            .maxByOrNull { (it.width ?: 0) * (it.height ?: 0) }

    val directPlayable = (vInfo?.url ?: iInfo?.url)?.takeIf { url ->
        url.endsWith(".mp4", ignoreCase = true) ||
            url.endsWith(".webm", ignoreCase = true) ||
            url.endsWith(".ogv", ignoreCase = true)
    }

    val chosen = mp4Derivative ?: webmDerivative
    val streamUrl = normalizeHttpsUrl(chosen?.src ?: directPlayable)
    if (streamUrl.isBlank()) return null

    val totalSeconds = (vInfo?.duration ?: 0.0).toInt().coerceAtLeast(0)
    val durationLabel = if (totalSeconds > 0) {
        String.format(Locale.US, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
    } else {
        "HD"
    }

    val cleanTitle = title
        .removePrefix("File:")
        .substringBeforeLast('.')
        .replace('_', ' ')
        .trim()
        .ifBlank { "Wikimedia Studio Video #$pageid" }

    val w = chosen?.width ?: vInfo?.width ?: 0
    val h = chosen?.height ?: vInfo?.height ?: 0
    val resLabel = if (w > 0 && h > 0) "${w}x$h" else "HD VIDEO"

    val thumb = normalizeHttpsUrl(iInfo?.thumburl ?: vInfo?.thumburl ?: iInfo?.url)

    return VideoStreamItem(
        id = "wm_$pageid",
        title = cleanTitle,
        channel = "Wikimedia Commons Open Media",
        durationLabel = durationLabel,
        resolutionLabel = resLabel,
        audioSpecBadge = "HD 24-BIT DSP",
        streamUrl = streamUrl,
        thumbnailUrl = thumb,
        sourceLabel = "WIKIMEDIA"
    )
}

fun ArchiveDocItem.toVideoStreamItem(filesResponse: ArchiveFilesResponse): VideoStreamItem? {
    if (identifier.isBlank()) return null
    val mp4Files = filesResponse.allFiles().filter { file ->
        val name = file.name.orEmpty()
        name.endsWith(".mp4", ignoreCase = true)
    }
    if (mp4Files.isEmpty()) return null

    // Prefer original .mp4 file or the file with the largest byte size
    val originalMp4 = mp4Files
        .filter { it.source.equals("original", ignoreCase = true) }
        .maxByOrNull { it.size?.toLongOrNull() ?: 0L }

    val largestMp4 = mp4Files.maxByOrNull { it.size?.toLongOrNull() ?: 0L }

    val bestFile = originalMp4 ?: largestMp4 ?: return null
    val fileName = bestFile.name ?: return null
    val encodedFile = fileName.split("/").joinToString("/") { Uri.encode(it) }
    val streamUrl = "https://archive.org/download/$identifier/$encodedFile"
    val thumbUrl = "https://archive.org/services/img/$identifier"

    val rawLengthSec = bestFile.length?.toDoubleOrNull()?.toInt()
    val durationLabel = if (rawLengthSec != null && rawLengthSec > 0) {
        val hours = rawLengthSec / 3600
        val mins = (rawLengthSec % 3600) / 60
        val secs = rawLengthSec % 60
        if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    } else {
        runtime?.takeIf { it.isNotBlank() } ?: "MP4"
    }

    val creatorName = when (creator) {
        is String -> creator
        is List<*> -> creator.firstOrNull()?.toString()
        else -> null
    }?.takeIf { it.isNotBlank() } ?: "Internet Archive Studio"

    val w = bestFile.width?.toIntOrNull() ?: 0
    val h = bestFile.height?.toIntOrNull() ?: 0
    val resLabel = if (w > 0 && h > 0) "${w}x$h" else "MP4 HD"

    return VideoStreamItem(
        id = "ia_$identifier",
        title = title?.takeIf { it.isNotBlank() } ?: identifier.replace('_', ' '),
        channel = creatorName,
        durationLabel = durationLabel,
        resolutionLabel = resLabel,
        audioSpecBadge = "HD 24-BIT DSP",
        streamUrl = streamUrl,
        thumbnailUrl = thumbUrl,
        sourceLabel = "ARCHIVE MP4"
    )
}

object OpenHdStreamCatalog {
    val featured: List<VideoStreamItem> = listOf(
        VideoStreamItem(
            id = "open_sintel_hls",
            title = "Sintel Orchestral Mastering Suite",
            channel = "Blender Studio Philharmonic",
            durationLabel = "14:48",
            resolutionLabel = "HLS 1080p",
            audioSpecBadge = "HD 24-BIT DSP",
            streamUrl = "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8",
            thumbnailUrl = "https://peach.blender.org/wp-content/uploads/title_anouncement.jpg",
            sourceLabel = "OPEN HD"
        ),
        VideoStreamItem(
            id = "open_bbb_hls",
            title = "Big Buck Bunny — Reference Studio Stream",
            channel = "Mux Live Broadcast Lab",
            durationLabel = "09:56",
            resolutionLabel = "HLS 1080p",
            audioSpecBadge = "HD 24-BIT DSP",
            streamUrl = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            thumbnailUrl = "https://peach.blender.org/wp-content/uploads/bbb-splash.png",
            sourceLabel = "OPEN HD"
        ),
        VideoStreamItem(
            id = "open_tears_of_steel",
            title = "Tears of Steel — Symphonic Sound Design",
            channel = "Amsterdam Cinema Sessions",
            durationLabel = "12:14",
            resolutionLabel = "1280x534",
            audioSpecBadge = "HD 24-BIT DSP",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/TearsOfSteel.jpg",
            sourceLabel = "OPEN MP4"
        ),
        VideoStreamItem(
            id = "open_elephants_dream",
            title = "Elephants Dream — Analog Synth & Foley",
            channel = "Open Studio Collective",
            durationLabel = "10:53",
            resolutionLabel = "1280x720",
            audioSpecBadge = "HD 24-BIT DSP",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ElephantsDream.jpg",
            sourceLabel = "OPEN MP4"
        ),
        VideoStreamItem(
            id = "open_bipbop_hls",
            title = "Hi-Res Mastering Reference Loop",
            channel = "Apple FMP4 Stream Lab",
            durationLabel = "18:00",
            resolutionLabel = "HLS FMP4",
            audioSpecBadge = "HD 24-BIT DSP",
            streamUrl = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerEscapes.jpg",
            sourceLabel = "OPEN HLS"
        )
    )
}
