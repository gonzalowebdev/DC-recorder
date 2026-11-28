package com.gonzalowebdev.dcrecorder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

sealed interface Screen {
    data object List : Screen
    data class Detail(val id: String) : Screen
    data object Trash : Screen
    data class Inspiration(val forId: String?) : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        store.purgeTrash()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold, onPrimary = OnGold,
                    background = Bg, surface = CardBg, onBackground = Color(0xFFF2F2F3),
                    onSurface = Color(0xFFF2F2F3), outline = Color(0xFF3A3A40)
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = Bg) {
                    var tracks by remember { mutableStateOf(store.loadAll()) }
                    var screen by remember { mutableStateOf<Screen>(Screen.List) }

                    fun refresh() { tracks = store.loadAll() }
                    fun go(s: Screen) { refresh(); screen = s }

                    val live = tracks.filter { it.deletedAt == 0L }
                    val trashed = tracks.filter { it.deletedAt > 0L }

                    when (val s = screen) {
                        Screen.List -> ListScreen(
                            tracks = live,
                            onNew = { val t = Track(); store.save(t); go(Screen.Detail(t.id)) },
                            onOpen = { go(Screen.Detail(it.id)) },
                            onToggleDone = { store.save(it.copy(done = !it.done)); refresh() },
                            onTrash = { go(Screen.Trash) },
                            onInspiration = { go(Screen.Inspiration(null)) }
                        )
                        is Screen.Detail -> {
                            val t = tracks.firstOrNull { it.id == s.id && it.deletedAt == 0L }
                            if (t != null) {
                                DetailScreen(
                                    initial = t, store = store,
                                    onBack = { go(Screen.List) },
                                    onInspiration = { go(Screen.Inspiration(s.id)) }
                                )
                            } else {
                                LaunchedEffect(Unit) { go(Screen.List) }
                            }
                        }
                        Screen.Trash -> TrashScreen(
                            items = trashed,
                            onBack = { go(Screen.List) },
                            onRestore = { store.save(it.copy(deletedAt = 0L)); refresh() },
                            onDeleteForever = { store.delete(it.id); refresh() },
                            onEmpty = { trashed.forEach { store.delete(it.id) }; refresh() }
                        )
                        is Screen.Inspiration -> {
                            val id = s.forId
                            InspirationScreen(
                                onBack = { go(if (id != null) Screen.Detail(id) else Screen.List) },
                                onApply = if (id == null) null else { chords: String?, tempo: String? ->
                                    val cur = store.loadAll().firstOrNull { it.id == id }
                                    if (cur != null) {
                                        var n = cur
                                        if (chords != null) {
                                            n = n.copy(chords = if (n.chords.isBlank()) chords else n.chords.trimEnd() + "\n" + chords)
                                        }
                                        if (tempo != null) n = n.copy(tempo = tempo)
                                        store.save(n)
                                    }
                                    go(Screen.Detail(id))
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
