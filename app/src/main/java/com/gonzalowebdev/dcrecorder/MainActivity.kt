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
                    primary = Gold, onPrimary = OnGold,
                    background = Bg, surface = CardBg, onBackground = Color(0xFFF2F2F3),
                    onSurface = Color(0xFFF2F2F3), outline = Color(0xFF3A3A40)
                )
            ) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF242427), Color(0xFF111113))))) {
                Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
                    val lib = remember { Library(store) }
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
                                    else -> PlaylistsScreen(lib, onOpen = { go(Screen.PlaylistView(it.id)) })
                                }
                            }
                            MiniPlayer(onOpen = { openPlayer() })
                            NavigationBar(containerColor = CardBg) {
                                listOf("♪" to "Casetes", "◉" to "Álbumes", "≡" to "Mixtapes").forEachIndexed { i, (glyph, label) ->
                                    NavigationBarItem(
                                        selected = tab == i, onClick = { tab = i },
                                        icon = { Text(glyph) }, label = { Text(label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = OnGold, selectedTextColor = Gold, indicatorColor = Gold,
                                            unselectedIconColor = Muted, unselectedTextColor = Muted
                                        )
                                    )
                                }
                            }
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
