@file:OptIn(ExperimentalMaterial3Api::class)

package com.gonzalowebdev.dcrecorder

import android.Manifest
import androidx.compose.ui.res.painterResource
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date

private val KINDS = listOf("Idea", "Intro", "Estrofa", "Pre-estribillo", "Estribillo", "Puente", "Solo", "Final", "Demo completa")

private fun headphonesConnected(ctx: Context): Boolean {
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
    }
}

@Composable
fun DetailScreen(
    initial: Song,
    lib: Library,
    autoRecord: Boolean,
    onBack: () -> Unit,
    onInspiration: () -> Unit,
    onReading: () -> Unit,
    onPlayer: () -> Unit
) {
    val context = LocalContext.current
    val store = lib.store
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("dc", Context.MODE_PRIVATE) }

    var s by remember { mutableStateOf(initial) }
    var activeId by remember { mutableStateOf(initial.takes.lastOrNull()?.id) }
    var recording by remember { mutableStateOf(false) }
    var counting by remember { mutableStateOf(false) }
    var recStart by remember { mutableLongStateOf(0L) }
    var recBase by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var recorder by remember { mutableStateOf<WavRecorder?>(null) }
    var backing by remember { mutableStateOf<MediaPlayer?>(null) }
    var backingId by remember { mutableStateOf<String?>(null) }
    var backingMenu by remember { mutableStateOf(false) }

    var metroOn by remember { mutableStateOf(prefs.getBoolean("metro_on", false)) }
    var countIn by remember { mutableStateOf(prefs.getBoolean("count_in", false)) }
    var mode by remember { mutableIntStateOf(prefs.getInt("metro_mode", 0)) }
    var beats by remember { mutableIntStateOf(prefs.getInt("metro_beats", 4)) }
    var beat by remember { mutableIntStateOf(-1) }
    var testing by remember { mutableStateOf(false) }
    val metronome = remember { Metronome(context) }
    val bpm = (s.tempo.trim().toIntOrNull() ?: 100).coerceIn(30, 300)

    var shareMenu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Take?>(null) }
    var renameText by remember { mutableStateOf("") }
    var kindFor by remember { mutableStateOf<Take?>(null) }
    var trimFor by remember { mutableStateOf<Take?>(null) }
    var deleteFor by remember { mutableStateOf<Take?>(null) }
    var playlistFor by remember { mutableStateOf<Take?>(null) }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val activeTake = s.takes.firstOrNull { it.id == activeId }

    fun persist(final: Boolean) {
        val clean = s.copy(takes = s.takes.filter { it.durationMs > 0 })
        if (clean.isEmptyDraft) {
            if (final) {
                store.delete(clean)
                s.takes.forEach { store.audioFile(it.id).delete() }
            }
        } else {
            store.save(clean)
            if (final) s.takes.filter { it.durationMs <= 0 }.forEach { store.audioFile(it.id).delete() }
        }
    }

    fun beginRecording() {
        var id = activeId
        if (id == null) {
            val tk = Take(name = "Toma ${s.takes.size + 1}")
            s = s.copy(takes = s.takes + tk)
            id = tk.id
            activeId = id
        }
        val f = store.audioFile(id)
        Player.pause()
        try {
            ContextCompat.startForegroundService(context, Intent(context, RecordingService::class.java))
        } catch (e: Exception) {
        }
        recBase = WavRecorder.durationMs(f)
        recStart = System.currentTimeMillis()
        val r = WavRecorder(f)
        r.start()
        recorder = r
        recording = true
        val b = backingId
        if (b != null) {
            val bf = store.audioFile(b)
            if (bf.exists()) {
                backing = runCatching {
                    MediaPlayer().apply { setDataSource(bf.absolutePath); prepare(); start() }
                }.getOrNull()
            }
        }
    }

    fun stopRecording() {
        if (!recording) return
        val d = recorder?.stop() ?: 0L
        recorder = null
        recording = false
        context.stopService(Intent(context, RecordingService::class.java))
        backing?.release()
        backing = null
        if (!testing) { metronome.stop(); beat = -1 }
        val id = activeId
        if (id != null) {
            s = if (d <= 0L) {
                store.audioFile(id).delete()
                s.copy(takes = s.takes.filter { it.id != id }).also { activeId = it.takes.lastOrNull()?.id }
            } else {
                s.copy(takes = s.takes.map { if (it.id == id) it.copy(durationMs = d) else it })
            }
        }
    }

    fun metroStart(countInBars: Boolean) {
        beat = -1
        metronome.start(bpm, beats, mode != 0) { i, inBar ->
            beat = inBar
            if (countInBars && counting && i >= beats) {
                counting = false
                beginRecording()
                if (!metroOn) { metronome.stop(); beat = -1 }
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.RECORD_AUDIO] == true) pending?.invoke()
        pending = null
    }

    fun withMic(action: () -> Unit) {
        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (ok) action() else {
            pending = action
            permLauncher.launch(
                if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
                else arrayOf(Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    fun pressRecord() {
        if (recording) { stopRecording(); return }
        if (counting) { counting = false; metronome.stop(); beat = -1; return }
        withMic {
            if (testing) { testing = false; metronome.stop() }
            if (countIn) { counting = true; metroStart(true) }
            else { beginRecording(); if (metroOn) metroStart(false) }
        }
    }

    fun toggleTest() {
        if (recording || counting) return
        if (testing) { testing = false; metronome.stop(); beat = -1 }
        else { testing = true; metroStart(false) }
    }

    fun newTake() {
        if (recording || counting) return
        val tk = Take(name = "Toma ${s.takes.size + 1}")
        s = s.copy(takes = s.takes + tk)
        activeId = tk.id
    }

    fun stepTake(d: Int) {
        if (recording || counting || s.takes.isEmpty()) return
        val i = s.takes.indexOfFirst { it.id == activeId }
        activeId = s.takes[(i + d).coerceIn(0, s.takes.lastIndex)].id
    }

    fun pressStop() {
        when {
            recording -> stopRecording()
            counting -> { counting = false; metronome.stop(); beat = -1 }
            testing -> toggleTest()
            Player.current?.songId == s.id -> Player.stopAll()
        }
    }

    fun leave(action: () -> Unit) {
        stopRecording()
        counting = false
        metronome.stop()
        persist(true)
        action()
    }

    fun shareTakeAudio(tk: Take) {
        val f = store.audioFile(tk.id)
        if (!f.exists()) { Toast.makeText(context, "Esa toma no tiene audio", Toast.LENGTH_SHORT).show(); return }
        val out = cacheShareFile(context, "${safeName(s.title, "DC recorder")} - ${safeName(tk.name, "Toma")}.wav")
        f.copyTo(out, overwrite = true)
        shareFile(context, out, "audio/wav", "Compartir audio")
    }

    fun exportM4a(tk: Take) {
        val f = store.audioFile(tk.id)
        if (!f.exists()) return
        Toast.makeText(context, "Exportando a M4A…", Toast.LENGTH_SHORT).show()
        scope.launch(Dispatchers.IO) {
            val out = cacheShareFile(context, "${safeName(s.title, "DC recorder")} - ${safeName(tk.name, "Toma")}.m4a")
            val ok = runCatching { wavToM4a(f, out) }.isSuccess
            withContext(Dispatchers.Main) {
                if (ok) shareFile(context, out, "audio/mp4", "Compartir M4A")
                else Toast.makeText(context, "No se pudo exportar", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun shareZip() {
        val clean = s.copy(takes = s.takes.filter { it.durationMs > 0 })
        Toast.makeText(context, "Preparando ZIP…", Toast.LENGTH_SHORT).show()
        scope.launch(Dispatchers.IO) {
            val out = cacheShareFile(context, "${safeName(s.title, "DC recorder")}.zip")
            exportZip(store, listOf(clean), out)
            withContext(Dispatchers.Main) { shareFile(context, out, "application/zip", "Compartir carpeta") }
        }
    }

    fun playTake(tk: Take) {
        if (recording || counting) return
        val cur = Player.current
        if (cur != null && cur.takeId == tk.id) { Player.togglePlay(); return }
        val items = lib.forSong(s.copy(takes = s.takes.filter { it.durationMs > 0 }), true)
        val idx = items.indexOfFirst { it.takeId == tk.id }
        Player.playQueue(items, idx.coerceAtLeast(0), false)
    }

    LaunchedEffect(recording) {
        while (recording) { nowMs = System.currentTimeMillis(); delay(200) }
    }
    LaunchedEffect(metroOn, countIn, mode, beats) {
        prefs.edit().putBoolean("metro_on", metroOn).putBoolean("count_in", countIn)
            .putInt("metro_mode", mode).putInt("metro_beats", beats).apply()
    }
    LaunchedEffect(s) { delay(300); persist(false) }
    LaunchedEffect(Unit) { if (autoRecord) withMic { beginRecording() } }
    DisposableEffect(Unit) {
        onDispose {
            if (recording) stopRecording()
            metronome.release()
            backing?.release()
            persist(true)
        }
    }
    BackHandler { leave(onBack) }

    val shownMs = if (recording) recBase + (nowMs - recStart) else (activeTake?.durationMs ?: 0L)
    val totalSize = s.takes.sumOf { t -> store.audioFile(t.id).let { if (it.exists()) it.length() else 0L } }
    val hasPhones = remember(mode) { headphonesConnected(context) }
    val busy = recording || counting

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { leave(onBack) }) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Volver") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { leave(onReading) }) { Text("Leer", color = Accent) }
            IconButton(onClick = { leave(onInspiration) }) { Icon(painterResource(R.drawable.ic_star), contentDescription = "Inspiración", tint = Accent) }
            Box {
                IconButton(onClick = { shareMenu = true }) { Icon(painterResource(R.drawable.ic_share), contentDescription = "Compartir") }
                DropdownMenu(expanded = shareMenu, onDismissRequest = { shareMenu = false }) {
                    DropdownMenuItem(text = { Text("Compartir letra y acordes") }, onClick = {
                        shareMenu = false
                        shareText(context, s.title.ifBlank { "DC recorder" }, songText(s), "Compartir letra y acordes")
                    })
                    DropdownMenuItem(text = { Text("Compartir carpeta (ZIP)") }, onClick = { shareMenu = false; shareZip() })
                }
            }
            IconButton(onClick = {
                stopRecording()
                s = s.copy(deletedAt = System.currentTimeMillis())
                store.save(s.copy(takes = s.takes.filter { it.durationMs > 0 }))
                onBack()
            }) { Icon(painterResource(R.drawable.ic_trash), contentDescription = "Mover a la papelera", tint = MutedC) }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            // ---- Grabador ----
            val playingActive = Player.current?.takeId == activeId && Player.playing
            val lcdMs = when {
                recording -> shownMs
                Player.current?.takeId == activeId -> Player.positionMs.toLong()
                else -> activeTake?.durationMs ?: 0L
            }
            val takeIdx = s.takes.indexOfFirst { it.id == activeId }
            val tapeProgress = when {
                Player.current?.takeId == activeId && Player.durationMs > 0 -> Player.positionMs.toFloat() / Player.durationMs
                recording -> 0.5f
                else -> 0f
            }
            RecorderPanel(recording = recording) {
                Recess(Modifier.fillMaxWidth()) {
                    CassetteView(
                        title = s.title, spinning = recording || playingActive, progress = tapeProgress,
                        accent = spineColor(s.id), modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(12.dp))
                LcdPanel(
                    time = fmtTime(lcdMs),
                    status = when { playingActive -> "PLAY"; counting -> "CUENTA"; else -> "STOP" },
                    take = if (takeIdx >= 0) "TOMA ${takeIdx + 1}/${s.takes.size}" else "SIN TOMA",
                    recording = recording, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeviceKey(onClick = { stepTake(-1) }, enabled = !busy, modifier = Modifier.weight(1f)) {
                        Icon(painterResource(R.drawable.ic_prev), contentDescription = "Toma anterior", tint = KeyInk)
                    }
                    DeviceKey(onClick = { pressRecord() }, active = recording || counting, kind = "red", modifier = Modifier.weight(1f)) {
                        Icon(painterResource(R.drawable.ic_record), contentDescription = "Grabar", tint = Cream)
                    }
                    DeviceKey(
                        onClick = { activeTake?.let { playTake(it) } },
                        enabled = (activeTake?.durationMs ?: 0L) > 0 && !busy, active = playingActive,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(if (playingActive) painterResource(R.drawable.ic_pause) else painterResource(R.drawable.ic_play), contentDescription = "Reproducir", tint = KeyInk)
                    }
                    DeviceKey(onClick = { pressStop() }, modifier = Modifier.weight(1f)) {
                        Icon(painterResource(R.drawable.ic_stop), contentDescription = "Detener", tint = KeyInk)
                    }
                    DeviceKey(onClick = { stepTake(1) }, enabled = !busy, modifier = Modifier.weight(1f)) {
                        Icon(painterResource(R.drawable.ic_next), contentDescription = "Toma siguiente", tint = KeyInk)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ToggleKey(selected = false, onClick = { if (!busy) newTake() }, label = { Text("Nueva toma") })
                    val others = s.takes.filter { it.durationMs > 0 && it.id != activeId }
                    if (others.isNotEmpty()) {
                        Box {
                            ToggleKey(
                                selected = backingId != null, onClick = { if (!busy) backingMenu = true },
                                label = { Text("Acompañar: ${s.takes.firstOrNull { it.id == backingId }?.name ?: "ninguna"}") }
                            )
                            DropdownMenu(expanded = backingMenu, onDismissRequest = { backingMenu = false }) {
                                DropdownMenuItem(text = { Text("Ninguna") }, onClick = { backingId = null; backingMenu = false })
                                others.forEach { o ->
                                    DropdownMenuItem(text = { Text(o.name.ifBlank { "Toma" }) }, onClick = { backingId = o.id; backingMenu = false })
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    when {
                        recording -> "Grabando… apretá STOP para detener"
                        counting -> "Cuenta previa… apretá STOP para cancelar"
                        (activeTake?.durationMs ?: 0L) > 0 -> "REC sigue grabando sobre esta toma"
                        else -> "Apretá REC para grabar"
                    }, fontSize = 13.sp, color = MutedC
                )
                if (backingId != null) {
                    Spacer(Modifier.height(4.dp))
                    Text("Usá auriculares para que el acompañamiento no se grabe.", fontSize = 12.sp, color = MutedC)
                }
            }

            // ---- Metrónomo ----
            Spacer(Modifier.height(16.dp))
            MetalPanel(Modifier.fillMaxWidth(), 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Metrónomo · $bpm bpm", fontSize = 17.sp, color = OnPanel, modifier = Modifier.weight(1f))
                    ToggleKey(selected = testing, onClick = { toggleTest() }, label = { Text(if (testing) "Detener" else "Probar") })
                }
                if (s.tempo.isBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Completá el campo Tempo para usar tu bpm (hoy: 100).", fontSize = 12.sp, color = MutedC)
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    repeat(beats) { i ->
                        Box(
                            Modifier.padding(horizontal = 8.dp).size(22.dp).clip(CircleShape)
                                .background(if (beat == i) (if (i == 0) Color(0xFFFF5A4D) else Color(0xFFFF9A90)) else Color(0xFF3A1D1D))
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                SettingRow("Usar al grabar") { SlideSwitch(metroOn) { metroOn = it } }
                SettingRow("Cuenta previa") { SlideSwitch(countIn) { countIn = it } }
                Spacer(Modifier.height(12.dp))
                Text("Cómo se marca", fontSize = 12.sp, color = MutedC)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Visual", "Sonido", "Ambos").forEachIndexed { i, label ->
                        ToggleKey(selected = mode == i, onClick = { mode = i }, label = { Text(label) }, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Tiempos por compás", fontSize = 12.sp, color = MutedC)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4, 6).forEach { n ->
                        ToggleKey(selected = beats == n, onClick = { beats = n }, label = { Text("$n") }, modifier = Modifier.weight(1f))
                    }
                }
                if (mode != 0 && !hasPhones) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Sin auriculares el sonido del metrónomo se mezcla con la grabación. Usá el modo Visual.",
                        fontSize = 12.sp, color = Color(0xFFFF9C8F)
                    )
                }
            }

            // ---- Tomas ----
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tomas", fontSize = 20.sp, color = Accent, modifier = Modifier.weight(1f))
                if (s.withAudio.isNotEmpty()) {
                    ToggleKey(selected = false, onClick = {
                        if (!busy) Player.playQueue(lib.forSong(s.copy(takes = s.withAudio), true))
                    }, label = { Text("Reproducir todas") })
                }
            }
            Spacer(Modifier.height(10.dp))
            if (s.takes.isEmpty()) {
                Text("Todavía no hay tomas. Grabá para crear la primera.", fontSize = 13.sp, color = MutedC)
            }
            s.takes.forEach { tk ->
                key(tk.id) {
                    var menu by remember { mutableStateOf(false) }
                    val file = store.audioFile(tk.id)
                    val size = if (file.exists()) file.length() else 0L
                    val isActive = tk.id == activeId
                    val playingThis = Player.current?.takeId == tk.id && Player.playing
                    val rowShape = RoundedCornerShape(6.dp)
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp).shadow(3.dp, rowShape).clip(rowShape)
                            .background(Brush.verticalGradient(listOf(Paper, PaperDark)))
                            .border(BorderStroke(if (isActive) 2.dp else 1.dp, if (isActive) Gold else PaperEdge), rowShape)
                            .clickable { if (!busy) activeId = tk.id }
                            .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 0.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(Ink)
                                .clickable(enabled = tk.durationMs > 0) { playTake(tk) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (playingThis) painterResource(R.drawable.ic_pause) else painterResource(R.drawable.ic_play), contentDescription = "Reproducir",
                                tint = if (tk.durationMs > 0) Paper else InkSoft
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                tk.name.ifBlank { "Toma" } + if (tk.kind.isNotBlank()) " · ${tk.kind}" else "",
                                fontFamily = Hand, fontSize = 16.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (tk.durationMs > 0) "${fmtTime(tk.durationMs)} · ${fmtSize(size)}" else "Vacía",
                                fontFamily = Hand, fontSize = 12.sp, color = InkSoft
                            )
                            Text(fmtDateTime(tk.createdAt), fontFamily = Hand, fontSize = 11.sp, color = InkSoft)
                        }
                        IconButton(onClick = { s = s.copy(takes = s.takes.map { if (it.id == tk.id) it.copy(favorite = !it.favorite) else it.copy(favorite = false) }) }) {
                            Icon(if (tk.favorite) painterResource(R.drawable.ic_star) else painterResource(R.drawable.ic_star_outline), contentDescription = "Favorita", tint = if (tk.favorite) Accent else InkSoft)
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(painterResource(R.drawable.ic_more), contentDescription = "Más", tint = InkSoft) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Renombrar") }, onClick = { menu = false; renameText = tk.name; renaming = tk })
                                DropdownMenuItem(text = { Text("Tipo de toma") }, onClick = { menu = false; kindFor = tk })
                                if (tk.durationMs > 0) {
                                    DropdownMenuItem(text = { Text("Recortar (crea una copia)") }, onClick = { menu = false; trimFor = tk })
                                    DropdownMenuItem(text = { Text("Agregar a lista") }, onClick = { menu = false; playlistFor = tk })
                                    DropdownMenuItem(text = { Text("Compartir audio (WAV)") }, onClick = { menu = false; shareTakeAudio(tk) })
                                    DropdownMenuItem(text = { Text("Exportar M4A") }, onClick = { menu = false; exportM4a(tk) })
                                }
                                DropdownMenuItem(text = { Text("Eliminar toma", color = Rec) }, onClick = { menu = false; deleteFor = tk })
                            }
                        }
                    }
                }
            }
            if (Player.current?.songId == s.id) {
                MetalPanel(Modifier.fillMaxWidth(), 12.dp) {
                    SeekBar(Modifier.fillMaxWidth())
                    SpeedChips()
                }
            }

            // ---- Datos ----
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).clickable { s = s.copy(done = !s.done) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CheckCircle(s.done, { s = s.copy(done = !s.done) })
                Spacer(Modifier.width(12.dp))
                Text(if (s.done) "Terminada" else "Marcar como terminada", color = if (s.done) Accent else MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(16.dp))
            Field("Título", s.title, { s = s.copy(title = it) }, hand = true)
            Spacer(Modifier.height(12.dp))
            Field("Álbum", s.album, { s = s.copy(album = it) })
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("Capo", s.capo, { s = s.copy(capo = it) }, Modifier.weight(1f))
                Field("Tempo (bpm)", s.tempo, { s = s.copy(tempo = it) }, Modifier.weight(1f), number = true)
            }
            Spacer(Modifier.height(12.dp))
            Field("Acordes", s.chords, { s = s.copy(chords = it) }, mono = true, minLines = 4)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Transponer acordes", fontSize = 13.sp, color = MutedC, modifier = Modifier.weight(1f))
                TextButton(onClick = { s = s.copy(chords = transposeChordText(s.chords, -1)) }) { Text("−1", color = Accent) }
                TextButton(onClick = { s = s.copy(chords = transposeChordText(s.chords, 1)) }) { Text("+1", color = Accent) }
            }
            Field("Letra", s.lyrics, { s = s.copy(lyrics = it) }, minLines = 8)
            Spacer(Modifier.height(12.dp))
            Field("Anotaciones", s.notes, { s = s.copy(notes = it) }, minLines = 3)

            Spacer(Modifier.height(20.dp))
            MetalPanel(Modifier.fillMaxWidth(), 16.dp) {
                Text("Información", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Accent)
                Spacer(Modifier.height(8.dp))
                val created = Date(s.createdAt)
                InfoRow("Fecha de creación", SimpleDateFormat("d 'de' MMMM 'de' yyyy", ES).format(created))
                InfoRow("Hora", SimpleDateFormat("HH:mm", ES).format(created))
                InfoRow("Año", SimpleDateFormat("yyyy", ES).format(created))
                InfoRow("Tomas", "${s.withAudio.size}")
                InfoRow("Duración total", fmtTime(s.totalMs))
                InfoRow("Tamaño total", fmtSize(totalSize))
                InfoRow("Formato", "WAV · 44,1 kHz · mono")
            }
            Spacer(Modifier.height(32.dp))
        }
        MiniPlayer(onOpen = { leave(onPlayer) })
    }

    // ---- Diálogos ----
    renaming?.let { tk ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Renombrar toma") },
            text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    s = s.copy(takes = s.takes.map { if (it.id == tk.id) it.copy(name = renameText.trim()) else it })
                    renaming = null
                }) { Text("Guardar", color = Accent) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancelar") } }
        )
    }
    kindFor?.let { tk ->
        AlertDialog(
            onDismissRequest = { kindFor = null },
            title = { Text("Tipo de toma") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    (listOf("") + KINDS).forEach { k ->
                        Text(
                            if (k.isEmpty()) "Sin tipo" else k,
                            Modifier.fillMaxWidth().clickable {
                                s = s.copy(takes = s.takes.map { if (it.id == tk.id) it.copy(kind = k) else it })
                                kindFor = null
                            }.padding(vertical = 12.dp),
                            fontSize = 16.sp, color = if (tk.kind == k) Accent else Color.Unspecified
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { kindFor = null }) { Text("Cerrar") } }
        )
    }
    trimFor?.let { tk ->
        var range by remember(tk.id) { mutableStateOf(0f..tk.durationMs.toFloat()) }
        AlertDialog(
            onDismissRequest = { trimFor = null },
            title = { Text("Recortar toma") },
            text = {
                Column {
                    Text("Desde ${fmtTime(range.start.toLong())} hasta ${fmtTime(range.endInclusive.toLong())}")
                    RangeSlider(
                        value = range, onValueChange = { range = it }, valueRange = 0f..tk.durationMs.toFloat(),
                        colors = SliderDefaults.colors(thumbColor = OnPanel, activeTrackColor = Gold, inactiveTrackColor = ChipBg)
                    )
                    Text("Se crea una toma nueva; la original no se modifica.", fontSize = 12.sp, color = MutedC)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val a = range.start.toLong()
                    val b = range.endInclusive.toLong()
                    trimFor = null
                    scope.launch(Dispatchers.IO) {
                        val nt = Take(name = "${tk.name.ifBlank { "Toma" }} (recorte)", kind = tk.kind)
                        trimWav(store.audioFile(tk.id), store.audioFile(nt.id), a, b)
                        val d = WavRecorder.durationMs(store.audioFile(nt.id))
                        withContext(Dispatchers.Main) {
                            if (d > 0) s = s.copy(takes = s.takes + nt.copy(durationMs = d))
                            else store.audioFile(nt.id).delete()
                        }
                    }
                }) { Text("Crear recorte", color = Accent) }
            },
            dismissButton = { TextButton(onClick = { trimFor = null }) { Text("Cancelar") } }
        )
    }
    deleteFor?.let { tk ->
        AlertDialog(
            onDismissRequest = { deleteFor = null },
            text = { Text("¿Eliminar \"${tk.name.ifBlank { "Toma" }}\"? No se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    if (Player.current?.takeId == tk.id) Player.stopAll()
                    store.audioFile(tk.id).delete()
                    s = s.copy(takes = s.takes.filter { it.id != tk.id })
                    if (activeId == tk.id) activeId = s.takes.lastOrNull()?.id
                    deleteFor = null
                }) { Text("Eliminar", color = Rec) }
            },
            dismissButton = { TextButton(onClick = { deleteFor = null }) { Text("Cancelar") } }
        )
    }
    playlistFor?.let { tk ->
        PlaylistPicker(lib, listOf(PlItem(s.id, tk.id)), onDismiss = { playlistFor = null })
    }
}

@Composable
private fun SettingRow(label: String, control: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, color = OnPanel, modifier = Modifier.weight(1f))
        control()
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, color = MutedC, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp)
    }
}
