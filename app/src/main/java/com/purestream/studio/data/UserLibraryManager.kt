package com.purestream.studio.data

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.purestream.studio.network.VideoStreamItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists user search history (max 10), favorites, and watch history (max 30)
 * using SharedPreferences + Gson so library state survives app restarts.
 */
class UserLibraryManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
    private val gson = Gson()

    private val _searchHistory = MutableStateFlow(loadSearchHistory())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _favorites = MutableStateFlow(loadVideoList(KEY_FAVORITES))
    val favorites: StateFlow<List<VideoStreamItem>> = _favorites.asStateFlow()

    private val _watchHistory = MutableStateFlow(loadVideoList(KEY_WATCH_HISTORY))
    val watchHistory: StateFlow<List<VideoStreamItem>> = _watchHistory.asStateFlow()

    fun addSearchQuery(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.length < 2) return
        val updated = buildList {
            add(query)
            addAll(_searchHistory.value.filterNot { it.equals(query, ignoreCase = true) })
        }.take(MAX_SEARCH_HISTORY)
        _searchHistory.value = updated
        prefs.edit().putString(KEY_SEARCH_HISTORY, gson.toJson(updated)).apply()
    }

    fun removeSearchQuery(query: String) {
        val updated = _searchHistory.value.filterNot { it.equals(query, ignoreCase = true) }
        _searchHistory.value = updated
        prefs.edit().putString(KEY_SEARCH_HISTORY, gson.toJson(updated)).apply()
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        prefs.edit().remove(KEY_SEARCH_HISTORY).apply()
    }

    fun isFavorite(videoId: String): Boolean {
        return _favorites.value.any { it.id == videoId }
    }

    fun toggleFavorite(item: VideoStreamItem) {
        val current = _favorites.value
        val exists = current.any { it.id == item.id }
        val updated = if (exists) {
            current.filterNot { it.id == item.id }
        } else {
            listOf(item) + current
        }
        _favorites.value = updated
        prefs.edit().putString(KEY_FAVORITES, gson.toJson(updated)).apply()
    }

    fun recordWatchHistory(item: VideoStreamItem) {
        val updated = buildList {
            add(item)
            addAll(_watchHistory.value.filterNot { it.id == item.id })
        }.take(MAX_WATCH_HISTORY)
        _watchHistory.value = updated
        prefs.edit().putString(KEY_WATCH_HISTORY, gson.toJson(updated)).apply()
    }

    fun clearWatchHistory() {
        _watchHistory.value = emptyList()
        prefs.edit().remove(KEY_WATCH_HISTORY).apply()
    }

    private fun loadSearchHistory(): List<String> {
        val raw = prefs.getString(KEY_SEARCH_HISTORY, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson<List<String>>(raw, type).orEmpty()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun loadVideoList(key: String): List<VideoStreamItem> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<VideoStreamItem>>() {}.type
            gson.fromJson<List<VideoStreamItem>>(raw, type).orEmpty()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    companion object {
        private const val PREFS_NAME = "rspstream_user_library_prefs"
        private const val KEY_SEARCH_HISTORY = "purestream_search_history"
        private const val KEY_FAVORITES = "purestream_favorites"
        private const val KEY_WATCH_HISTORY = "purestream_watch_history"
        private const val MAX_SEARCH_HISTORY = 10
        private const val MAX_WATCH_HISTORY = 30
    }
}
