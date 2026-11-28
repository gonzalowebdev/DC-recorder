package com.gonzalowebdev.dcrecorder

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Track(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val album: String = "",
    val capo: String = "",
    val tempo: String = "",
    val chords: String = "",
    val lyrics: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L,
    val done: Boolean = false,
    val deletedAt: Long = 0L
)

class Store(context: Context) {
    private val dir = File(context.filesDir, "tracks").apply { mkdirs() }
    private val audioDir = File(context.filesDir, "audio").apply { mkdirs() }

    fun audioFile(id: String) = File(audioDir, "$id.wav")

    fun loadAll(): List<Track> =
        (dir.listFiles { f -> f.extension == "json" } ?: emptyArray())
            .mapNotNull { runCatching { fromJson(JSONObject(it.readText())) }.getOrNull() }
            .sortedByDescending { it.createdAt }

    fun save(t: Track) {
        File(dir, "${t.id}.json").writeText(toJson(t).toString())
    }

    fun delete(id: String) {
        File(dir, "$id.json").delete()
        audioFile(id).delete()
    }

    /** Elimina para siempre lo que lleva más de 30 días en la papelera. */
    fun purgeTrash() {
        val limit = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
        loadAll().filter { it.deletedAt in 1..limit }.forEach { delete(it.id) }
    }

    private fun toJson(t: Track) = JSONObject().apply {
        put("id", t.id); put("title", t.title); put("album", t.album)
        put("capo", t.capo); put("tempo", t.tempo)
        put("chords", t.chords); put("lyrics", t.lyrics); put("notes", t.notes)
        put("createdAt", t.createdAt); put("durationMs", t.durationMs)
        put("done", t.done); put("deletedAt", t.deletedAt)
    }

    private fun fromJson(o: JSONObject) = Track(
        id = o.getString("id"), title = o.optString("title"), album = o.optString("album"),
        capo = o.optString("capo"), tempo = o.optString("tempo"),
        chords = o.optString("chords"), lyrics = o.optString("lyrics"), notes = o.optString("notes"),
        createdAt = o.optLong("createdAt"), durationMs = o.optLong("durationMs"),
        done = o.optBoolean("done", false), deletedAt = o.optLong("deletedAt", 0L)
    )
}
