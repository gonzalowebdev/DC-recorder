package com.gonzalowebdev.dcrecorder

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Gold = Color(0xFFE8B96A)
private val Bg = Color(0xFF0E0E10)
private val Card = Color(0xFF18181B)
private val Rec = Color(0xFFE5484D)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold, onPrimary = Color(0xFF1A1405),
                    background = Bg, surface = Card, onBackground = Color(0xFFF2F2F3),
                    onSurface = Color(0xFFF2F2F3), outline = Color(0xFF3A3A40)
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = Bg) {
                    var tracks by remember { mutableStateOf(store.loadAll()) }
                    var openId by remember { mutableStateOf<String?>(null) }
                    val open = tracks.firstOrNull { it.id == openId }
                    if (open == null) {
                        ListScreen(tracks,
                            onNew = { val t = Track(); store.save(t); tracks = store.loadAll(); openId = t.id },
                            onOpen = { openId = it.id })
                    } else {
                        DetailScreen(open, store) { openId = null; tracks = store.loadAll() }
                    }
                }
            }
        }
    }
}

private fun fmt(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListScreen(tracks: List<Track>, onNew: () -> Unit, onOpen: (Track) -> Unit) {
    Scaffold(
        containerColor = Bg,
        topBar = {
            Text("DC recorder", fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.statusBarsPadding().padding(horizontal = 20.dp, vertical = 18.dp))
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNew, containerColor = Gold, contentColor = Color(0xFF1A1405)) {
                Icon(Icons.Default.Add, contentDescription = "Nueva pista")
            }
        }
    ) { pad ->
        if (tracks.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                Text("Tocá + para grabar tu primera idea", color = Color(0xFF8A8A93))
            }
        } else {
            LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(tracks, key = { it.id }) { t ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card)
                            .clickable { onOpen(t) }.padding(16.dp)
                    ) {
                        Text(t.title.ifBlank { "Sin título" }, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        val meta = listOfNotNull(
                            if (t.durationMs > 0) fmt(t.durationMs) else null,
                            t.capo.takeIf { it.isNotBlank() }?.let { "Capo $it" },
                            t.tempo.takeIf { it.isNotBlank() }?.let { "$it bpm" },
                            SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(t.createdAt))
                        ).joinToString("  ·  ")
                        Text(meta, fontSize = 13.sp, color = Color(0xFF8A8A93))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailScreen(initial: Track, store: Store, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var t by remember { mutableStateOf(initial) }
    var deleted by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var baseMs by remember { mutableLongStateOf(initial.durationMs) }
    var elapsed by remember { mutableLongStateOf(initial.durationMs) }
    val file = remember { store.audioFile(initial.id) }
    val recorder = remember { WavRecorder(file) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }
    var pos by remember { mutableIntStateOf(0) }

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
    LaunchedEffect(t) { delay(300); if (!deleted) store.save(t) }
    DisposableEffect(Unit) {
        onDispose {
            if (recording) { t = t.copy(durationMs = recorder.stop()) }
            player?.release()
            if (!deleted) store.save(t)
        }
    }
    BackHandler { stopRecording(); onBack() }

    val hasAudio = elapsed > 0 || file.exists()

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { stopRecording(); onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { stopRecording(); stopPlayback(); deleted = true; store.delete(t.id); onBack() }) {
                Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = Color(0xFF8A8A93))
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            // Grabación
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(fmt(elapsed), fontSize = 44.sp, fontWeight = FontWeight.Light,
                    color = if (recording) Rec else MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    if (!recording && elapsed > 0) {
                        Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0xFF26262B))
                            .clickable { togglePlay() }, contentAlignment = Alignment.Center) {
                            if (playing) Text("❚❚", fontSize = 16.sp, color = Gold)
                            else Icon(Icons.Default.PlayArrow, contentDescription = "Reproducir", tint = Gold)
                        }
                    }
                    Box(Modifier.size(76.dp).clip(CircleShape).background(Color(0xFF26262B))
                        .clickable { toggleRecord() }, contentAlignment = Alignment.Center) {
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
                    }, fontSize = 13.sp, color = Color(0xFF8A8A93)
                )
                if (playing || (pos > 0 && elapsed > 0)) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (pos.toFloat() / (player?.duration ?: 1).coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(), color = Gold, trackColor = Color(0xFF26262B)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Field("Título", t.title, { t = t.copy(title = it) })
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
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Field(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    number: Boolean = false, mono: Boolean = false, minLines: Int = 1
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        modifier = modifier.fillMaxWidth(), minLines = minLines,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
        textStyle = TextStyle(fontSize = 16.sp, fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Gold, unfocusedBorderColor = Color(0xFF3A3A40),
            focusedLabelColor = Gold, cursorColor = Gold
        )
    )
}
