package com.gonzalowebdev.dcrecorder

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "amr", "3gp")

/** Una canción de una carpeta del teléfono. La ruta del archivo es su identificador. */
data class ExtTrack(val path: String, val title: String, val artist: String, val durationMs: Long)

data class ExtFolder(val path: String, val tracks: List<ExtTrack>) {
    val name: String get() = File(path).name.ifBlank { path }
    val totalMs: Long get() = tracks.sumOf { it.durationMs }
}

fun hasAllFilesAccess(ctx: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
    else ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

fun openAllFilesSettings(ctx: Context) {
    if (Build.VERSION.SDK_INT < 30) return
    val flags = Intent.FLAG_ACTIVITY_NEW_TASK
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(flags)
        )
    } catch (e: Exception) {
        ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(flags))
    }
}

/** Carpetas elegidas por el usuario (incluso ocultas) con sus canciones, guardadas en un índice propio. */
class ExtLibrary(context: Context) {
    private val file = File(context.filesDir, "ext_library.json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var folders by mutableStateOf(load())
        private set
    var scanning by mutableStateOf<String?>(null)
        private set

    fun addFolder(path: String) {
        if (folders.none { it.path == path }) {
            folders = folders + ExtFolder(path, emptyList())
            save()
        }
        rescan(path)
    }

    fun removeFolder(path: String) {
        folders = folders.filter { it.path != path }
        save()
    }

    fun rescan(path: String) {
        scanning = path
        scope.launch {
            val tracks = withContext(Dispatchers.IO) { scanFolder(path) }
            folders = folders.map { if (it.path == path) it.copy(tracks = tracks) else it }
            save()
            scanning = null
        }
    }

    fun queue(f: ExtFolder): List<QItem> = f.tracks.map {
        QItem(
            songId = "ext:${f.path}", takeId = it.path, title = it.title,
            subtitle = listOf(it.artist, f.name).filter { s -> s.isNotBlank() }.joinToString(" · "),
            path = it.path, durationMs = it.durationMs
        )
    }

    private fun scanFolder(path: String): List<ExtTrack> {
        val out = ArrayList<ExtTrack>()
        val mmr = MediaMetadataRetriever()
        try {
            File(path).walkTopDown()
                .filter { it.isFile && it.extension.lowercase() in AUDIO_EXTENSIONS && !it.name.startsWith("._") }
                .sortedBy { it.path.lowercase() }
                .forEach { f ->
                    var title = ""
                    var artist = ""
                    var dur = 0L
                    try {
                        mmr.setDataSource(f.absolutePath)
                        title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: ""
                        artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: ""
                        dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    } catch (e: Exception) {
                    }
                    out += ExtTrack(f.absolutePath, title.ifBlank { f.nameWithoutExtension }, artist, dur)
                }
        } catch (e: Exception) {
        } finally {
            mmr.release()
        }
        return out
    }

    private fun save() {
        val arr = JSONArray()
        folders.forEach { f ->
            arr.put(JSONObject().apply {
                put("path", f.path)
                put("tracks", JSONArray().apply {
                    f.tracks.forEach { t ->
                        put(JSONObject().apply {
                            put("path", t.path); put("title", t.title); put("artist", t.artist); put("durationMs", t.durationMs)
                        })
                    }
                })
            })
        }
        file.writeText(arr.toString())
    }

    private fun load(): List<ExtFolder> = runCatching {
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val ts = o.optJSONArray("tracks") ?: JSONArray()
            ExtFolder(
                o.getString("path"),
                (0 until ts.length()).map { j ->
                    val t = ts.getJSONObject(j)
                    ExtTrack(t.getString("path"), t.optString("title"), t.optString("artist"), t.optLong("durationMs"))
                }
            )
        }
    }.getOrElse { emptyList() }
}
