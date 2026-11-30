package com.gonzalowebdev.dcrecorder

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun ReadingScreen(song: Song, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    var size by remember { mutableFloatStateOf(20f) }
    var shift by remember { mutableIntStateOf(0) }
    var auto by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(0.8f) }
    val scroll = rememberScrollState()

    LaunchedEffect(auto, speed) {
        while (auto) {
            scroll.scrollBy(speed)
            delay(16)
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
            Text(
                song.title.ifBlank { "Sin título" }, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 20.dp)) {
            val meta = listOfNotNull(
                song.album.takeIf { it.isNotBlank() },
                song.capo.takeIf { it.isNotBlank() }?.let { "Capo $it" },
                song.tempo.takeIf { it.isNotBlank() }?.let { "${it} bpm" }
            ).joinToString("  ·  ")
            if (meta.isNotEmpty()) Text(meta, color = Muted, fontSize = 14.sp)
            if (song.chords.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Text(
                    transposeChordText(song.chords, shift), color = Gold,
                    fontFamily = FontFamily.Monospace, fontSize = size.sp, lineHeight = (size * 1.5f).sp
                )
            }
            if (song.lyrics.isNotBlank()) {
                Spacer(Modifier.height(20.dp))
                Text(song.lyrics, fontSize = size.sp, lineHeight = (size * 1.5f).sp)
            }
            if (song.notes.isNotBlank()) {
                Spacer(Modifier.height(20.dp))
                Text(song.notes, color = Muted, fontSize = (size * 0.8f).sp)
            }
            Spacer(Modifier.height(200.dp))
        }
        Column(Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tamaño", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { size = (size - 2f).coerceAtLeast(12f) }) { Text("A−", color = Gold) }
                TextButton(onClick = { size = (size + 2f).coerceAtMost(40f) }) { Text("A+", color = Gold) }
            }
            if (song.chords.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Transponer", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { shift-- }) { Text("−", color = Gold, fontSize = 18.sp) }
                    Text(if (shift > 0) "+$shift" else "$shift", fontSize = 15.sp)
                    TextButton(onClick = { shift++ }) { Text("+", color = Gold, fontSize = 18.sp) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Desplazamiento automático", color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = auto, onCheckedChange = { auto = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = Gold, checkedThumbColor = OnGold)
                )
            }
            if (auto) {
                Slider(
                    value = speed, onValueChange = { speed = it }, valueRange = 0.2f..3f,
                    colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold, inactiveTrackColor = ChipBg)
                )
            }
        }
    }
}
