package com.aura.player.settings

import android.app.Application
import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SortMode(val label: String) {
    NEWEST("Newest date first"),
    OLDEST("Oldest date first"),
    LARGEST("Largest first"),
    SMALLEST("Smallest first"),
    TITLE_ASC("Name A → Z"),
    TITLE_DESC("Name Z → A"),
}

enum class LibraryViewMode { LIST, GRID }
enum class ThemeMode { DARK_AURORA, LIGHT_PEARL, SEASONAL }
enum class EqualizerPreset(val label: String) {
    BALANCED("AURA Balanced"), BASS_BOOST("Bass Boost"), CLASSICAL("Classical"),
    DANCE("Dance"), JAZZ("Jazz"), POP("Pop"), ROCK("Rock"), VOCAL("Vocal"), CUSTOM("Custom"),
}

data class AuraSettings(
    val userName: String = "Riya",
    val avatarUri: String? = null,
    val sortMode: SortMode = SortMode.NEWEST,
    val viewMode: LibraryViewMode = LibraryViewMode.LIST,
    val themeMode: ThemeMode = ThemeMode.DARK_AURORA,
    val showLyrics: Boolean = true,
    val preferSyncedLyrics: Boolean = true,
    val bassBoost: Int = 0,
    val loudnessGainMb: Int = 0,
    val equalizerPreset: EqualizerPreset = EqualizerPreset.BALANCED,
    val equalizerBands: List<Int> = listOf(0, 0, 0, 0, 0),
)

class AuraSettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("aura_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings = _settings.asStateFlow()

    fun update(change: (AuraSettings) -> AuraSettings) {
        _settings.value = change(_settings.value).also(::save)
    }

    private fun load() = AuraSettings(
        userName = prefs.getString("user_name", "Riya").orEmpty().ifBlank { "Riya" },
        avatarUri = prefs.getString("avatar_uri", null),
        sortMode = prefs.enum("sort_mode", SortMode.NEWEST),
        viewMode = prefs.enum("view_mode", LibraryViewMode.LIST),
        themeMode = prefs.enum("theme_mode", ThemeMode.DARK_AURORA),
        showLyrics = prefs.getBoolean("show_lyrics", true),
        preferSyncedLyrics = prefs.getBoolean("prefer_synced_lyrics", true),
        bassBoost = prefs.getInt("bass_boost", 0),
        loudnessGainMb = prefs.getInt("loudness_gain", 0),
        equalizerPreset = prefs.enum("equalizer_preset", EqualizerPreset.BALANCED),
        equalizerBands = prefs.getString("equalizer_bands", "0,0,0,0,0")!!.split(',').mapNotNull { it.toIntOrNull() }.let { if (it.size == 5) it else listOf(0, 0, 0, 0, 0) },
    )

    private fun save(value: AuraSettings) = prefs.edit()
        .putString("user_name", value.userName)
        .putString("avatar_uri", value.avatarUri)
        .putString("sort_mode", value.sortMode.name)
        .putString("view_mode", value.viewMode.name)
        .putString("theme_mode", value.themeMode.name)
        .putBoolean("show_lyrics", value.showLyrics)
        .putBoolean("prefer_synced_lyrics", value.preferSyncedLyrics)
        .putInt("bass_boost", value.bassBoost)
        .putInt("loudness_gain", value.loudnessGainMb)
        .putString("equalizer_preset", value.equalizerPreset.name)
        .putString("equalizer_bands", value.equalizerBands.joinToString(","))
        .apply()

    private inline fun <reified T : Enum<T>> android.content.SharedPreferences.enum(key: String, fallback: T): T =
        getString(key, fallback.name)?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: fallback
}

/** Applies only standard Android effects to AURA's own audio session; system effects stay untouched. */
class AudioEffectsManager {
    private var sessionId = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var latest = AuraSettings()

    fun bindToSession(newSessionId: Int) {
        if (sessionId == newSessionId) return
        release()
        sessionId = newSessionId
        apply(latest)
    }

    fun apply(settings: AuraSettings) {
        latest = settings
        if (sessionId == 0) return
        equalizer = equalizer ?: runCatching { Equalizer(0, sessionId) }.getOrNull()
        bassBoost = bassBoost ?: runCatching { BassBoost(0, sessionId) }.getOrNull()
        loudnessEnhancer = loudnessEnhancer ?: runCatching { LoudnessEnhancer(sessionId) }.getOrNull()

        bassBoost?.let { effect -> runCatching {
            effect.enabled = settings.bassBoost > 0
            if (effect.enabled) effect.setStrength((settings.bassBoost * 10).coerceIn(0, 1000).toShort())
        } }
        loudnessEnhancer?.let { effect -> runCatching {
            effect.enabled = settings.loudnessGainMb > 0
            if (effect.enabled) effect.setTargetGain(settings.loudnessGainMb.coerceIn(0, 1200))
        } }
        equalizer?.let { effect -> runCatching {
            effect.enabled = true
            val preset = presetBands(settings.equalizerPreset, settings.equalizerBands)
            val range = effect.bandLevelRange
            val limit = effect.numberOfBands.toInt().coerceAtMost(preset.size)
            repeat(limit) { index ->
                val millibels = (preset[index] * 100).coerceIn(range[0].toInt(), range[1].toInt())
                effect.setBandLevel(index.toShort(), millibels.toShort())
            }
        } }
    }

    private fun presetBands(preset: EqualizerPreset, custom: List<Int>) = when (preset) {
        EqualizerPreset.BALANCED -> listOf(0, 0, 0, 0, 0)
        EqualizerPreset.BASS_BOOST -> listOf(6, 5, 2, 0, 0)
        EqualizerPreset.CLASSICAL -> listOf(3, 1, 0, 3, 4)
        EqualizerPreset.DANCE -> listOf(5, 3, 0, 4, 5)
        EqualizerPreset.JAZZ -> listOf(3, 2, 0, 2, 3)
        EqualizerPreset.POP -> listOf(-1, 2, 4, 2, -1)
        EqualizerPreset.ROCK -> listOf(4, 2, -1, 2, 4)
        EqualizerPreset.VOCAL -> listOf(-2, 0, 4, 3, 1)
        EqualizerPreset.CUSTOM -> custom
    }

    fun release() {
        equalizer?.release(); equalizer = null
        bassBoost?.release(); bassBoost = null
        loudnessEnhancer?.release(); loudnessEnhancer = null
        sessionId = 0
    }
}

class AuraSettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AuraSettingsRepository(application)
    val state = repository.settings

    fun updateUserName(name: String) = repository.update { it.copy(userName = name.ifBlank { "Riya" }) }
    fun updateAvatar(uri: String?) = repository.update { it.copy(avatarUri = uri) }
    fun setSort(mode: SortMode) = repository.update { it.copy(sortMode = mode) }
    fun setViewMode(mode: LibraryViewMode) = repository.update { it.copy(viewMode = mode) }
    fun setTheme(mode: ThemeMode) = repository.update { it.copy(themeMode = mode) }
    fun setShowLyrics(value: Boolean) = repository.update { it.copy(showLyrics = value) }
    fun setPreferSyncedLyrics(value: Boolean) = repository.update { it.copy(preferSyncedLyrics = value) }
    fun setBassBoost(value: Int) = repository.update { it.copy(bassBoost = value.coerceIn(0, 100)) }
    fun setLoudness(value: Int) = repository.update { it.copy(loudnessGainMb = value.coerceIn(0, 1200)) }
    fun setPreset(value: EqualizerPreset) = repository.update { it.copy(equalizerPreset = value) }
    fun setBand(index: Int, value: Int) = repository.update { current ->
        val bands = current.equalizerBands.toMutableList()
        if (index in bands.indices) {
            bands[index] = value.coerceIn(-12, 12)
        }
        current.copy(
            equalizerPreset = EqualizerPreset.CUSTOM,
            equalizerBands = bands,
        )
    }
}
