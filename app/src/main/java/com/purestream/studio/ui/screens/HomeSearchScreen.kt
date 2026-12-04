package com.purestream.studio.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.purestream.studio.audio.AudioOutputSpec
import com.purestream.studio.ui.theme.StatusLedDot
import com.purestream.studio.ui.theme.StudioColors
import java.util.Locale

enum class StreamCategory(val label: String) {
    SEMUA("Semua"),
    MUSIK("Musik"),
    KONSER("Konser"),
    PODCAST("Podcast"),
    LIVE("Live")
}

data class VideoStreamItem(
    val id: String,
    val title: String,
    val channel: String,
    val category: StreamCategory,
    val durationLabel: String,
    val streamProtocolBadge: String,
    val audioSpecBadge: String,
    val streamUrl: String,
    val thumbnailUrl: String,
    @DrawableRes val fallbackDrawable: Int,
    val isLive: Boolean = false
)

object CuratedStreamCatalog {
    val items: List<VideoStreamItem> = listOf(
        VideoStreamItem(
            id = "stream_sintel_hls",
            title = "Sintel Orchestral Mastering Suite (HLS)",
            channel = "Blender Studio Philharmonic",
            category = StreamCategory.KONSER,
            durationLabel = "14:48",
            streamProtocolBadge = "HLS .M3U8",
            audioSpecBadge = "24-BIT HI-RES",
            streamUrl = "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8",
            thumbnailUrl = "https://peach.blender.org/wp-content/uploads/title_anouncement.jpg",
            fallbackDrawable = R.drawable.img_concert_stage_1796405861181
        ),
        VideoStreamItem(
            id = "stream_mux_live_hls",
            title = "Studio Master Reference Feed — Live Test",
            channel = "PureStream Broadcast Lab",
            category = StreamCategory.LIVE,
            durationLabel = "LIVE",
            streamProtocolBadge = "HLS LIVE",
            audioSpecBadge = "24-BIT / 48K",
            streamUrl = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            thumbnailUrl = "https://peach.blender.org/wp-content/uploads/bbb-splash.png",
            fallbackDrawable = R.drawable.img_studio_hero_1796405860092,
            isLive = true
        ),
        VideoStreamItem(
            id = "stream_bbb_dash",
            title = "Analog Acoustic Stage Session (DASH)",
            channel = "Open Cinema Soundstage",
            category = StreamCategory.MUSIK,
            durationLabel = "09:56",
            streamProtocolBadge = "DASH .MPD",
            audioSpecBadge = "24-BIT HI-RES",
            streamUrl = "https://dash.akamaized.net/akamai/bbb_30fps/bbb_30fps.mpd",
            thumbnailUrl = "https://peach.blender.org/wp-content/uploads/bbb-splash.png",
            fallbackDrawable = R.drawable.img_concert_stage_1796405861181
        ),
        VideoStreamItem(
            id = "stream_tears_of_steel",
            title = "Tears of Steel — Symphonic Sound Design",
            channel = "Amsterdam Studio Sessions",
            category = StreamCategory.KONSER,
            durationLabel = "12:14",
            streamProtocolBadge = "HD STREAM",
            audioSpecBadge = "24-BIT SURROUND",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/TearsOfSteel.jpg",
            fallbackDrawable = R.drawable.img_studio_hero_1796405860092
        ),
        VideoStreamItem(
            id = "stream_bipbop_hls",
            title = "Audiophile Mixing & Mastering Roundtable",
            channel = "Warm Tube Podcast",
            category = StreamCategory.PODCAST,
            durationLabel = "18:00",
            streamProtocolBadge = "HLS FMP4",
            audioSpecBadge = "24-BIT VOCAL",
            streamUrl = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerEscapes.jpg",
            fallbackDrawable = R.drawable.img_studio_hero_1796405860092
        ),
        VideoStreamItem(
            id = "stream_elephants_dream",
            title = "Midnight Modular Synth & Tape Loop",
            channel = "Analog Synth Collective",
            category = StreamCategory.MUSIK,
            durationLabel = "10:53",
            streamProtocolBadge = "HD STREAM",
            audioSpecBadge = "24-BIT HI-RES",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ElephantsDream.jpg",
            fallbackDrawable = R.drawable.img_concert_stage_1796405861181
        )
    )
}

@Composable
fun HomeSearchScreen(
    outputSpec: AudioOutputSpec,
    onSelectVideo: (VideoStreamItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(StreamCategory.SEMUA) }
    var showCustomUrlDialog by remember { mutableStateOf(false) }

    val filteredStreams = remember(searchQuery, selectedCategory) {
        CuratedStreamCatalog.items.filter { item ->
            val matchesCategory = selectedCategory == StreamCategory.SEMUA ||
                item.category == selectedCategory
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.channel.contains(q, ignoreCase = true) ||
                item.streamProtocolBadge.contains(q, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = StudioColors.BrushedTitaniumBg
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF191D26),
                            StudioColors.BrushedTitaniumBg,
                            Color(0xFF0E1015)
                        )
                    )
                )
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Studio Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = StudioColors.WarmAmberGlow,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = StudioColors.TextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusLedDot(
                                isLit = true,
                                litColor = if (outputSpec.isExternalDac) {
                                    StudioColors.DacLockEmerald
                                } else {
                                    StudioColors.IndicatorLedOrange
                                },
                                size = 7.dp
                            )
                            Text(
                                text = "${outputSpec.bitDepthLabel} • ${
                                    String.format(Locale.US, "%.1f kHz", outputSpec.sampleRateHz / 1000f)
                                } • ${outputSpec.deviceTypeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.WarmAmberGlow
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("open_custom_url_button")
                            .clickable { showCustomUrlDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = StudioColors.ConsoleChassis,
                        border = BorderStroke(1.dp, StudioColors.MetalHighlight)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddLink,
                                contentDescription = "Stream custom URL",
                                tint = StudioColors.WarmAmberGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "URL",
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioColors.WarmAmberGlow
                            )
                        }
                    }
                }

                // Instant Search Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("search_streams_input"),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search",
                            tint = StudioColors.WarmAmberGlow
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = StudioColors.TextSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = StudioColors.RecessedWell,
                        unfocusedContainerColor = StudioColors.RecessedWell,
                        focusedBorderColor = StudioColors.IndicatorLedOrange,
                        unfocusedBorderColor = StudioColors.MetalBezel,
                        focusedTextColor = StudioColors.TextPrimary,
                        unfocusedTextColor = StudioColors.TextPrimary,
                        cursorColor = StudioColors.WarmAmberGlow
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Category Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StreamCategory.entries.forEach { category ->
                        val isSelected = selectedCategory == category
                        Surface(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .testTag("category_chip_${category.name.lowercase()}")
                                .clickable { selectedCategory = category },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) {
                                Color(0xFF33240E)
                            } else {
                                StudioColors.ConsoleChassis
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) {
                                    StudioColors.IndicatorLedOrange
                                } else {
                                    StudioColors.MetalBezel
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isSelected) {
                                    StatusLedDot(
                                        isLit = true,
                                        litColor = StudioColors.IndicatorLedOrange,
                                        size = 6.dp
                                    )
                                }
                                Text(
                                    text = category.label,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                                    color = if (isSelected) {
                                        StudioColors.WarmAmberGlow
                                    } else {
                                        StudioColors.TextSecondary
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (filteredStreams.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VideoLibrary,
                                contentDescription = null,
                                tint = StudioColors.TextMuted,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "No matching video streams",
                                style = MaterialTheme.typography.titleLarge,
                                color = StudioColors.TextPrimary
                            )
                            Text(
                                text = "Try another keyword or clear your category filter.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioColors.TextSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    searchQuery = ""
                                    selectedCategory = StreamCategory.SEMUA
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioColors.IndicatorLedOrange,
                                    contentColor = Color.Black
                                )
                            ) {
                                Text("Reset Filters", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useTwoColumns = maxWidth >= 600.dp
                        if (useTwoColumns) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 4.dp,
                                    bottom = 24.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding()
                            ) {
                                items(filteredStreams, key = { it.id }) { stream ->
                                    VideoStreamCard(
                                        item = stream,
                                        onClick = { onSelectVideo(stream) }
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 4.dp,
                                    bottom = 24.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding()
                            ) {
                                items(filteredStreams, key = { it.id }) { stream ->
                                    VideoStreamCard(
                                        item = stream,
                                        onClick = { onSelectVideo(stream) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomUrlDialog) {
        CustomStreamUrlDialog(
            onDismiss = { showCustomUrlDialog = false },
            onPlayUrl = { url, title ->
                showCustomUrlDialog = false
                val formatBadge = when {
                    url.contains(".m3u8", ignoreCase = true) -> "HLS .M3U8"
                    url.contains(".mpd", ignoreCase = true) -> "DASH .MPD"
                    else -> "DIRECT STREAM"
                }
                onSelectVideo(
                    VideoStreamItem(
                        id = "custom_${url.hashCode()}",
                        title = title.ifBlank { "Custom Hi-Res Stream" },
                        channel = "External Network Feed",
                        category = StreamCategory.LIVE,
                        durationLabel = "STREAM",
                        streamProtocolBadge = formatBadge,
                        audioSpecBadge = "24-BIT DSP",
                        streamUrl = url.trim(),
                        thumbnailUrl = "",
                        fallbackDrawable = R.drawable.img_studio_hero_1796405860092,
                        isLive = url.contains(".m3u8", ignoreCase = true)
                    )
                )
            }
        )
    }
}

@Composable
private fun VideoStreamCard(
    item: VideoStreamItem,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .testTag("video_card_${item.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.ConsoleChassis,
        border = BorderStroke(1.dp, StudioColors.MetalBezel),
        tonalElevation = 2.dp
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(StudioColors.RecessedWell)
            ) {
                AsyncImage(
                    model = item.thumbnailUrl.ifBlank { item.fallbackDrawable },
                    contentDescription = item.title,
                    placeholder = painterResource(id = item.fallbackDrawable),
                    error = painterResource(id = item.fallbackDrawable),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Atmospheric gradient scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                )

                // Top-left Hi-Res Audio Badge
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC14171D),
                    border = BorderStroke(1.dp, StudioColors.WarmAmberGlow.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HighQuality,
                            contentDescription = null,
                            tint = StudioColors.WarmAmberGlow,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = item.audioSpecBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.WarmAmberGlow
                        )
                    }
                }

                // Top-right Protocol Badge
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC14171D),
                    border = BorderStroke(1.dp, StudioColors.MetalHighlight)
                ) {
                    Text(
                        text = item.streamProtocolBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Center Play Medallion
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xBB14171D))
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play ${item.title}",
                        tint = StudioColors.WarmAmberGlow,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Bottom-right Duration or LIVE badge
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = if (item.isLive) StudioColors.IndicatorLedOrange else Color(0xCC0E1015)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (item.isLive) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black)
                            )
                        }
                        Text(
                            text = item.durationLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (item.isLive) Color.Black else StudioColors.TextPrimary
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.channel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = StudioColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item.category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.IndicatorLedOrange
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomStreamUrlDialog(
    onDismiss: () -> Unit,
    onPlayUrl: (url: String, title: String) -> Unit
) {
    var urlText by remember { mutableStateOf("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8") }
    var titleText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.ConsoleChassis,
        titleContentColor = StudioColors.WarmAmberGlow,
        textContentColor = StudioColors.TextPrimary,
        title = {
            Text(
                text = "Stream Direct Video URL",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter an HTTPS HLS (.m3u8), DASH (.mpd), or MP4 video stream URL.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioColors.TextSecondary
                )
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    label = { Text("Stream URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StudioColors.IndicatorLedOrange,
                        unfocusedBorderColor = StudioColors.MetalBezel,
                        focusedTextColor = StudioColors.TextPrimary,
                        unfocusedTextColor = StudioColors.TextPrimary
                    )
                )
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("Session Title (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = StudioColors.IndicatorLedOrange,
                        unfocusedBorderColor = StudioColors.MetalBezel,
                        focusedTextColor = StudioColors.TextPrimary,
                        unfocusedTextColor = StudioColors.TextPrimary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onPlayUrl(urlText, titleText) },
                enabled = urlText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.IndicatorLedOrange,
                    contentColor = Color.Black
                )
            ) {
                Text("Stream", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = StudioColors.TextSecondary)
            }
        }
    )
}
