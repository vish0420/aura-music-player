package com.aura.player.library

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LibraryState(
    val tracks: List<Track> = emptyList(),
    val permissionDenied: Boolean = false,
    val favouriteIds: Set<Long> = emptySet(),
    val playlists: Map<String, Set<Long>> = emptyMap(),
)
class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MediaStoreLibrary(application.contentResolver)
    private val preferences = application.getSharedPreferences("aura_library", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(LibraryState(favouriteIds = favouritesFromDisk(), playlists = playlistsFromDisk()))
    val state = _state.asStateFlow()
    fun refresh() = viewModelScope.launch { _state.value = _state.value.copy(tracks = withContext(Dispatchers.IO) { repository.loadTracks() }, permissionDenied = false) }
    fun setPermissionDenied() { _state.value = _state.value.copy(permissionDenied = true) }
    fun toggleFavourite(trackId: Long) {
        val next = _state.value.favouriteIds.toMutableSet().apply { if (!add(trackId)) remove(trackId) }
        preferences.edit().putStringSet("favourites", next.map(Long::toString).toSet()).apply()
        _state.value = _state.value.copy(favouriteIds = next)
    }
    fun addToPlaylist(name: String, trackId: Long) {
        val cleanName = name.trim().take(48)
        if (cleanName.isBlank()) return
        val next = _state.value.playlists.toMutableMap()
        val ids = next[cleanName].orEmpty().toMutableSet().apply { add(trackId) }
        next[cleanName] = ids
        preferences.edit()
            .putStringSet("playlist_names", next.keys)
            .putStringSet("playlist_$cleanName", ids.map(Long::toString).toSet())
            .apply()
        _state.value = _state.value.copy(playlists = next)
    }
    private fun favouritesFromDisk() = preferences.getStringSet("favourites", emptySet()).orEmpty().mapNotNull(String::toLongOrNull).toSet()
    private fun playlistsFromDisk() = preferences.getStringSet("playlist_names", emptySet()).orEmpty().associateWith { name ->
        preferences.getStringSet("playlist_$name", emptySet()).orEmpty().mapNotNull(String::toLongOrNull).toSet()
    }
}
