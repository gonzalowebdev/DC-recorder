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
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Orange, onPrimary = OnGold, secondary = Teal, onSecondary = Cream,
                    background = Bg, onBackground = Cream, surface = Teal900, onSurface = Cream,
                    onSurfaceVariant = Muted, surfaceVariant = CardBg,
                    outline = Color(0xFF4C7A82), outlineVariant = Color(0xFF2B5057),
                    surfaceContainerLowest = Teal900, surfaceContainerLow = CardBg, surfaceContainer = CardBg,
                    surfaceContainerHigh = Color(0xFF214A51), surfaceContainerHighest = Color(0xFF265A63),
                    error = RedP
                ),
                typography = appTypography(Hand)
            ) {
                Box(Modifier.fillMaxSize()) {
                AppBackground()
                Surface(Modifier.fillMaxSize(), color = Color.Transparent, contentColor = Cream) {
                    val lib = remember { Library(store) }
                    val ext = remember { ExtLibrary(applicationContext) }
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
                                        onTrash = { go(Screen.Trash) },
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
                            onBack = { go(Screen.Home) },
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
                        Screen.PlayerFull -> PlayerScreen(onBack = { go(prev) })
                        is Screen.ExtFolderView -> key(s.path) {
                            ExtFolderScreen(ext, s.path, onBack = { tab = 3; go(Screen.Home) })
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == ACTION_QUICK) quickRequest.intValue++
    }

    companion object {
        const val ACTION_QUICK = "com.gonzalowebdev.dcrecorder.QUICK_RECORD"
    }
}
