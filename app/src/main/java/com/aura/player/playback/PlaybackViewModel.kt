package com.aura.player.playback

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aura.player.library.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.content.Context
import android.net.Uri

data class PlaybackState(
    val track: Track? = null,
    val trackAvailable: Boolean = true,
    val isPlaying: Boolean = false,
    val canSkipNext: Boolean = false,
    val canSkipPrevious: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val sleepRemainingMs: Long = 0,
    val ready: Boolean = false,
)

/**
 * UI-facing controller for the player owned by [AuraPlaybackService].
 *
 * The service remains the source of truth for playback. This class keeps a
 * Compose-friendly snapshot and sends user actions to the MediaController.
 */
class PlaybackViewModel(application: Application) : AndroidViewModel(application) {
    private val tracksById = mutableMapOf<String, Track>()
    private val _state = MutableStateFlow(PlaybackState())
    val state = _state.asStateFlow()
    private var controller: MediaController? = null
    private val prefs = application.getSharedPreferences("aura_playback_session", Context.MODE_PRIVATE)
    private var restoreAttempted = false
    private var pendingRestoreQueue: List<Track> = emptyList()
    private var restoringSession = false
    private var restoringPositionMs = 0L
    private var sleepEndAtMs = prefs.getLong(KEY_SLEEP_END, 0L)
    private var sleepRemainingMs = 0L

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (restoringSession && player.playbackState == Player.STATE_READY) {
                player.seekTo(restoringPositionMs)
                player.pause()
                restoringSession = false
            }
            if (!restoringSession) publish(player)
        }
    }

    init {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, AuraPlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            controller = runCatching { future.get() }.getOrNull()?.also { it.addListener(listener); publish(it); attemptRestore() }
        }, ContextCompat.getMainExecutor(app))
        viewModelScope.launch {
            while (true) {
                updateSleepTimer()
                controller?.let(::publish)
                delay(500)
            }
        }
    }

    fun play(track: Track, queue: List<Track>) {
        tracksById.clear()
        queue.forEach { tracksById[it.id.toString()] = it }
        controller?.let { player ->
            val items = queue.map(::mediaItem)
            player.setMediaItems(items, queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0), 0L)
            player.prepare()
            player.play()
        }
    }

    /** Registers the current library and restores the last session once, paused. */
    fun restore(queue: List<Track>) {
        if (restoreAttempted || queue.isEmpty()) return
        pendingRestoreQueue = queue
        attemptRestore()
    }

    private fun attemptRestore() {
        if (restoreAttempted || pendingRestoreQueue.isEmpty() || controller == null) return
        val savedUri = prefs.getString(KEY_URI, null) ?: return
        val savedId = prefs.getLong(KEY_ID, Long.MIN_VALUE)
        val track = pendingRestoreQueue.firstOrNull { it.uri.toString() == savedUri || it.id == savedId } ?: savedTrack()
        restoreAttempted = true
        if (track == null) return
        if (!isReadable(track.uri)) {
            _state.value = PlaybackState(
                track = track,
                trackAvailable = false,
                positionMs = savedPosition(),
                durationMs = prefs.getLong(KEY_DURATION, track.durationMs).coerceAtLeast(0L),
                sleepRemainingMs = sleepRemainingMs,
                ready = true,
            )
            return
        }
        val restoreQueue = if (pendingRestoreQueue.any { it.id == track.id }) pendingRestoreQueue else listOf(track)
        tracksById.clear()
        restoreQueue.forEach { tracksById[it.id.toString()] = it }
        val player = requireNotNull(controller)
        restoringPositionMs = savedPosition().coerceAtLeast(0L).coerceAtMost(track.durationMs.coerceAtLeast(0L))
        restoringSession = true
        _state.value = PlaybackState(
            track = track,
            positionMs = restoringPositionMs,
            durationMs = track.durationMs.coerceAtLeast(0L),
            sleepRemainingMs = sleepRemainingMs,
            ready = true,
        )
        player.setMediaItems(restoreQueue.map(::mediaItem), restoreQueue.indexOf(track), 0L)
        player.prepare()
        player.pause()
        if (player.playbackState == Player.STATE_READY) {
            player.seekTo(restoringPositionMs)
            restoringSession = false
            publish(player)
        }
    }

    private fun savedPosition(): Long = prefs.getLong(KEY_POSITION, 0L)

    private fun savedTrack(): Track? {
        val uri = prefs.getString(KEY_URI, null)?.let(Uri::parse) ?: return null
        return Track(
            id = prefs.getLong(KEY_ID, 0L),
            title = prefs.getString(KEY_TITLE, "Unknown title").orEmpty(),
            artist = prefs.getString(KEY_ARTIST, "Unknown artist").orEmpty(),
            album = prefs.getString(KEY_ALBUM, "Unknown album").orEmpty(),
            durationMs = prefs.getLong(KEY_DURATION, 0L),
            uri = uri,
            albumId = prefs.getLong(KEY_ALBUM_ID, 0L),
            artworkUri = prefs.getString(KEY_ARTWORK, null)?.let(Uri::parse),
        )
    }

    private fun isReadable(uri: Uri): Boolean = runCatching {
        getApplication<Application>().contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)

    fun togglePlayPause() { controller?.let { if (it.isPlaying) it.pause() else if (_state.value.trackAvailable) it.play() } }
    fun beginSeek() { controller?.pause() }
    fun seekTo(positionMs: Long, resume: Boolean = true) {
        controller?.let { player ->
            player.seekTo(positionMs.coerceAtLeast(0L))
            if (resume && player.currentMediaItem != null) player.play()
        }
    }
    fun next() { controller?.seekToNextMediaItem() }
    fun previous() { controller?.seekToPreviousMediaItem() }
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeatMode() { controller?.let { it.repeatMode = (it.repeatMode + 1) % 3 } }

    fun startSleepTimer(minutes: Int) {
        sleepEndAtMs = System.currentTimeMillis() + minutes * 60_000L
        prefs.edit().putLong(KEY_SLEEP_END, sleepEndAtMs).apply()
        updateSleepTimer()
    }

    fun cancelSleepTimer() {
        sleepEndAtMs = 0L
        sleepRemainingMs = 0L
        prefs.edit().remove(KEY_SLEEP_END).apply()
        controller?.let(::publish)
    }

    private fun updateSleepTimer() {
        if (sleepEndAtMs <= 0L) return
        sleepRemainingMs = (sleepEndAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
        if (sleepRemainingMs == 0L) {
            sleepEndAtMs = 0L
            prefs.edit().remove(KEY_SLEEP_END).apply()
            prefs.edit().remove(KEY_SLEEP_END).apply()
            controller?.let(::publish)
        }
    }

    private fun publish(player: Player) {
        if (restoringSession) return
        val currentTrack = tracksById[player.currentMediaItem?.mediaId] ?: _state.value.track
        val duration = player.duration.takeIf { it > 0 } ?: currentTrack?.durationMs ?: 0
        val current = currentTrack
        if (current != null) {
            prefs.edit()
                .putLong(KEY_ID, current.id)
                .putString(KEY_URI, current.uri.toString())
                .putString(KEY_TITLE, current.title)
                .putString(KEY_ARTIST, current.artist)
                .putString(KEY_ALBUM, current.album)
                .putLong(KEY_DURATION, duration)
                .putLong(KEY_ALBUM_ID, current.albumId)
                .putString(KEY_ARTWORK, current.artworkUri?.toString())
                .putLong(KEY_POSITION, player.currentPosition.coerceAtLeast(0L))
                .putBoolean(KEY_IS_PLAYING, player.isPlaying)
                .putLong(KEY_UPDATED_AT, System.currentTimeMillis())
                .apply()
        }
        _state.value = PlaybackState(
            track = currentTrack,
            trackAvailable = currentTrack == null || player.currentMediaItem != null,
            isPlaying = player.isPlaying,
            canSkipNext = player.hasNextMediaItem(),
            canSkipPrevious = player.hasPreviousMediaItem(),
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            positionMs = player.currentPosition.coerceAtLeast(0),
            durationMs = duration,
            sleepRemainingMs = sleepRemainingMs,
            ready = true,
        )
    }

    private fun mediaItem(track: Track): MediaItem = MediaItem.Builder()
        .setMediaId(track.id.toString())
        .setUri(track.uri)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album).build())
        .build()

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()
        super.onCleared()
    }

    private companion object {
        const val KEY_ID = "track_id"
        const val KEY_URI = "track_uri"
        const val KEY_TITLE = "track_title"
        const val KEY_ARTIST = "track_artist"
        const val KEY_ALBUM = "track_album"
        const val KEY_DURATION = "track_duration"
        const val KEY_ALBUM_ID = "track_album_id"
        const val KEY_ARTWORK = "track_artwork"
        const val KEY_POSITION = "position_ms"
        const val KEY_IS_PLAYING = "is_playing"
        const val KEY_UPDATED_AT = "updated_at"
        const val KEY_SLEEP_END = "sleep_end_at"
    }
}
