package com.gonzalowebdev.dcrecorder

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

class Library(val store: Store, private val ext: ExtLibrary) {
    var songs by mutableStateOf(store.loadAll())
        private set
    var playlists by mutableStateOf(store.loadPlaylists())
        private set

    val live: List<Song> get() = songs.filter { it.deletedAt == 0L }
    val trashed: List<Song> get() = songs.filter { it.deletedAt > 0L }

    fun refresh() {
        songs = store.loadAll()
        playlists = store.loadPlaylists()
    }

    fun song(id: String): Song? = songs.firstOrNull { it.id == id }

    fun update(s: Song) {
        store.save(s)
        refresh()
    }

    fun savePlaylists(list: List<Playlist>) {
        store.savePlaylists(list)
        playlists = list
    }

    fun createPlaylist(name: String, items: List<PlItem> = emptyList()): String {
        val p = Playlist(name = name.trim().ifBlank { "Lista" }, items = items)
        savePlaylists(playlists + p)
        return p.id
    }

    fun addToPlaylist(plId: String, items: List<PlItem>) {
        savePlaylists(playlists.map { pl ->
            if (pl.id == plId) pl.copy(items = pl.items + items.filter { n -> pl.items.none { e -> e == n } }) else pl
        })
    }

    private fun qitem(song: Song, take: Take) = QItem(
        songId = song.id, takeId = take.id,
        title = song.title.ifBlank { "Sin título" },
        subtitle = listOf(take.name, take.kind).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Toma" },
        path = store.audioFile(take.id).absolutePath,
        durationMs = take.durationMs
    )

    /** Una carpeta reproduce todas sus tomas; si no, solo la favorita (o la última). */
    fun forSong(song: Song, allTakes: Boolean): List<QItem> =
        if (allTakes) song.withAudio.map { qitem(song, it) }
        else listOfNotNull(song.mainTake?.let { qitem(song, it) })

    fun forSongs(list: List<Song>): List<QItem> = list.flatMap { forSong(it, false) }

    private fun extItem(pi: PlItem): QItem? {
        val f = File(pi.takeId)
        if (!f.exists()) return null
        val t = ext.findTrack(pi.takeId)
        val folderName = File(pi.songId.removePrefix("ext:")).name
        return QItem(
            songId = pi.songId, takeId = pi.takeId, title = t?.title ?: f.nameWithoutExtension,
            subtitle = listOf(t?.artist ?: "", folderName).filter { it.isNotBlank() }.joinToString(" · "),
            path = pi.takeId, durationMs = t?.durationMs ?: 0L
        )
    }

    fun forPlaylist(pl: Playlist): List<QItem> = pl.items.mapNotNull { pi ->
        if (pi.songId.startsWith("ext:")) return@mapNotNull extItem(pi)
        val s = song(pi.songId) ?: return@mapNotNull null
        if (s.deletedAt > 0L) return@mapNotNull null
        val t = s.takes.firstOrNull { it.id == pi.takeId } ?: return@mapNotNull null
        if (t.durationMs <= 0L) null else qitem(s, t)
    }

    fun plItems(list: List<Song>): List<PlItem> =
        list.mapNotNull { s -> s.mainTake?.let { PlItem(s.id, it.id) } }
}
