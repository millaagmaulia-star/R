package com.purestream.studio.ui.screens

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.R
import com.purestream.studio.audio.AudioOutputSpec
import com.purestream.studio.network.VideoStreamItem
import com.purestream.studio.ui.theme.BrushedTitaniumPanel
import com.purestream.studio.ui.theme.StatusLedDot
import com.purestream.studio.ui.theme.StudioColors
import com.purestream.studio.ui.viewmodel.StreamCategory
import com.purestream.studio.ui.viewmodel.VideoSearchUiState
import com.purestream.studio.ui.viewmodel.VideoSearchViewModel
import java.util.Locale

@Composable
fun HomeSearchScreen(
    outputSpec: AudioOutputSpec,
    onSelectVideo: (VideoStreamItem) -> Unit,
    modifier: Modifier = Modifier,
    searchViewModel: VideoSearchViewModel = viewModel()
) {
    val searchQuery by searchViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by searchViewModel.selectedCategory.collectAsStateWithLifecycle()
    val uiState by searchViewModel.uiState.collectAsStateWithLifecycle()
    val resolvingVideoId by searchViewModel.resolvingVideoId.collectAsStateWithLifecycle()
    val resolveErrorMessage by searchViewModel.resolveErrorMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(resolveErrorMessage) {
        val msg = resolveErrorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        searchViewModel.clearResolveError()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = StudioColors.BrushedTitaniumBg,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = StudioColors.ConsoleChassis,
                    contentColor = StudioColors.WarmAmberGlow
                )
            }
        }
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
                // Analog Hi-Fi Studio Header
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
                        Text(
                            text = stringResource(R.string.home_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextSecondary
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StudioColors.ConsoleChassis,
                        border = BorderStroke(1.dp, StudioColors.MetalHighlight)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
                                text = "${outputSpec.bitDepthLabel} / ${
                                    String.format(Locale.US, "%.1f kHz", outputSpec.sampleRateHz / 1000f)
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.WarmAmberGlow
                            )
                        }
                    }
                }

                // Real-time YouTube Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = searchViewModel::onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("search_streams_input"),
                    placeholder = {
                        Text(
                            text = "Search YouTube videos, music, concerts...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search videos",
                            tint = StudioColors.WarmAmberGlow
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchViewModel.onSearchQueryChange("") },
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

                // Category Filter Chips (Semua, Musik, Konser, Alam, Teknologi)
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
                                .clickable { searchViewModel.onCategorySelected(category) },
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

                when (val state = uiState) {
                    is VideoSearchUiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = StudioColors.WarmAmberGlow,
                                    strokeWidth = 3.dp
                                )
                                Text(
                                    text = "LOADING HD VIDEO STREAMS...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioColors.WarmAmberGlow
                                )
                            }
                        }
                    }

                    is VideoSearchUiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BrushedTitaniumPanel(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudOff,
                                        contentDescription = null,
                                        tint = StudioColors.IndicatorLedOrange,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = "Unable to Fetch Streams",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = StudioColors.WarmAmberGlow,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = StudioColors.TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = searchViewModel::retry,
                                        modifier = Modifier.testTag("retry_search_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StudioColors.IndicatorLedOrange,
                                            contentColor = Color.Black
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Retry", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    is VideoSearchUiState.Success -> {
                        if (state.videos.isEmpty()) {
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
                                        text = "No matching HD streams found",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = StudioColors.TextPrimary
                                    )
                                    Text(
                                        text = "Try another search keyword or switch categories.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = StudioColors.TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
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
                                        items(state.videos, key = { it.id }) { stream ->
                                            VideoStreamCard(
                                                item = stream,
                                                isResolving = resolvingVideoId == stream.id,
                                                onClick = {
                                                    searchViewModel.resolveAndSelectVideo(
                                                        item = stream,
                                                        onResolved = onSelectVideo
                                                    )
                                                }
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
                                        items(state.videos, key = { it.id }) { stream ->
                                            VideoStreamCard(
                                                item = stream,
                                                isResolving = resolvingVideoId == stream.id,
                                                onClick = {
                                                    searchViewModel.resolveAndSelectVideo(
                                                        item = stream,
                                                        onResolved = onSelectVideo
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoStreamCard(
    item: VideoStreamItem,
    isResolving: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .testTag("video_card_${item.id}")
            .clickable(enabled = !isResolving, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.ConsoleChassis,
        border = BorderStroke(
            1.dp,
            if (isResolving) StudioColors.IndicatorLedOrange else StudioColors.MetalBezel
        ),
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
                    model = item.thumbnailUrl,
                    contentDescription = item.title,
                    placeholder = painterResource(id = R.drawable.img_studio_hero_1796405860092),
                    error = painterResource(id = R.drawable.img_studio_hero_1796405860092),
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
                    border = BorderStroke(1.dp, StudioColors.WarmAmberGlow.copy(alpha = 0.55f))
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

                // Top-right Resolution Badge
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xCC14171D),
                    border = BorderStroke(1.dp, StudioColors.MetalHighlight)
                ) {
                    Text(
                        text = item.resolutionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Center Play Medallion / Stream Resolving Spinner
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC14171D))
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isResolving) {
                        CircularProgressIndicator(
                            color = StudioColors.WarmAmberGlow,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play ${item.title}",
                            tint = StudioColors.WarmAmberGlow,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Bottom-right Duration Badge (MM:SS)
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xCC0E1015)
                ) {
                    Text(
                        text = item.durationLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = StudioColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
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
                Text(
                    text = item.channel,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = StudioColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
