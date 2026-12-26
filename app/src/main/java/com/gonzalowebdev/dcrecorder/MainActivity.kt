package com.gonzalowebdev.dcrecorder

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

sealed interface Screen {
    data object Home : Screen
    data class Detail(val id: String, val autoRecord: Boolean = false) : Screen
    data class Reading(val id: String) : Screen
    data object Trash : Screen
    data class Inspiration(val forId: String?) : Screen
    data object PlayerFull : Screen
    data class PlaylistView(val id: String) : Screen
    data class ExtFolderView(val path: String) : Screen
    data object Settings : Screen
    data class ExtTrackView(val folder: String, val path: String) : Screen
    data class ExtReading(val folder: String, val path: String) : Screen
    data class Browse(val path: String) : Screen
}

class MainActivity : ComponentActivity() {
    private val quickRequest = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Player.init(this)
        val store = Store(this)
        store.purgeTrash()
        if (savedInstanceState == null && intent?.action == ACTION_QUICK) quickRequest.intValue = 1
        val prefs = getSharedPreferences("dc", MODE_PRIVATE)
        setContent {
            var dark by remember { mutableStateOf(prefs.getBoolean("dark", true)) }
            val scheme = if (dark) darkColorScheme(
                primary = Orange, onPrimary = OnGold, secondary = Teal, onSecondary = Cream,
                background = Bg, onBackground = Cream, surface = Teal900, onSurface = Cream,
                onSurfaceVariant = Color(0xFF9DB3AE), surfaceVariant = CardBg,
                outline = Color(0xFF4C7A82), outlineVariant = Color(0xFF2B5057),
                surfaceContainerLowest = Teal900, surfaceContainerLow = CardBg, surfaceContainer = CardBg,
                surfaceContainerHigh = Color(0xFF214A51), surfaceContainerHighest = Color(0xFF265A63),
                error = RedP
            ) else lightColorScheme(
                primary = Color(0xFFB4501A), onPrimary = Cream, secondary = Teal, onSecondary = Cream,
                background = Cream, onBackground = Teal900, surface = Cream, onSurface = Teal900,
                onSurfaceVariant = Color(0xFF47656A), surfaceVariant = PaperDark,
                outline = Color(0xFF7C8F88), outlineVariant = PaperEdge,
                surfaceContainerLowest = Cream, surfaceContainerLow = Color(0xFFF5E9CB), surfaceContainer = Color(0xFFF5E9CB),
                surfaceContainerHigh = Color(0xFFF0E2BF), surfaceContainerHighest = PaperDark,
                error = RedP
            )
            val view = LocalView.current
            SideEffect {
                val ctrl = WindowCompat.getInsetsController(window, view)
                ctrl.isAppearanceLightStatusBars = !dark
                ctrl.isAppearanceLightNavigationBars = !dark
            }
            CompositionLocalProvider(LocalDark provides dark) {
            MaterialTheme(colorScheme = scheme, typography = appTypography(Hand)) {
                Box(Modifier.fillMaxSize()) {
                AppBackground()
                Surface(Modifier.fillMaxSize(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
                    val ext = remember { ExtLibrary(applicationContext) }
                    val lib = remember { Library(store, ext) }
                    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
                    var prev by remember { mutableStateOf<Screen>(Screen.Home) }
                    var tab by remember { mutableIntStateOf(0) }
                    var draft by remember { mutableStateOf<Song?>(null) }

                    fun go(s: Screen) {
                        lib.refresh()
                        if (s is Screen.Home) draft = null
                        screen = s
                    }

                    fun openPlayer() {
                        prev = screen
                        go(Screen.PlayerFull)
                    }

                    fun resolve(id: String): Song? = lib.song(id) ?: draft?.takeIf { it.id == id }

                    LaunchedEffect(quickRequest.intValue) {
                        if (quickRequest.intValue > 0) {
                            val sng = Song()
                            draft = sng
                            screen = Screen.Detail(sng.id, true)
                        }
                    }

                    when (val s = screen) {
                        Screen.Home -> Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f)) {
                                when (tab) {
                                    0 -> SongsScreen(
                                        lib = lib,
                                        onNew = { val sng = Song(); draft = sng; go(Screen.Detail(sng.id)) },
                                        onOpen = { go(Screen.Detail(it.id)) },
                                        onSettings = { go(Screen.Settings) },
                                        onInspiration = { go(Screen.Inspiration(null)) }
                                    )
                                    1 -> AlbumsScreen(lib, onOpenSong = { go(Screen.Detail(it.id)) })
                                    2 -> PlaylistsScreen(lib, onOpen = { go(Screen.PlaylistView(it.id)) })
                                    else -> ExtHomeScreen(
                                        ext,
                                        onOpen = { go(Screen.ExtFolderView(it)) },
                                        onAdd = { go(Screen.Browse(android.os.Environment.getExternalStorageDirectory().absolutePath)) }
                                    )
                                }
                            }
                            MiniPlayer(onOpen = { openPlayer() })
                            SkeuoNavBar(
                                items = listOf(
                                    NavItem(R.drawable.ic_nav_cassette, "Casetes"),
                                    NavItem(R.drawable.ic_nav_album, "Álbumes"),
                                    NavItem(R.drawable.ic_nav_mixtape, "Mixtapes"),
                                    NavItem(R.drawable.ic_nav_folder, "Biblioteca")
                                ),
                                selected = tab, onSelect = { tab = it }
                            )
                        }
                        is Screen.Detail -> key(s.id) {
                            val song = resolve(s.id)
                            if (song != null) {
                                DetailScreen(
                                    initial = song, lib = lib, autoRecord = s.autoRecord,
                                    onBack = { go(Screen.Home) },
                                    onInspiration = { go(Screen.Inspiration(s.id)) },
                                    onReading = { go(Screen.Reading(s.id)) },
                                    onPlayer = { prev = Screen.Detail(s.id); go(Screen.PlayerFull) }
                                )
                            } else {
                                LaunchedEffect(Unit) { go(Screen.Home) }
                            }
                        }
                        is Screen.Reading -> {
                            val song = resolve(s.id)
                            if (song != null) ReadingScreen(song, onBack = { go(Screen.Detail(s.id)) })
                            else LaunchedEffect(Unit) { go(Screen.Home) }
                        }
                        Screen.Trash -> TrashScreen(
                            items = lib.trashed,
                            onBack = { go(Screen.Settings) },
                            onRestore = { lib.update(it.copy(deletedAt = 0L)) },
                            onDeleteForever = { store.delete(it); lib.refresh() },
                            onEmpty = { lib.trashed.forEach { store.delete(it) }; lib.refresh() }
                        )
                        is Screen.Inspiration -> {
                            val id = s.forId
                            InspirationScreen(
                                onBack = { go(if (id != null) Screen.Detail(id) else Screen.Home) },
                                onApply = if (id == null) null else { chords: String?, tempo: String? ->
                                    val cur = store.loadAll().firstOrNull { it.id == id } ?: draft?.takeIf { it.id == id }
                                    if (cur != null) {
                                        var n = cur
                                        if (chords != null) {
                                            n = n.copy(chords = if (n.chords.isBlank()) chords else n.chords.trimEnd() + "\n" + chords)
                                        }
                                        if (tempo != null) n = n.copy(tempo = tempo)
                                        store.save(n)
                                        if (draft?.id == id) draft = n
                                    }
                                    go(Screen.Detail(id))
                                }
                            )
                        }
                        Screen.PlayerFull -> PlayerScreen(
                            onBack = { go(prev) },
                            onLyrics = { q ->
                                if (q.songId.startsWith("ext:")) go(Screen.ExtTrackView(q.songId.removePrefix("ext:"), q.takeId))
                                else go(Screen.Detail(q.songId))
                            }
                        )
                        Screen.Settings -> SettingsScreen(
                            lib = lib, dark = dark,
                            onDark = { dark = it; prefs.edit().putBoolean("dark", it).apply() },
                            onTrash = { go(Screen.Trash) },
                            onBack = { go(Screen.Home) }
                        )
                        is Screen.ExtTrackView -> key(s.path) {
                            ExtTrackScreen(
                                ext, s.folder, s.path,
                                onBack = { tab = 3; go(Screen.ExtFolderView(s.folder)) },
                                onRead = { go(Screen.ExtReading(s.folder, s.path)) }
                            )
                        }
                        is Screen.ExtReading -> {
                            val t = ext.findTrack(s.path)
                            val n = ext.note(s.path)
                            if (t != null) {
                                ReadingScreen(
                                    Song(id = "ext", title = t.title, capo = n.capo, tempo = n.tempo, chords = n.chords, lyrics = n.lyrics, notes = n.notes),
                                    onBack = { go(Screen.ExtTrackView(s.folder, s.path)) }
                                )
                            } else LaunchedEffect(Unit) { go(Screen.Home) }
                        }
                        is Screen.ExtFolderView -> key(s.path) {
                            ExtFolderScreen(
                                ext, lib, s.path,
                                onBack = { tab = 3; go(Screen.Home) },
                                onOpenTrack = { go(Screen.ExtTrackView(s.path, it)) }
                            )
                        }
                        is Screen.Browse -> FolderBrowserScreen(
                            start = s.path,
                            onChoose = { ext.addFolder(it); tab = 3; go(Screen.Home) },
                            onBack = { tab = 3; go(Screen.Home) }
                        )
                        is Screen.PlaylistView -> key(s.id) {
                            PlaylistScreen(lib, s.id, onBack = { go(Screen.Home) })
                        }
                    }
                }
                }
            }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_QUICK) quickRequest.intValue++
    }

    companion object {
        const val ACTION_QUICK = "com.gonzalowebdev.dcrecorder.QUICK_RECORD"
    }
}
