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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.R
import com.purestream.studio.audio.AudioOutputSpec
import com.purestream.studio.data.UserLibraryManager
import com.purestream.studio.network.VideoStreamItem
import com.purestream.studio.ui.theme.BrushedTitaniumPanel
import com.purestream.studio.ui.theme.StatusLedDot
import com.purestream.studio.ui.theme.StudioColors
import com.purestream.studio.ui.viewmodel.StreamCategory
import com.purestream.studio.ui.viewmodel.VideoSearchUiState
import com.purestream.studio.ui.viewmodel.VideoSearchViewModel
import java.util.Locale

private enum class HomeTab(val label: String) {
    JELAJAH("Jelajah"),
    FAVORIT("Favorit"),
    RIWAYAT("Riwayat")
}

@Composable
fun HomeSearchScreen(
    outputSpec: AudioOutputSpec,
    userLibraryManager: UserLibraryManager,
    onSelectVideo: (VideoStreamItem) -> Unit,
    modifier: Modifier = Modifier,
    bottomOverlayPadding: Dp = 24.dp,
    searchViewModel: VideoSearchViewModel = viewModel()
) {
    val searchQuery by searchViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by searchViewModel.selectedCategory.collectAsStateWithLifecycle()
    val uiState by searchViewModel.uiState.collectAsStateWithLifecycle()
    val isLoadingMore by searchViewModel.isLoadingMore.collectAsStateWithLifecycle()
    val canLoadMore by searchViewModel.canLoadMore.collectAsStateWithLifecycle()

    val searchHistory by userLibraryManager.searchHistory.collectAsStateWithLifecycle()
    val favorites by userLibraryManager.favorites.collectAsStateWithLifecycle()
    val watchHistory by userLibraryManager.watchHistory.collectAsStateWithLifecycle()
    val favoriteIds = remember(favorites) { favorites.map { it.id }.toSet() }

    var activeTab by remember { mutableStateOf(HomeTab.JELAJAH) }
    val focusManager = LocalFocusManager.current

    // Persist search query into Search History once results succeed for a non-empty query
    LaunchedEffect(uiState, searchQuery) {
        if (uiState is VideoSearchUiState.Success && searchQuery.trim().length >= 2) {
            userLibraryManager.addSearchQuery(searchQuery.trim())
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
                // Analog Hi-Fi Studio Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                    String.format(
                                        Locale.US,
                                        "%.1f kHz",
                                        outputSpec.sampleRateHz / 1000f
                                    )
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioColors.WarmAmberGlow
                            )
                        }
                    }
                }

                // Top Navigation Tabs: Jelajah | Favorit | Riwayat
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HomeTab.entries.forEach { tab ->
                        val isSelected = activeTab == tab
                        val countBadge = when (tab) {
                            HomeTab.FAVORIT -> if (favorites.isNotEmpty()) " (${favorites.size})" else ""
                            HomeTab.RIWAYAT -> if (watchHistory.isNotEmpty()) " (${watchHistory.size})" else ""
                            HomeTab.JELAJAH -> ""
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("tab_${tab.name.lowercase()}")
                                .clickable { activeTab = tab },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) Color(0xFF33240E) else StudioColors.ConsoleChassis,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) StudioColors.IndicatorLedOrange else StudioColors.MetalBezel
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusLedDot(
                                    isLit = isSelected,
                                    litColor = StudioColors.IndicatorLedOrange,
                                    size = 6.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${tab.label}$countBadge",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                                    color = if (isSelected) {
                                        StudioColors.WarmAmberGlow
                                    } else {
                                        StudioColors.TextSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (activeTab) {
                    HomeTab.JELAJAH -> {
                        ExploreFeedContent(
                            searchQuery = searchQuery,
                            selectedCategory = selectedCategory,
                            uiState = uiState,
                            isLoadingMore = isLoadingMore,
                            canLoadMore = canLoadMore,
                            searchHistory = searchHistory,
                            favoriteIds = favoriteIds,
                            onQueryChange = searchViewModel::onSearchQueryChange,
                            onSearchSubmit = {
                                userLibraryManager.addSearchQuery(searchQuery)
                                focusManager.clearFocus()
                            },
                            onCategorySelect = searchViewModel::onCategorySelected,
                            onClickHistoryChip = { query ->
                                searchViewModel.onSearchQueryChange(query)
                                focusManager.clearFocus()
                            },
                            onRemoveHistoryItem = userLibraryManager::removeSearchQuery,
                            onClearAllHistory = userLibraryManager::clearSearchHistory,
                            onToggleFavorite = userLibraryManager::toggleFavorite,
                            onLoadMore = searchViewModel::loadMore,
                            onRetry = searchViewModel::retry,
                            onSelectVideo = onSelectVideo,
                            bottomOverlayPadding = bottomOverlayPadding
                        )
                    }

                    HomeTab.FAVORIT -> {
                        SavedVideosListContent(
                            videos = favorites,
                            favoriteIds = favoriteIds,
                            emptyTitle = "Belum Ada Video Favorit",
                            emptySubtitle = "Ketuk ikon hati pada kartu video atau di layar pemutar untuk menyimpan favorit.",
                            emptyIcon = Icons.Outlined.FavoriteBorder,
                            headerTitle = "VIDEO FAVORIT (${favorites.size})",
                            actionButtonText = null,
                            onActionClick = {},
                            onToggleFavorite = userLibraryManager::toggleFavorite,
                            onSelectVideo = onSelectVideo,
                            bottomOverlayPadding = bottomOverlayPadding
                        )
                    }

                    HomeTab.RIWAYAT -> {
                        SavedVideosListContent(
                            videos = watchHistory,
                            favoriteIds = favoriteIds,
                            emptyTitle = "Riwayat Tontonan Kosong",
                            emptySubtitle = "Video yang Anda putar akan otomatis tercatat di sini (maksimal 30 video).",
                            emptyIcon = Icons.Outlined.History,
                            headerTitle = "RIWAYAT TONTONAN (${watchHistory.size})",
                            actionButtonText = if (watchHistory.isNotEmpty()) "Hapus Riwayat" else null,
                            onActionClick = userLibraryManager::clearWatchHistory,
                            onToggleFavorite = userLibraryManager::toggleFavorite,
                            onSelectVideo = onSelectVideo,
                            bottomOverlayPadding = bottomOverlayPadding
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreFeedContent(
    searchQuery: String,
    selectedCategory: StreamCategory,
    uiState: VideoSearchUiState,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    searchHistory: List<String>,
    favoriteIds: Set<String>,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onCategorySelect: (StreamCategory) -> Unit,
    onClickHistoryChip: (String) -> Unit,
    onRemoveHistoryItem: (String) -> Unit,
    onClearAllHistory: () -> Unit,
    onToggleFavorite: (VideoStreamItem) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onSelectVideo: (VideoStreamItem) -> Unit,
    bottomOverlayPadding: Dp
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Direct MP4 Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onQueryChange,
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
                    contentDescription = "Search videos",
                    tint = StudioColors.WarmAmberGlow
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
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
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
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

        // Persistent Search History Chips (up to 10 recent unique queries)
        if (searchHistory.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = StudioColors.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "RIWAYAT PENCARIAN",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioColors.TextSecondary
                    )
                }

                Text(
                    text = "Hapus Semua",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = StudioColors.IndicatorLedOrange,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .testTag("clear_all_search_history_button")
                        .clickable { onClearAllHistory() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                searchHistory.forEach { pastQuery ->
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .testTag("search_history_chip_$pastQuery")
                            .clickable { onClickHistoryChip(pastQuery) },
                        shape = RoundedCornerShape(17.dp),
                        color = StudioColors.RecessedWell,
                        border = BorderStroke(1.dp, StudioColors.MetalHighlight)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 11.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = pastQuery,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = StudioColors.TextPrimary,
                                maxLines = 1
                            )
                            IconButton(
                                onClick = { onRemoveHistoryItem(pastQuery) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove $pastQuery",
                                    tint = StudioColors.TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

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
                        .clickable { onCategorySelect(category) },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) Color(0xFF33240E) else StudioColors.ConsoleChassis,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) StudioColors.IndicatorLedOrange else StudioColors.MetalBezel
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
                            color = if (isSelected) StudioColors.WarmAmberGlow else StudioColors.TextSecondary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (uiState) {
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
                            text = "LOADING OPEN HD .MP4 STREAMS...",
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
                                text = uiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onRetry,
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
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useTwoColumns = maxWidth >= 600.dp
                    if (useTwoColumns) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = bottomOverlayPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .navigationBarsPadding()
                        ) {
                            items(uiState.videos, key = { it.id }) { stream ->
                                VideoStreamCard(
                                    item = stream,
                                    isFavorite = stream.id in favoriteIds,
                                    onToggleFavorite = { onToggleFavorite(stream) },
                                    onClick = { onSelectVideo(stream) }
                                )
                            }

                            if (canLoadMore) {
                                item(span = { GridItemSpan(2) }) {
                                    LoadMoreFooterButton(
                                        isLoadingMore = isLoadingMore,
                                        onLoadMore = onLoadMore
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = bottomOverlayPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .navigationBarsPadding()
                        ) {
                            items(uiState.videos, key = { it.id }) { stream ->
                                VideoStreamCard(
                                    item = stream,
                                    isFavorite = stream.id in favoriteIds,
                                    onToggleFavorite = { onToggleFavorite(stream) },
                                    onClick = { onSelectVideo(stream) }
                                )
                            }

                            if (canLoadMore) {
                                item(key = "load_more_footer") {
                                    LoadMoreFooterButton(
                                        isLoadingMore = isLoadingMore,
                                        onLoadMore = onLoadMore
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

@Composable
private fun LoadMoreFooterButton(
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        OutlinedButton(
            onClick = onLoadMore,
            enabled = !isLoadingMore,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("load_more_videos_button"),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, StudioColors.IndicatorLedOrange),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color(0xFF281C0B),
                contentColor = StudioColors.WarmAmberGlow
            )
        ) {
            if (isLoadingMore) {
                CircularProgressIndicator(
                    color = StudioColors.WarmAmberGlow,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Memuat Video Berikutnya...",
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Muat Lebih Banyak Video",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SavedVideosListContent(
    videos: List<VideoStreamItem>,
    favoriteIds: Set<String>,
    emptyTitle: String,
    emptySubtitle: String,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector,
    headerTitle: String,
    actionButtonText: String?,
    onActionClick: () -> Unit,
    onToggleFavorite: (VideoStreamItem) -> Unit,
    onSelectVideo: (VideoStreamItem) -> Unit,
    bottomOverlayPadding: Dp
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = headerTitle,
                style = MaterialTheme.typography.labelMedium,
                color = StudioColors.TextSecondary
            )

            if (actionButtonText != null) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .testTag("clear_watch_history_button")
                        .clickable { onActionClick() },
                    shape = RoundedCornerShape(8.dp),
                    color = StudioColors.PeakRed.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StudioColors.PeakRed.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = null,
                            tint = StudioColors.PeakRed,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = actionButtonText,
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.PeakRed
                        )
                    }
                }
            }
        }

        if (videos.isEmpty()) {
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
                        imageVector = emptyIcon,
                        contentDescription = null,
                        tint = StudioColors.TextMuted,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = emptyTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = StudioColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = emptySubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = bottomOverlayPadding
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                items(videos, key = { it.id }) { stream ->
                    VideoStreamCard(
                        item = stream,
                        isFavorite = stream.id in favoriteIds,
                        onToggleFavorite = { onToggleFavorite(stream) },
                        onClick = { onSelectVideo(stream) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoStreamCard(
    item: VideoStreamItem,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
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

                // Top-left Source + Hi-Res Audio Badge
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
                            text = if (item.videoId.isBlank()) {
                                "${item.sourceLabel} • REAL-TIME DSP"
                            } else {
                                "${item.sourceLabel} • EMBED"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.WarmAmberGlow
                        )
                    }
                }

                // Top-right Favorite Heart Toggle + Resolution Badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xCC14171D),
                        border = BorderStroke(1.dp, StudioColors.MetalHighlight)
                    ) {
                        Text(
                            text = item.resolutionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .testTag("favorite_toggle_${item.id}")
                            .clickable(onClick = onToggleFavorite),
                        shape = CircleShape,
                        color = Color(0xCC14171D),
                        border = BorderStroke(
                            1.dp,
                            if (isFavorite) StudioColors.PeakRed else StudioColors.MetalHighlight
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFavorite) {
                                    Icons.Filled.Favorite
                                } else {
                                    Icons.Outlined.FavoriteBorder
                                },
                                contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                                tint = if (isFavorite) StudioColors.PeakRed else StudioColors.TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Center Play Medallion
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC14171D))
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

                // Bottom-right Duration Badge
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
