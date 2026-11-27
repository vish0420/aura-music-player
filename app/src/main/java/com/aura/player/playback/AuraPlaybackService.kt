package com.aura.player.playback

import android.content.Context
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.aura.player.settings.AudioEffectsManager
import com.aura.player.settings.AuraSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class AuraPlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioEffects = AudioEffectsManager()
    private val sleepPrefs by lazy { getSharedPreferences("aura_playback_session", Context.MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this).build()
        audioEffects.bindToSession(player.audioSessionId)
        val settings = AuraSettingsRepository(this)
        serviceScope.launch { settings.settings.collect(audioEffects::apply) }
        session = MediaSession.Builder(this, player).setId("AURA").build()
        serviceScope.launch {
            while (true) {
                val endAt = sleepPrefs.getLong(KEY_SLEEP_END, 0L)
                if (endAt > 0L && System.currentTimeMillis() >= endAt) {
                    player.pause()
                    sleepPrefs.edit().remove(KEY_SLEEP_END).apply()
                }
                kotlinx.coroutines.delay(1000L)
            }
        }
    }
    override fun onGetSession(controller: MediaSession.ControllerInfo): MediaSession? = session
    override fun onDestroy() {
        serviceScope.cancel()
        audioEffects.release()
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }

    private companion object {
        const val KEY_SLEEP_END = "sleep_end_at"
    }
}
