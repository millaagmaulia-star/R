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

enum class StreamCategory(val label: String, val queryTerm: String?) {
    SEMUA("Semua", null),
    MUSIK("Musik", "acoustic music live"),
    KONSER("Konser", "concert live music"),
    ALAM("Alam", "nature 4k relax"),
    TEKNOLOGI("Teknologi", "audio studio synthesizer")
}

sealed interface VideoSearchUiState {
    data object Loading : VideoSearchUiState
    data class Success(val videos: List<VideoStreamItem>) : VideoSearchUiState
    data class Error(val message: String) : VideoSearchUiState
}

@OptIn(FlowPreview::class)
class VideoSearchViewModel : ViewModel() {

    private val archiveService = RetrofitClient.internetArchiveApiService
    private val wikimediaService = RetrofitClient.wikimediaVideoApiService

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(StreamCategory.SEMUA)
    val selectedCategory: StateFlow<StreamCategory> = _selectedCategory.asStateFlow()

    private val _uiState = MutableStateFlow<VideoSearchUiState>(VideoSearchUiState.Loading)
    val uiState: StateFlow<VideoSearchUiState> = _uiState.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _canLoadMore = MutableStateFlow(true)
    val canLoadMore: StateFlow<Boolean> = _canLoadMore.asStateFlow()

    private var fetchJob: Job? = null
    private var loadMoreJob: Job? = null

    private var currentArchivePage: Int = 1
    private var currentWikimediaOffset: Int = 0
    private var activeSearchTerm: String = ""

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
                    resetAndFetch(query, category)
                }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun onCategorySelected(category: StreamCategory) {
        _selectedCategory.value = category
    }

    fun retry() {
        resetAndFetch(_searchQuery.value.trim(), _selectedCategory.value)
    }

    fun loadMore() {
        if (_isLoadingMore.value || !_canLoadMore.value) return
        val currentVideos = (_uiState.value as? VideoSearchUiState.Success)?.videos ?: return

        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            _isLoadingMore.value = true
            val nextPage = currentArchivePage + 1
            val nextWmOffset = currentWikimediaOffset + 15

            val nextBatch = fetchPage(
                rawQuery = activeSearchTerm,
                archivePage = nextPage,
                wikimediaOffset = nextWmOffset
            )

            currentArchivePage = nextPage
            currentWikimediaOffset = nextWmOffset

            if (nextBatch.isEmpty()) {
                _canLoadMore.value = false
            } else {
                val merged = (currentVideos + nextBatch).distinctBy {
                    it.videoId.ifBlank { it.streamUrl }
                }
                _canLoadMore.value = merged.size > currentVideos.size
                _uiState.value = VideoSearchUiState.Success(merged)
            }
            _isLoadingMore.value = false
        }
    }

    private fun resetAndFetch(query: String, category: StreamCategory) {
        fetchJob?.cancel()
        loadMoreJob?.cancel()
        _isLoadingMore.value = false

        fetchJob = viewModelScope.launch {
            _uiState.value = VideoSearchUiState.Loading
            currentArchivePage = 1
            currentWikimediaOffset = 0
            _canLoadMore.value = true

            val combinedQuery = buildString {
                if (query.isNotEmpty()) append(query)
                if (category.queryTerm != null) {
                    if (isNotEmpty()) append(" ")
                    append(category.queryTerm)
                }
            }.trim()

            activeSearchTerm = combinedQuery

            val firstPage = fetchPage(
                rawQuery = combinedQuery,
                archivePage = 1,
                wikimediaOffset = 0
            )

            if (firstPage.isNotEmpty()) {
                _uiState.value = VideoSearchUiState.Success(firstPage)
            } else {
                _canLoadMore.value = false
                _uiState.value = VideoSearchUiState.Success(
                    OpenHdStreamCatalog.featured + CuratedYouTubeCatalog.searchOrFallback(combinedQuery)
                )
            }
        }
    }

    private suspend fun fetchPage(
        rawQuery: String,
        archivePage: Int,
        wikimediaOffset: Int
    ): List<VideoStreamItem> = coroutineScope {
        val searchTerm = rawQuery.ifBlank { DEFAULT_STARTUP_QUERY }

        val archiveDeferred = async {
            try {
                val safeTerm = searchTerm
                    .replace("\"", "")
                    .replace(":", " ")
                    .trim()
                val iaQuery = "($safeTerm) AND mediatype:(movies) AND format:(MPEG4)"
                val searchResp = archiveService.searchVideos(
                    query = iaQuery,
                    rows = 12,
                    page = archivePage
                )
                searchResp.response?.docs.orEmpty().map { doc ->
                    async {
                        try {
                            val filesResp = archiveService.getItemFiles(doc.identifier)
                            doc.toVideoStreamItem(filesResp)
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
                    limit = 10,
                    offset = wikimediaOffset
                )
                response.query?.pages?.values
                    ?.mapNotNull { it.toVideoStreamItem() }
                    ?.filter { it.streamUrl.isNotBlank() }
                    .orEmpty()
            } catch (_: Throwable) {
                emptyList()
            }
        }

        val youtubeDeferred = async {
            try {
                when {
                    archivePage == 1 && rawQuery.isBlank() -> {
                        OpenYouTubeRepository.getTrending(region = "ID")
                    }
                    archivePage == 1 -> {
                        OpenYouTubeRepository.search(searchTerm)
                    }
                    archivePage == 2 -> {
                        OpenYouTubeRepository.search("$searchTerm live")
                    }
                    else -> {
                        OpenYouTubeRepository.search("$searchTerm official")
                    }
                }
            } catch (_: Throwable) {
                if (archivePage == 1) CuratedYouTubeCatalog.searchOrFallback(rawQuery) else emptyList()
            }
        }

        val archiveResults = archiveDeferred.await()
        val wikimediaResults = wikimediaDeferred.await()
        val ytResults = youtubeDeferred.await()

        val directMp4Streams = buildList {
            addAll(archiveResults)
            addAll(wikimediaResults)
            if (archivePage == 1 && (rawQuery.isBlank() || (archiveResults.isEmpty() && wikimediaResults.isEmpty()))) {
                addAll(OpenHdStreamCatalog.featured)
            }
        }

        (directMp4Streams + ytResults).distinctBy {
            it.videoId.ifBlank { it.streamUrl }
        }
    }

    companion object {
        private const val DEFAULT_STARTUP_QUERY = "concert live music"
    }
}
