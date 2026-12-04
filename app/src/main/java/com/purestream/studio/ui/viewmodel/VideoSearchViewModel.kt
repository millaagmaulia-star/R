package com.purestream.studio.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    private var resolveJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                _searchQuery.debounce(450L),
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
        if (item.streamUrl.isNotBlank() && !item.isYouTubePiped) {
            onResolved(item)
            return
        }

        if (_resolvingVideoId.value == item.id) return

        resolveJob?.cancel()
        resolveJob = viewModelScope.launch {
            _resolvingVideoId.value = item.id
            _resolveErrorMessage.value = null
            try {
                val resolved = OpenYouTubeRepository.getStreams(item.videoId)
                _resolvingVideoId.value = null
                onResolved(
                    item.copy(
                        streamUrl = resolved.videoUrl,
                        audioStreamUrl = resolved.audioUrl,
                        resolutionLabel = resolved.resolutionLabel
                    )
                )
            } catch (t: Throwable) {
                _resolvingVideoId.value = null
                _resolveErrorMessage.value =
                    t.localizedMessage ?: "Failed to resolve stream URL. Please try another video."
            }
        }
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

            // Primary: Zero-key YouTube Search & Indonesian Trending via Piped multi-instance repository
            val pipedResult = runCatching {
                if (combinedQuery.isEmpty()) {
                    OpenYouTubeRepository.getTrending(region = "ID")
                } else {
                    OpenYouTubeRepository.search(combinedQuery)
                }
            }

            pipedResult.getOrNull()?.let { ytVideos ->
                if (ytVideos.isNotEmpty()) {
                    _uiState.value = VideoSearchUiState.Success(ytVideos)
                    return@launch
                }
            }

            // Secondary resilient fallback (Internet Archive MP4 + Wikimedia Commons + Open HD streams)
            val fallbackVideos = fetchOpenMediaFallback(query, combinedQuery, category)
            if (fallbackVideos.isNotEmpty() || query.isNotBlank()) {
                _uiState.value = VideoSearchUiState.Success(fallbackVideos)
            } else {
                _uiState.value = VideoSearchUiState.Error(
                    message = pipedResult.exceptionOrNull()?.localizedMessage
                        ?: "Unable to load online streams. Check your network connection and retry."
                )
            }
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
                val searchResp = archiveService.searchVideos(query = iaQuery, rows = 5)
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
                    limit = 12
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

        val matchingFeatured = if (rawQuery.isBlank() && category == StreamCategory.SEMUA) {
            OpenHdStreamCatalog.featured
        } else {
            OpenHdStreamCatalog.featured.filter { item ->
                rawQuery.isBlank() ||
                    item.title.contains(rawQuery, ignoreCase = true) ||
                    item.channel.contains(rawQuery, ignoreCase = true)
            }
        }

        (archiveResults + wikimediaResults + matchingFeatured).distinctBy {
            it.videoId.ifBlank { it.streamUrl }
        }
    }
}
