package com.gonzalowebdev.dcrecorder

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Take(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val kind: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L,
    val note: String = "",
    val favorite: Boolean = false
)

data class Song(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val album: String = "",
    val capo: String = "",
    val tempo: String = "",
    val chords: String = "",
    val lyrics: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val done: Boolean = false,
    val deletedAt: Long = 0L,
    val takes: List<Take> = emptyList()
) {
    val isEmptyDraft: Boolean
        get() = listOf(title, album, capo, tempo, chords, lyrics, notes).all { it.isBlank() } &&
            takes.none { it.durationMs > 0 }

    val withAudio: List<Take> get() = takes.filter { it.durationMs > 0 }

    /** Toma favorita, o la más reciente. */
    val mainTake: Take?
        get() = withAudio.firstOrNull { it.favorite } ?: withAudio.maxByOrNull { it.createdAt }

    val totalMs: Long get() = withAudio.sumOf { it.durationMs }
}

data class PlItem(val songId: String, val takeId: String)

data class Playlist(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val items: List<PlItem> = emptyList()
)

class Store(context: Context) {
    private val dir = File(context.filesDir, "tracks").apply { mkdirs() }
    private val audioDir = File(context.filesDir, "audio").apply { mkdirs() }
    private val plFile = File(context.filesDir, "playlists.json")

    fun audioFile(takeId: String) = File(audioDir, "$takeId.wav")

    fun loadAll(): List<Song> =
        (dir.listFiles { f -> f.extension == "json" } ?: emptyArray())
            .mapNotNull { runCatching { fromJson(JSONObject(it.readText())) }.getOrNull() }
            .sortedByDescending { it.createdAt }

    fun save(s: Song) {
        File(dir, "${s.id}.json").writeText(toJson(s).toString())
    }

    fun delete(s: Song) {
        File(dir, "${s.id}.json").delete()
        s.takes.forEach { audioFile(it.id).delete() }
    }

    /** Elimina para siempre lo que lleva más de 30 días en la papelera. */
    fun purgeTrash() {
        val limit = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
        loadAll().filter { it.deletedAt in 1..limit }.forEach { delete(it) }
    }

    fun loadPlaylists(): List<Playlist> = runCatching {
        if (!plFile.exists()) return emptyList()
        val arr = JSONArray(plFile.readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val items = o.optJSONArray("items") ?: JSONArray()
            Playlist(
                id = o.getString("id"), name = o.optString("name"),
                items = (0 until items.length()).map { j ->
                    val it = items.getJSONObject(j)
                    PlItem(it.getString("songId"), it.getString("takeId"))
                }
            )
        }
    }.getOrElse { emptyList() }

    fun savePlaylists(list: List<Playlist>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id); put("name", p.name)
                put("items", JSONArray().apply {
                    p.items.forEach { put(JSONObject().apply { put("songId", it.songId); put("takeId", it.takeId) }) }
                })
            })
        }
        plFile.writeText(arr.toString())
    }

    private fun toJson(s: Song) = JSONObject().apply {
        put("id", s.id); put("title", s.title); put("album", s.album)
        put("capo", s.capo); put("tempo", s.tempo)
        put("chords", s.chords); put("lyrics", s.lyrics); put("notes", s.notes)
        put("createdAt", s.createdAt); put("done", s.done); put("deletedAt", s.deletedAt)
        put("takes", JSONArray().apply {
            s.takes.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("name", t.name); put("kind", t.kind)
                    put("createdAt", t.createdAt); put("durationMs", t.durationMs)
                    put("note", t.note); put("favorite", t.favorite)
                })
            }
        })
    }

    private fun fromJson(o: JSONObject): Song {
        val id = o.getString("id")
        val createdAt = o.optLong("createdAt")
        val takes = if (o.has("takes")) {
            val arr = o.getJSONArray("takes")
            (0 until arr.length()).map { i ->
                val t = arr.getJSONObject(i)
                Take(
                    id = t.getString("id"), name = t.optString("name"), kind = t.optString("kind"),
                    createdAt = t.optLong("createdAt"), durationMs = t.optLong("durationMs"),
                    note = t.optString("note"), favorite = t.optBoolean("favorite", false)
                )
            }
        } else {
            // Formato anterior: una pista = una toma con el mismo id.
            val d = o.optLong("durationMs")
            val f = audioFile(id)
            if (d > 0 || f.exists()) {
                listOf(Take(id = id, name = "Toma 1", createdAt = createdAt,
                    durationMs = if (d > 0) d else WavRecorder.durationMs(f)))
            } else emptyList()
        }
        return Song(
            id = id, title = o.optString("title"), album = o.optString("album"),
            capo = o.optString("capo"), tempo = o.optString("tempo"),
            chords = o.optString("chords"), lyrics = o.optString("lyrics"), notes = o.optString("notes"),
            createdAt = createdAt, done = o.optBoolean("done", false),
            deletedAt = o.optLong("deletedAt", 0L), takes = takes
        )
    }
}
