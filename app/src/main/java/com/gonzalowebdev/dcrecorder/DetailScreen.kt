package com.gonzalowebdev.dcrecorder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DetailScreen(initial: Track, store: Store, onBack: () -> Unit, onInspiration: () -> Unit) {
    val context = LocalContext.current
    var t by remember { mutableStateOf(initial) }
    var recording by remember { mutableStateOf(false) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var baseMs by remember { mutableLongStateOf(initial.durationMs) }
    var elapsed by remember { mutableLongStateOf(initial.durationMs) }
    val file = remember { store.audioFile(initial.id) }
    val recorder = remember { WavRecorder(file) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }
    var pos by remember { mutableIntStateOf(0) }
    var shareMenu by remember { mutableStateOf(false) }

    fun stopPlayback() { player?.release(); player = null; playing = false; pos = 0 }

    fun stopRecording() {
        if (!recording) return
        val d = recorder.stop()
        recording = false
        t = t.copy(durationMs = d)
        elapsed = d
    }

    fun startRecording() {
        stopPlayback()
        baseMs = WavRecorder.durationMs(file)
        startedAt = System.currentTimeMillis()
        recorder.start()
        recording = true
    }

    fun leave(action: () -> Unit) {
        stopRecording()
        store.save(t)
        action()
    }

    fun trash() {
        stopRecording()
        stopPlayback()
        t = t.copy(deletedAt = System.currentTimeMillis())
        store.save(t)
        onBack()
    }

    fun shareAudio() {
        stopRecording()
        if (!file.exists() || file.length() <= WavRecorder.HEADER) {
            Toast.makeText(context, "Todavía no hay audio grabado", Toast.LENGTH_SHORT).show()
            return
        }
        val name = t.title.ifBlank { "DC recorder" }
            .replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifBlank { "grabacion" }
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val out = File(dir, "$name.wav")
        file.copyTo(out, overwrite = true)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, t.title.ifBlank { "DC recorder" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir audio"))
    }

    fun shareText() {
        val text = buildString {
            appendLine(t.title.ifBlank { "Sin título" })
            if (t.album.isNotBlank()) appendLine("Álbum: ${t.album}")
            if (t.capo.isNotBlank()) appendLine("Capo: ${t.capo}")
            if (t.tempo.isNotBlank()) appendLine("Tempo: ${t.tempo} bpm")
            if (t.chords.isNotBlank()) { appendLine(); appendLine("Acordes:"); appendLine(t.chords) }
            if (t.lyrics.isNotBlank()) { appendLine(); appendLine("Letra:"); appendLine(t.lyrics) }
            if (t.notes.isNotBlank()) { appendLine(); appendLine("Anotaciones:"); appendLine(t.notes) }
        }.trim()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, t.title.ifBlank { "DC recorder" })
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir letra y acordes"))
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startRecording()
    }

    fun toggleRecord() {
        if (recording) { stopRecording(); return }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) startRecording() else permission.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun togglePlay() {
        if (playing) { player?.pause(); playing = false; return }
        val p = player ?: MediaPlayer().apply {
            setDataSource(file.absolutePath); prepare()
            setOnCompletionListener { playing = false; pos = 0; seekTo(0) }
        }.also { player = it }
        p.start(); playing = true
    }

    LaunchedEffect(recording) {
        while (recording) { elapsed = baseMs + (System.currentTimeMillis() - startedAt); delay(200) }
    }
    LaunchedEffect(playing) {
        while (playing) { pos = player?.currentPosition ?: 0; delay(200) }
    }
    LaunchedEffect(t) { delay(300); store.save(t) }
    DisposableEffect(Unit) {
        onDispose {
            if (recording) { t = t.copy(durationMs = recorder.stop()) }
            player?.release()
            store.save(t)
        }
    }
    BackHandler { leave(onBack) }

    val locale = remember { Locale.forLanguageTag("es-AR") }
    val sizeBytes = if (file.exists()) file.length() else 0L

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { leave(onBack) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { leave(onInspiration) }) {
                Icon(Icons.Default.Star, contentDescription = "Inspiración", tint = Gold)
            }
            Box {
                IconButton(onClick = { shareMenu = true }) {
                    Icon(Icons.Default.Share, contentDescription = "Compartir")
                }
                DropdownMenu(expanded = shareMenu, onDismissRequest = { shareMenu = false }) {
                    DropdownMenuItem(text = { Text("Compartir audio") }, onClick = { shareMenu = false; shareAudio() })
                    DropdownMenuItem(text = { Text("Compartir letra y acordes") }, onClick = { shareMenu = false; shareText() })
                }
            }
            IconButton(onClick = { trash() }) {
                Icon(Icons.Default.Delete, contentDescription = "Mover a la papelera", tint = Muted)
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardBg).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    fmtTime(elapsed), fontSize = 44.sp, fontWeight = FontWeight.Light,
                    color = if (recording) Rec else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    if (!recording && elapsed > 0) {
                        Box(
                            Modifier.size(52.dp).clip(CircleShape).background(ChipBg).clickable { togglePlay() },
                            contentAlignment = Alignment.Center
                        ) {
                            if (playing) Text("❚❚", fontSize = 16.sp, color = Gold)
                            else Icon(Icons.Default.PlayArrow, contentDescription = "Reproducir", tint = Gold)
                        }
                    }
                    Box(
                        Modifier.size(76.dp).clip(CircleShape).background(ChipBg).clickable { toggleRecord() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (recording) Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(Rec))
                        else Box(Modifier.size(32.dp).clip(CircleShape).background(Rec))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    when {
                        recording -> "Grabando…"
                        elapsed > 0 -> "Tocá el círculo para seguir grabando"
                        else -> "Tocá el círculo para grabar"
                    }, fontSize = 13.sp, color = Muted
                )
                if (playing || (pos > 0 && elapsed > 0)) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (pos.toFloat() / (player?.duration ?: 1).coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(), color = Gold, trackColor = ChipBg
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).clickable { t = t.copy(done = !t.done) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CheckCircle(t.done, { t = t.copy(done = !t.done) })
                Spacer(Modifier.width(12.dp))
                Text(if (t.done) "Terminada" else "Marcar como terminada", color = if (t.done) Gold else MaterialTheme.colorScheme.onSurface)
            }

            Spacer(Modifier.height(16.dp))
            Field("Título", t.title, { t = t.copy(title = it) })
            Spacer(Modifier.height(12.dp))
            Field("Álbum", t.album, { t = t.copy(album = it) })
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("Capo", t.capo, { t = t.copy(capo = it) }, Modifier.weight(1f))
                Field("Tempo (bpm)", t.tempo, { t = t.copy(tempo = it) }, Modifier.weight(1f), number = true)
            }
            Spacer(Modifier.height(12.dp))
            Field("Acordes", t.chords, { t = t.copy(chords = it) }, mono = true, minLines = 4)
            Spacer(Modifier.height(12.dp))
            Field("Letra", t.lyrics, { t = t.copy(lyrics = it) }, minLines = 8)
            Spacer(Modifier.height(12.dp))
            Field("Anotaciones", t.notes, { t = t.copy(notes = it) }, minLines = 3)

            Spacer(Modifier.height(20.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBg).padding(16.dp)) {
                Text("Información", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Gold)
                Spacer(Modifier.height(8.dp))
                val created = Date(t.createdAt)
                InfoRow("Fecha de creación", SimpleDateFormat("d 'de' MMMM 'de' yyyy", locale).format(created))
                InfoRow("Hora", SimpleDateFormat("HH:mm", locale).format(created))
                InfoRow("Año", SimpleDateFormat("yyyy", locale).format(created))
                InfoRow("Duración", fmtTime(elapsed))
                InfoRow("Tamaño", fmtSize(sizeBytes))
                InfoRow("Formato", "WAV · 44,1 kHz · mono")
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, color = Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp)
    }
}
