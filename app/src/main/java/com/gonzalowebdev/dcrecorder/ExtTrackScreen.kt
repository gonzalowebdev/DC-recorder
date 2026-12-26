package com.gonzalowebdev.dcrecorder

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Letra, acordes y anotaciones de una canción de la Biblioteca. Se guardan aparte; el archivo no se toca. */
@Composable
fun ExtTrackScreen(ext: ExtLibrary, folderPath: String, trackPath: String, onBack: () -> Unit, onRead: () -> Unit) {
    val folder = ext.folders.firstOrNull { it.path == folderPath }
    val track = folder?.tracks?.firstOrNull { it.path == trackPath }
    if (folder == null || track == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    var n by remember { mutableStateOf(ext.note(trackPath)) }
    fun persist() = ext.saveNote(trackPath, n, track)

    LaunchedEffect(n) { delay(300); persist() }
    DisposableEffect(Unit) { onDispose { persist() } }
    BackHandler { persist(); onBack() }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { persist(); onBack() }) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Volver") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { persist(); onRead() }) { Text("Leer", color = Accent) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            MetalPanel(Modifier.fillMaxWidth(), 16.dp) {
                Text(track.title, fontFamily = Hand, fontSize = 24.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (track.artist.isNotBlank()) Text(track.artist, fontSize = 14.sp, color = MutedC)
                Spacer(Modifier.height(4.dp))
                Text("${folder.name} · ${fmtTime(track.durationMs)}", fontSize = 12.sp, color = MutedC)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeviceKey(
                        onClick = { Player.playQueue(ext.queue(folder), folder.tracks.indexOf(track)) },
                        kind = "red", modifier = Modifier.weight(1f)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_play), contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp)); Text("Reproducir", fontSize = 14.sp)
                        }
                    }
                    DeviceKey(onClick = { persist(); onRead() }, modifier = Modifier.weight(1f)) {
                        Text("Leer letra", fontSize = 14.sp)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Field("Capo", n.capo, { n = n.copy(capo = it) }, Modifier.weight(1f))
                Field("Tempo (bpm)", n.tempo, { n = n.copy(tempo = it) }, Modifier.weight(1f), number = true)
            }
            Spacer(Modifier.height(12.dp))
            Field("Acordes", n.chords, { n = n.copy(chords = it) }, mono = true, minLines = 4)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Transponer acordes", fontSize = 13.sp, color = MutedC, modifier = Modifier.weight(1f))
                TextButton(onClick = { n = n.copy(chords = transposeChordText(n.chords, -1)) }) { Text("−1", color = Accent) }
                TextButton(onClick = { n = n.copy(chords = transposeChordText(n.chords, 1)) }) { Text("+1", color = Accent) }
            }
            Field("Letra", n.lyrics, { n = n.copy(lyrics = it) }, minLines = 8)
            Spacer(Modifier.height(12.dp))
            Field("Anotaciones", n.notes, { n = n.copy(notes = it) }, minLines = 3)
            Spacer(Modifier.height(32.dp))
        }
    }
}
