package com.gonzalowebdev.dcrecorder

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Track(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val capo: String = "",
    val tempo: String = "",
    val chords: String = "",
    val lyrics: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L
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

    private fun toJson(t: Track) = JSONObject().apply {
        put("id", t.id); put("title", t.title); put("capo", t.capo); put("tempo", t.tempo)
        put("chords", t.chords); put("lyrics", t.lyrics); put("notes", t.notes)
        put("createdAt", t.createdAt); put("durationMs", t.durationMs)
    }

    private fun fromJson(o: JSONObject) = Track(
        id = o.getString("id"), title = o.optString("title"), capo = o.optString("capo"),
        tempo = o.optString("tempo"), chords = o.optString("chords"),
        lyrics = o.optString("lyrics"), notes = o.optString("notes"),
        createdAt = o.optLong("createdAt"), durationMs = o.optLong("durationMs")
    )
}
