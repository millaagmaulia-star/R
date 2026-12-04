package com.purestream.studio.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purestream.studio.network.CuratedYouTubeCatalog
import com.purestream.studio.network.OpenHdStreamCatalog
import com.purestream.studio.network.OpenYouTubeRepository
import com.purestream.studio.network.RetrofitClient
import com.purestream.studio.network.VideoStreamItem
import com.purestream.studio.network.toVideoStreamItem
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

enum class StreamCategory(val label: String, val searchSuffix: String?) {
    SEMUA("Semua", null),
    MUSIK("Musik", "musik live acoustic"),
    KONSER("Konser", "live concert full"),
    ALAM("Alam", "4k nature relax"),
    TEKNOLOGI("Teknologi", "audio hifi review")
}

sealed interface VideoSearchUiState {
    data object Loading : VideoSearchUiState
    data class Success(val videos: List<VideoStreamItem>) : VideoSearchUiState
    data class Error(val message: String) : VideoSearchUiState
}

@OptIn(FlowPreview::class)
class VideoSearchViewModel : ViewModel() {

    private val wikimediaService = RetrofitClient.wikimediaVideoApiService
    private val archiveService = RetrofitClient.internetArchiveApiService

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(StreamCategory.SEMUA)
    val selectedCategory: StateFlow<StreamCategory> = _selectedCategory.asStateFlow()

    private val _uiState = MutableStateFlow<VideoSearchUiState>(VideoSearchUiState.Loading)
    val uiState: StateFlow<VideoSearchUiState> = _uiState.asStateFlow()

    private val _resolvingVideoId = MutableStateFlow<String?>(null)
    val resolvingVideoId: StateFlow<String?> = _resolvingVideoId.asStateFlow()

    private val _resolveErrorMessage = MutableStateFlow<String?>(null)
    val resolveErrorMessage: StateFlow<String?> = _resolveErrorMessage.asStateFlow()

    private var fetchJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                _searchQuery.debounce(400L),
                _selectedCategory
            ) { query, category ->
                query.trim() to category
            }
                .distinctUntilChanged()
                .collectLatest { (query, category) ->
                    fetchVideos(query, category)
                }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun onCategorySelected(category: StreamCategory) {
        _selectedCategory.value = category
    }

    fun clearResolveError() {
        _resolveErrorMessage.value = null
    }

    fun retry() {
        fetchVideos(_searchQuery.value.trim(), _selectedCategory.value)
    }

    fun resolveAndSelectVideo(
        item: VideoStreamItem,
        onResolved: (VideoStreamItem) -> Unit
    ) {
        // Any YouTube video opens directly in the official YouTube Embed player (zero 403 errors),
        // and open MP4/HLS streams open directly in ExoPlayer.
        if (item.videoId.isNotBlank() || item.streamUrl.isNotBlank()) {
            onResolved(item)
            return
        }

        _resolveErrorMessage.value = "Stream URL unavailable for this item."
    }

    private fun fetchVideos(query: String, category: StreamCategory) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            _uiState.value = VideoSearchUiState.Loading

            val combinedQuery = buildString {
                if (query.isNotEmpty()) append(query)
                if (category.searchSuffix != null) {
                    if (isNotEmpty()) append(" ")
                    append(category.searchSuffix)
                }
            }.trim()

            // Primary: Zero-key YouTube Search (ytInitialData / AllOrigins / Piped / Curated)
            val ytVideos = runCatching {
                if (combinedQuery.isEmpty()) {
                    OpenYouTubeRepository.getTrending(region = "ID")
                } else {
                    OpenYouTubeRepository.search(combinedQuery)
                }
            }.getOrElse { emptyList() }

            if (ytVideos.isNotEmpty()) {
                _uiState.value = VideoSearchUiState.Success(ytVideos)
                return@launch
            }

            // Secondary fallback: Open media + curated playable YouTube videos (never blank)
            val openFallback = fetchOpenMediaFallback(query, combinedQuery, category)
            val curated = CuratedYouTubeCatalog.searchOrFallback(query, category.searchSuffix)
            val merged = (curated + openFallback).distinctBy {
                it.videoId.ifBlank { it.streamUrl }
            }
            _uiState.value = VideoSearchUiState.Success(merged)
        }
    }

    private suspend fun fetchOpenMediaFallback(
        rawQuery: String,
        combinedQuery: String,
        category: StreamCategory
    ): List<VideoStreamItem> = coroutineScope {
        val searchTerm = combinedQuery.ifBlank { "concert music" }

        val archiveDeferred = async {
            try {
                val safeTerm = searchTerm.replace("\"", "").replace(":", " ").trim()
                val iaQuery = "mediatype:movies AND (format:h.264 OR format:MPEG4) AND ($safeTerm)"
                val searchResp = archiveService.searchVideos(query = iaQuery, rows = 4)
                searchResp.response?.docs.orEmpty().map { doc ->
                    async {
                        try {
                            val meta = archiveService.getItemMetadata(doc.identifier)
                            doc.toVideoStreamItem(meta)
                        } catch (_: Throwable) {
                            null
                        }
                    }
                }.awaitAll().filterNotNull()
            } catch (_: Throwable) {
                emptyList()
            }
        }

        val wikimediaDeferred = async {
            try {
                val response = wikimediaService.searchVideos(
                    searchQuery = "filetype:video $searchTerm",
                    limit = 8
                )
                response.query?.pages?.values
                    ?.mapNotNull { it.toVideoStreamItem() }
                    ?.filter { it.streamUrl.isNotBlank() }
                    .orEmpty()
            } catch (_: Throwable) {
                emptyList()
            }
        }

        val archiveResults = archiveDeferred.await()
        val wikimediaResults = wikimediaDeferred.await()

        val featured = if (rawQuery.isBlank() && category == StreamCategory.SEMUA) {
            OpenHdStreamCatalog.featured
        } else {
            emptyList()
        }

        (archiveResults + wikimediaResults + featured).distinctBy {
            it.videoId.ifBlank { it.streamUrl }
        }
    }
}
