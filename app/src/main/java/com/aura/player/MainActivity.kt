package com.aura.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.app.Activity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Calendar
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aura.player.library.LibraryState
import com.aura.player.library.LibraryViewModel
import com.aura.player.library.Track
import com.aura.player.playback.PlaybackState
import com.aura.player.playback.PlaybackViewModel
import com.aura.player.settings.AuraSettings
import com.aura.player.settings.AuraSettingsViewModel
import com.aura.player.settings.EqualizerPreset
import com.aura.player.settings.LibraryViewMode
import com.aura.player.settings.SortMode
import com.aura.player.settings.ThemeMode
import com.aura.player.ui.AuraTheme
import android.widget.ImageView

private const val SCREEN_HOME = "home"
private const val SCREEN_SEARCH = "search"
private const val SCREEN_LIBRARY = "library"
private const val SCREEN_PLAYER = "player"
private const val SCREEN_SETTINGS = "settings"
private const val DETAIL_EFFECTS = "effects"
private const val DETAIL_EQUALIZER = "equalizer"
private const val DETAIL_THEMES = "themes"
private const val DETAIL_LYRICS = "lyrics"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent { AuraRoot() }
    }
}

@Composable
private fun AuraRoot(settingsViewModel: AuraSettingsViewModel = viewModel()) {
    val settings by settingsViewModel.state.collectAsStateWithLifecycle()
    AuraTheme(settings.themeMode) {
        val activity = LocalContext.current as? Activity
        val background = MaterialTheme.colorScheme.background.toArgb()
        SideEffect {
            activity?.let { current ->
                current.window.statusBarColor = background
                current.window.navigationBarColor = background
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) current.window.isNavigationBarContrastEnforced = false
                val controller = androidx.core.view.WindowCompat.getInsetsController(current.window, current.window.decorView)
                val lightIcons = settings.themeMode == ThemeMode.LIGHT_PEARL
                controller.isAppearanceLightStatusBars = lightIcons
                controller.isAppearanceLightNavigationBars = lightIcons
            }
        }
        AuraApp(settingsViewModel, settings)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuraApp(
    settingsViewModel: AuraSettingsViewModel,
    settings: AuraSettings,
    libraryViewModel: LibraryViewModel = viewModel(),
    playback: PlaybackViewModel = viewModel(),
) {
    val library by libraryViewModel.state.collectAsStateWithLifecycle()
    val playerState by playback.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val musicPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) libraryViewModel.refresh() else libraryViewModel.setPermissionDenied() }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        settingsViewModel.updateAvatar(uri.toString())
    }
    val allowed = ContextCompat.checkSelfPermission(context, musicPermission) == PackageManager.PERMISSION_GRANTED
    var screen: String by rememberSaveable { mutableStateOf(SCREEN_HOME) }
    var detail: String? by rememberSaveable { mutableStateOf<String?>(null) }
    var sortSheetOpen by rememberSaveable { mutableStateOf(false) }
    var sleepDialogOpen by rememberSaveable { mutableStateOf(false) }
    var customSleepMinutes by rememberSaveable { mutableStateOf("") }
    var playlistTrack by remember { mutableStateOf<Track?>(null) }
    var greeting by remember { mutableStateOf(greetingForNow()) }

    LaunchedEffect(allowed) { if (allowed) libraryViewModel.refresh() }
    LaunchedEffect(library.tracks) { playback.restore(library.tracks) }
    LaunchedEffect(Unit) {
        while (true) {
            greeting = greetingForNow()
            delay(60_000L)
        }
    }
    BackHandler(enabled = detail != null || screen == SCREEN_SETTINGS || screen == SCREEN_PLAYER) {
        when {
            detail != null -> detail = null
            screen == SCREEN_PLAYER -> screen = SCREEN_HOME
            else -> screen = SCREEN_HOME
        }
    }

    val play: (Track) -> Unit = { track -> playback.play(track, library.tracks) }
    ScaffoldShell(
        screen = screen,
        settings = settings,
        player = playerState,
        onScreen = { screen = it; detail = null },
        onAvatar = { screen = SCREEN_SETTINGS; detail = null },
        onExpandPlayer = { screen = SCREEN_PLAYER },
        onPlayPause = playback::togglePlayPause,
        onPrevious = playback::previous,
        onNext = playback::next,
    ) { padding ->
        when {
                detail != null -> SettingsDetail(
                    detail = requireNotNull(detail),
                    settings = settings,
                    onBack = { detail = null },
                    onBass = settingsViewModel::setBassBoost,
                    onLoudness = settingsViewModel::setLoudness,
                    onPreset = settingsViewModel::setPreset,
                    onBand = settingsViewModel::setBand,
                    onTheme = settingsViewModel::setTheme,
                    onShowLyrics = settingsViewModel::setShowLyrics,
                    onPreferLrc = settingsViewModel::setPreferSyncedLyrics,
                    modifier = Modifier.padding(padding),
                )
                screen == SCREEN_HOME -> HomeContent(
                    tracks = sortedTracks(library.tracks, settings.sortMode),
                    greeting = greeting,
                    favourites = library.favouriteIds,
                    allowed = allowed,
                    viewMode = settings.viewMode,
                    onRequest = { permission.launch(musicPermission) },
                    onPlay = play,
                    onFavourite = libraryViewModel::toggleFavourite,
                    onSort = { sortSheetOpen = true },
                    onViewMode = { settingsViewModel.setViewMode(if (settings.viewMode == LibraryViewMode.LIST) LibraryViewMode.GRID else LibraryViewMode.LIST) },
                    modifier = Modifier.padding(padding),
                )
                screen == SCREEN_LIBRARY -> LibraryContent(
                    library = library,
                    onPlay = play,
                    onFavourite = libraryViewModel::toggleFavourite,
                    modifier = Modifier.padding(padding),
                )
                screen == SCREEN_SEARCH -> SearchContent(
                    tracks = sortedTracks(library.tracks, settings.sortMode),
                    favourites = library.favouriteIds,
                    onPlay = play,
                    onFavourite = libraryViewModel::toggleFavourite,
                    modifier = Modifier.padding(padding),
                )
                screen == SCREEN_PLAYER -> PlayerControlCenter(
                    player = playerState,
                    isFavourite = playerState.track?.id in library.favouriteIds,
                    onTogglePlay = playback::togglePlayPause,
                    onPrevious = playback::previous,
                    onNext = playback::next,
                    onShuffle = playback::toggleShuffle,
                    onRepeat = playback::cycleRepeatMode,
                    onFavourite = { playerState.track?.let { libraryViewModel.toggleFavourite(it.id) } },
                    onAudioEffects = { screen = SCREEN_SETTINGS; detail = DETAIL_EFFECTS },
                    onAddToPlaylist = { playerState.track?.let { playlistTrack = it } },
                    onSleepTimer = { sleepDialogOpen = true },
                    onCancelSleepTimer = playback::cancelSleepTimer,
                    onSeekStart = playback::beginSeek,
                    onSeekEnd = { playback.seekTo(it) },
                )
                else -> SettingsContent(
                    settings = settings,
                    onUserName = settingsViewModel::updateUserName,
                    onAvatar = { avatarPicker.launch(arrayOf("image/*")) },
                    onDetail = { detail = it },
                    modifier = Modifier.padding(padding),
                )
            }
        }

    if (sortSheetOpen) {
        ModalBottomSheet(onDismissRequest = { sortSheetOpen = false }) {
            SortSheet(selected = settings.sortMode, onSelected = { settingsViewModel.setSort(it); sortSheetOpen = false })
        }
    }
    if (sleepDialogOpen) {
        ModalBottomSheet(
            onDismissRequest = { sleepDialogOpen = false },
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sleep mode", style = MaterialTheme.typography.headlineSmall)
                Text("Choose when AURA should pause playback.", style = MaterialTheme.typography.bodySmall)
                if (playerState.sleepRemainingMs > 0) Text("Active · ${formatTimer(playerState.sleepRemainingMs)} remaining", color = MaterialTheme.colorScheme.primary)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45).forEach { minutes -> OutlinedButton(onClick = { playback.startSleepTimer(minutes); sleepDialogOpen = false }, modifier = Modifier.weight(1f)) { Text("${minutes}m") } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60, 90).forEach { minutes -> OutlinedButton(onClick = { playback.startSleepTimer(minutes); sleepDialogOpen = false }, modifier = Modifier.weight(1f)) { Text("${minutes}m") } }
                    Spacer(Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = customSleepMinutes,
                    onValueChange = { value -> if (value.all(Char::isDigit) && value.length <= 4) customSleepMinutes = value },
                    label = { Text("Custom minutes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { playback.startSleepTimer(customSleepMinutes.toInt()); customSleepMinutes = ""; sleepDialogOpen = false }, enabled = customSleepMinutes.toIntOrNull()?.let { it in 1..9999 } == true, modifier = Modifier.fillMaxWidth()) { Text("Start custom sleep mode") }
                if (playerState.sleepRemainingMs > 0) OutlinedButton(onClick = { playback.cancelSleepTimer(); sleepDialogOpen = false }, modifier = Modifier.fillMaxWidth()) { Text("Cancel sleep mode") }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
    playlistTrack?.let { track ->
        PlaylistDialog(
            track = track,
            existing = library.playlists.keys.sorted(),
            onDismiss = { playlistTrack = null },
            onAdd = { name -> libraryViewModel.addToPlaylist(name, track.id); playlistTrack = null },
        )
    }
}

@Composable
private fun ScaffoldShell(
    screen: String,
    settings: AuraSettings,
    player: PlaybackState,
    onScreen: (String) -> Unit,
    onAvatar: () -> Unit,
    onExpandPlayer: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    androidx.compose.material3.Scaffold(bottomBar = {
        Column {
            if (screen != SCREEN_PLAYER) NowPlayingBar(player, onExpandPlayer, onPlayPause, onPrevious, onNext)
            NavigationBar { listOf(SCREEN_HOME to "Home", SCREEN_SEARCH to "Search", SCREEN_LIBRARY to "Library", SCREEN_PLAYER to "Player").forEach { (id, label) ->
                NavigationBarItem(selected = screen == id, onClick = { onScreen(id) }, icon = { Text(when (id) { SCREEN_HOME -> "⌂"; SCREEN_SEARCH -> "⌕"; SCREEN_LIBRARY -> "♫"; else -> "◉" }, fontSize = 28.sp, modifier = Modifier.size(32.dp)) }, label = { Text(label) })
            } }
        }
    }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Text("AURA", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary); Text("Your sound, in its purest form") }
                Avatar(settings.avatarUri, settings.userName, onAvatar, 42.dp)
            }
            Spacer(Modifier.height(18.dp))
            content(PaddingValues())
        }
    }
}

@Composable
private fun Avatar(uri: String?, userName: String, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        if (uri == null) Text(userName.firstOrNull()?.uppercase() ?: "R", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
        else AndroidView(factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } }, update = { it.setImageURI(Uri.parse(uri)) }, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun NowPlayingBar(state: PlaybackState, open: () -> Unit, toggle: () -> Unit, previous: () -> Unit, next: () -> Unit) {
    val track = state.track
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 3.dp,
        modifier = if (track == null) Modifier else Modifier.clickable(onClick = open),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            TrackArtwork(track, Modifier.size(48.dp), RoundedCornerShape(11.dp))
            Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) {
                Text(track?.title ?: "No music playing", maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track?.artist ?: "Choose a song to start", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TransportButton(R.drawable.ic_previous, "Previous", track != null && state.trackAvailable && state.canSkipPrevious, previous)
            TransportButton(if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play, if (state.isPlaying) "Pause" else "Play", track != null && state.trackAvailable, toggle)
            TransportButton(R.drawable.ic_next, "Next", track != null && state.trackAvailable && state.canSkipNext, next)
        }
    }
}

@Composable private fun TransportButton(icon: Int, description: String, enabled: Boolean, click: () -> Unit) { IconButton(onClick = click, enabled = enabled, modifier = Modifier.size(56.dp)) { Icon(painterResource(icon), description, Modifier.size(42.dp)) } }

@Composable
private fun HomeContent(tracks: List<Track>, favourites: Set<Long>, greeting: String, allowed: Boolean, viewMode: LibraryViewMode, onRequest: () -> Unit, onPlay: (Track) -> Unit, onFavourite: (Long) -> Unit, onSort: () -> Unit, onViewMode: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxSize()) {
        Text(greeting, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(14.dp))
        if (!allowed) PermissionCard(onRequest) else if (tracks.isEmpty()) EmptyLibrary() else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("All songs", style = MaterialTheme.typography.titleLarge)
                Row { IconButton(onClick = onSort) { Icon(painterResource(R.drawable.ic_sort), "Sort by") }; IconButton(onClick = onViewMode) { Icon(painterResource(if (viewMode == LibraryViewMode.LIST) R.drawable.ic_grid else R.drawable.ic_list), if (viewMode == LibraryViewMode.LIST) "Grid view" else "List view") } }
            }
            Spacer(Modifier.height(6.dp)); TrackCollection(tracks, favourites, viewMode, onPlay, onFavourite)
        }
    }
}

@Composable
private fun LibraryContent(library: LibraryState, onPlay: (Track) -> Unit, onFavourite: (Long) -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxSize()) {
        Text("Library", style = MaterialTheme.typography.headlineMedium); Text("Your favourites and playlists")
        Spacer(Modifier.height(14.dp))
        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text("Favourite songs", style = MaterialTheme.typography.titleMedium); Text("${library.favouriteIds.size} saved", style = MaterialTheme.typography.bodySmall)
            if (library.playlists.isNotEmpty()) { Spacer(Modifier.height(12.dp)); HorizontalDivider(); Spacer(Modifier.height(12.dp)); Text("My playlists", style = MaterialTheme.typography.titleMedium); library.playlists.toSortedMap().forEach { (name, ids) -> Text("$name · ${ids.size} song${if (ids.size == 1) "" else "s"}", Modifier.padding(top = 7.dp), style = MaterialTheme.typography.bodyMedium) } }
        } }
        Spacer(Modifier.height(14.dp)); Text("Favourite songs", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(6.dp))
        val favourites = library.tracks.filter { it.id in library.favouriteIds }
        if (favourites.isEmpty()) Text("Mark a song favourite from Home or the control center.", style = MaterialTheme.typography.bodySmall) else TrackCollection(favourites, library.favouriteIds, LibraryViewMode.LIST, onPlay, onFavourite)
    }
}

@Composable
private fun SearchContent(tracks: List<Track>, favourites: Set<Long>, onPlay: (Track) -> Unit, onFavourite: (Long) -> Unit, modifier: Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(modifier.fillMaxSize()) {
        Text("Search", style = MaterialTheme.typography.headlineMedium); Spacer(Modifier.height(10.dp))
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Songs, artists, albums") }, singleLine = true)
        val results = remember(query, tracks) { if (query.isBlank()) emptyList() else tracks.filter { it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true) } }
        Spacer(Modifier.height(12.dp)); if (query.isNotBlank() && results.isEmpty()) Text("No matching tracks") else TrackCollection(results, favourites, LibraryViewMode.LIST, onPlay, onFavourite)
    }
}

@Composable
private fun TrackCollection(tracks: List<Track>, favourites: Set<Long>, viewMode: LibraryViewMode, onPlay: (Track) -> Unit, onFavourite: (Long) -> Unit) {
    if (viewMode == LibraryViewMode.GRID) LazyVerticalGrid(GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(9.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxSize()) { items(tracks, key = { it.id }) { track -> TrackGridCard(track, track.id in favourites, { onPlay(track) }, { onFavourite(track.id) }) } }
    else LazyColumn(Modifier.fillMaxSize()) { items(tracks, key = { it.id }) { track -> TrackRow(track, track.id in favourites, { onPlay(track) }, { onFavourite(track.id) }) } }
}

@Composable
private fun TrackRow(track: Track, favourite: Boolean, play: () -> Unit, toggleFavourite: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = play).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        TrackArtwork(track, Modifier.size(42.dp), RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("${track.artist} · ${track.album}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Column(horizontalAlignment = Alignment.End) { Text(formatDuration(track.durationMs), style = MaterialTheme.typography.labelSmall); IconButton(onClick = toggleFavourite) { Text(if (favourite) "♥" else "♡", color = if (favourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) } }
    }
}

@Composable
private fun TrackGridCard(track: Track, favourite: Boolean, play: () -> Unit, toggleFavourite: () -> Unit) {
    Card(Modifier.clickable(onClick = play)) { Column(Modifier.padding(10.dp)) { TrackArtwork(track, Modifier.fillMaxWidth().height(105.dp), RoundedCornerShape(10.dp)); Spacer(Modifier.height(8.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Text(track.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge); IconButton(onClick = toggleFavourite, modifier = Modifier.size(28.dp)) { Text(if (favourite) "♥" else "♡") } }; Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall) } }
}

@Composable
private fun TrackArtwork(track: Track?, modifier: Modifier, shape: RoundedCornerShape = RoundedCornerShape(16.dp)) {
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        Text(track?.title?.firstOrNull()?.uppercase() ?: "A", color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.titleLarge)
        track?.artworkUri?.let { uri ->
            AndroidView(
                factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
                update = { it.setImageURI(uri) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SettingsContent(settings: AuraSettings, onUserName: (String) -> Unit, onAvatar: () -> Unit, onDetail: (String) -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxSize()) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium); Spacer(Modifier.height(16.dp))
        Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Avatar(settings.avatarUri, settings.userName, onAvatar, 72.dp); Spacer(Modifier.width(15.dp)); OutlinedTextField(settings.userName, onUserName, label = { Text("User name") }, singleLine = true, modifier = Modifier.weight(1f)) } }
        Spacer(Modifier.height(14.dp)); Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(horizontal = 16.dp)) {
            SettingsRow("✦", "Audio Effects") { onDetail(DETAIL_EFFECTS) }
            SettingsRow("≋", "Equalizer") { onDetail(DETAIL_EQUALIZER) }
            SettingsRow("◐", "Themes") { onDetail(DETAIL_THEMES) }
            SettingsRow("♬", "Lyrics") { onDetail(DETAIL_LYRICS) }
        } }
    }
}

@Composable private fun SettingsRow(symbol: String, title: String, onClick: () -> Unit) { Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) { Text(symbol, color = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(14.dp)); Text(title, Modifier.weight(1f)); Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant) }; HorizontalDivider() }

@Composable
private fun SettingsDetail(detail: String, settings: AuraSettings, onBack: () -> Unit, onBass: (Int) -> Unit, onLoudness: (Int) -> Unit, onPreset: (EqualizerPreset) -> Unit, onBand: (Int, Int) -> Unit, onTheme: (ThemeMode) -> Unit, onShowLyrics: (Boolean) -> Unit, onPreferLrc: (Boolean) -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxSize()) {
        OutlinedButton(onClick = onBack) { Text("‹  Settings") }; Spacer(Modifier.height(10.dp))
        when (detail) {
            DETAIL_EFFECTS -> {
                Text("Audio Effects", style = MaterialTheme.typography.headlineMedium); Text("Applied to AURA playback only; unavailable Android effects are safely ignored.", style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(18.dp))
                EffectSlider("Bass boost", settings.bassBoost.toFloat(), 0f..100f, "${settings.bassBoost}%") { onBass(it.toInt()) }
                EffectSlider("Loudness enhancer", settings.loudnessGainMb.toFloat(), 0f..1200f, "${settings.loudnessGainMb / 100f} dB") { onLoudness(it.toInt()) }
            }
            DETAIL_EQUALIZER -> {
                Text("Equalizer", style = MaterialTheme.typography.headlineMedium); Text("Preset and Custom controls use the active playback audio session.", style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(14.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    item { Text("Presets", style = MaterialTheme.typography.titleMedium) }
                    items(EqualizerPreset.entries) { preset -> OutlinedButton(onClick = { onPreset(preset) }, modifier = Modifier.fillMaxWidth(), colors = if (settings.equalizerPreset == preset) ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ButtonDefaults.outlinedButtonColors()) { Text(preset.label) } }
                    item { Spacer(Modifier.height(10.dp)); Text("Custom bands", style = MaterialTheme.typography.titleMedium) }
                    items(listOf("Low bass", "Bass", "Mid", "Treble", "Air").withIndex().toList()) { (index, label) -> EffectSlider(label, settings.equalizerBands[index].toFloat(), -12f..12f, "${settings.equalizerBands[index]} dB") { onBand(index, it.toInt()) } }
                }
            }
            DETAIL_THEMES -> { Text("Themes", style = MaterialTheme.typography.headlineMedium); Spacer(Modifier.height(14.dp)); ThemeMode.entries.forEach { mode -> Row(Modifier.fillMaxWidth().clickable { onTheme(mode) }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) { RadioButton(mode == settings.themeMode, { onTheme(mode) }); Spacer(Modifier.width(10.dp)); Text(when (mode) { ThemeMode.DARK_AURORA -> "Dark Aurora"; ThemeMode.LIGHT_PEARL -> "Light Pearl"; ThemeMode.SEASONAL -> "Seasonal color" }) } } }
            else -> { Text("Lyrics", style = MaterialTheme.typography.headlineMedium); Spacer(Modifier.height(14.dp)); ToggleRow("Show lyrics when available", settings.showLyrics, onShowLyrics); ToggleRow("Prefer synchronized LRC", settings.preferSyncedLyrics, onPreferLrc) }
        }
    }
}

@Composable private fun EffectSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String, onValue: (Float) -> Unit) { Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) { Column(Modifier.padding(14.dp)) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(label); Text(valueText, style = MaterialTheme.typography.labelMedium) }; Slider(value = value, onValueChange = onValue, valueRange = range) } } }
@Composable private fun ToggleRow(label: String, checked: Boolean, update: (Boolean) -> Unit) { Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(label); Switch(checked, update) }; HorizontalDivider() }

@Composable
private fun PlayerControlCenter(player: PlaybackState, isFavourite: Boolean, onTogglePlay: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit, onShuffle: () -> Unit, onRepeat: () -> Unit, onFavourite: () -> Unit, onAudioEffects: () -> Unit, onAddToPlaylist: () -> Unit, onSleepTimer: () -> Unit, onCancelSleepTimer: () -> Unit, onSeekStart: () -> Unit, onSeekEnd: (Long) -> Unit) {
    val track = player.track
    val progress = if (player.durationMs > 0) (player.positionMs.toFloat() / player.durationMs).coerceIn(0f, 1f) else 0f
    var seeking by remember(track?.id) { mutableStateOf(false) }
    var seekValue by remember(track?.id) { mutableStateOf(progress) }
    val displayedProgress = if (seeking) seekValue else progress
    val displayedPosition = if (seeking) (seekValue * player.durationMs).toLong() else player.positionMs
    Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 700.dp
            val sectionGap = if (compact) 10.dp else 18.dp
            val artworkSize = minOf(maxWidth * 0.94f, maxHeight * 0.46f, 420.dp)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TrackArtwork(track, Modifier.size(artworkSize), RoundedCornerShape(28.dp))
                Spacer(Modifier.height(sectionGap))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(track?.title ?: "Nothing playing", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (!player.trackAvailable) "File unavailable" else track?.artist ?: "Choose a song from Home", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onFavourite, enabled = track != null, modifier = Modifier.size(56.dp)) { Text(if (isFavourite) "♥" else "♡", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineMedium) }
                }
                Spacer(Modifier.height(sectionGap))
                Slider(
                    value = displayedProgress,
                    onValueChange = { value ->
                        if (!seeking) { seeking = true; onSeekStart() }
                        seekValue = value
                    },
                    onValueChangeFinished = {
                        if (seeking) {
                            seeking = false
                            onSeekEnd((seekValue * player.durationMs).toLong())
                        }
                    },
                    enabled = track != null && player.trackAvailable && player.durationMs > 0,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(formatDuration(displayedPosition), style = MaterialTheme.typography.labelSmall); Text(formatDuration(player.durationMs), style = MaterialTheme.typography.labelSmall) }
                Spacer(Modifier.height(if (compact) 6.dp else 12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onShuffle, enabled = track != null && player.trackAvailable, modifier = Modifier.size(72.dp)) { Text(if (player.shuffleEnabled) "⤨" else "⇄", fontSize = 34.sp) }
                    IconButton(onPrevious, enabled = player.trackAvailable && player.canSkipPrevious, modifier = Modifier.size(80.dp)) { Icon(painterResource(R.drawable.ic_previous), "Previous", Modifier.size(50.dp)) }
                    FilledTonalButton(onTogglePlay, enabled = track != null && player.trackAvailable, modifier = Modifier.size(112.dp), shape = CircleShape) { Icon(painterResource(if (player.isPlaying) R.drawable.ic_pause else R.drawable.ic_play), if (player.isPlaying) "Pause" else "Play", Modifier.size(60.dp)) }
                    IconButton(onNext, enabled = player.trackAvailable && player.canSkipNext, modifier = Modifier.size(80.dp)) { Icon(painterResource(R.drawable.ic_next), "Next", Modifier.size(50.dp)) }
                    IconButton(onRepeat, enabled = track != null && player.trackAvailable, modifier = Modifier.size(72.dp)) { Text(when (player.repeatMode) { 1 -> "⟳¹"; 2 -> "⟳"; else -> "↻" }, fontSize = 34.sp) }
                }
                Spacer(Modifier.height(if (compact) 10.dp else 20.dp))
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        val sleepLabel = when {
                            player.sleepRemainingMs > 0 -> "Sleep mode · ${formatTimer(player.sleepRemainingMs)}"
                            else -> "Sleep mode"
                        }
                        SettingsRow("◷", sleepLabel, if (player.sleepRemainingMs > 0) onCancelSleepTimer else onSleepTimer)
                        SettingsRow("✦", "Audio effects", onAudioEffects)
                        SettingsRow("☷", "Add to playlist", onAddToPlaylist)
                    }
                }
            }
        }
    }
}

@Composable
private fun SortSheet(selected: SortMode, onSelected: (SortMode) -> Unit) { Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) { Text("Sort by", style = MaterialTheme.typography.titleLarge); Text("Choose how your music library is arranged", style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(8.dp)); SortMode.entries.forEach { mode -> Row(Modifier.fillMaxWidth().clickable { onSelected(mode) }.padding(vertical = 13.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(mode.label); RadioButton(selected == mode, { onSelected(mode) }) } }; Spacer(Modifier.height(20.dp)) } }

@Composable
private fun PlaylistDialog(track: Track, existing: List<String>, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(existing.firstOrNull().orEmpty()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Add to playlist") }, text = { Column { Text(track.title, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(10.dp)); OutlinedTextField(name, { name = it }, label = { Text("Playlist name") }, singleLine = true); if (existing.isNotEmpty()) { Spacer(Modifier.height(8.dp)); Text("Existing: ${existing.joinToString()}", style = MaterialTheme.typography.bodySmall) } } }, confirmButton = { Button(onClick = { onAdd(name) }, enabled = name.isNotBlank()) { Text("Add") } }, dismissButton = { OutlinedButton(onDismiss) { Text("Cancel") } })
}

@Composable private fun PermissionCard(request: () -> Unit) { Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(20.dp)) { Text("Build your library", style = MaterialTheme.typography.titleLarge); Text("Allow access to audio on your device. AURA reads music metadata locally and does not upload it."); Spacer(Modifier.height(12.dp)); Button(request) { Text("Allow music access") } } } }
@Composable private fun EmptyLibrary() { Card(Modifier.fillMaxWidth()) { Text("No music found yet. Add audio files to your device, then reopen AURA.", Modifier.padding(20.dp)) } }
private fun sortedTracks(tracks: List<Track>, mode: SortMode) = when (mode) { SortMode.NEWEST -> tracks.sortedByDescending(Track::dateAddedSeconds); SortMode.OLDEST -> tracks.sortedBy(Track::dateAddedSeconds); SortMode.LARGEST -> tracks.sortedByDescending(Track::sizeBytes); SortMode.SMALLEST -> tracks.sortedBy(Track::sizeBytes); SortMode.TITLE_ASC -> tracks.sortedBy { it.title.lowercase() }; SortMode.TITLE_DESC -> tracks.sortedByDescending { it.title.lowercase() } }
private fun formatDuration(ms: Long) = "%d:%02d".format(ms / 60_000, (ms / 1_000) % 60)
private fun formatTimer(ms: Long) = "%02d:%02d".format(ms / 3_600_000, (ms / 60_000) % 60)
private fun greetingForNow(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..20 -> "Good evening"
    else -> "Good night"
}
