@file:OptIn(ExperimentalMaterial3Api::class)

package com.gonzalowebdev.dcrecorder

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f)

@Composable
fun SeekBar(modifier: Modifier = Modifier) {
    Slider(
        value = Player.positionMs.toFloat().coerceIn(0f, Player.durationMs.toFloat().coerceAtLeast(1f)),
        onValueChange = { Player.seekTo(it.toInt()) },
        valueRange = 0f..Player.durationMs.toFloat().coerceAtLeast(1f),
        colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold, inactiveTrackColor = ChipBg),
        modifier = modifier
    )
}

@Composable
fun SpeedChips() {
    val chipColors = FilterChipDefaults.filterChipColors(selectedContainerColor = Gold, selectedLabelColor = OnGold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SPEEDS.forEach { v ->
            FilterChip(
                selected = Player.speed == v, onClick = { Player.changeSpeed(v) },
                label = { Text(if (v == 1f) "1×" else "${v}×") }, colors = chipColors
            )
        }
    }
}

@Composable
fun MiniPlayer(onOpen: () -> Unit) {
    val cur = Player.current ?: return
    Column(Modifier.fillMaxWidth().background(CardBg).clickable(onClick = onOpen)) {
        LinearProgressIndicator(
            progress = { if (Player.durationMs > 0) (Player.positionMs.toFloat() / Player.durationMs).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(2.dp), color = Gold, trackColor = ChipBg
        )
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniReels(Player.playing)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(cur.title, fontSize = 20.sp, fontFamily = Hand, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(cur.subtitle, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { Player.togglePlay() }) {
                Icon(if (Player.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Reproducir/pausar", tint = Gold)
            }
            IconButton(onClick = { Player.next() }) { Icon(Icons.Filled.SkipNext, contentDescription = "Siguiente") }
            IconButton(onClick = { Player.stopAll() }) { Icon(Icons.Filled.Close, contentDescription = "Cerrar", tint = Muted) }
        }
    }
}

@Composable
fun PlayerScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val cur = Player.current

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
            Text("Reproduciendo", fontSize = 28.sp, fontFamily = Hand)
        }
        if (cur == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No hay nada en reproducción", color = Muted) }
            return
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF2E2E33), Color(0xFF1B1B1E))))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp)).padding(14.dp)
        ) {
            CassetteView(
                title = cur.title, spinning = Player.playing,
                progress = if (Player.durationMs > 0) Player.positionMs.toFloat() / Player.durationMs else 0f,
                accent = spineColor(cur.songId), modifier = Modifier.fillMaxWidth()
            )
            Text(
                cur.subtitle, fontSize = 12.sp, color = Muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp)
            )
            LcdPanel(
                time = fmtTime(Player.positionMs.toLong()), status = if (Player.playing) "PLAY" else "PAUSA",
                take = "${Player.index + 1}/${Player.queue.size}", recording = false, modifier = Modifier.fillMaxWidth()
            )
            SeekBar(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceKey(onClick = { Player.toggleShuffle() }, active = Player.shuffle, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Shuffle, contentDescription = "Aleatorio", tint = if (Player.shuffle) Gold else Color.White)
                }
                DeviceKey(onClick = { Player.prev() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "Anterior", tint = Color.White)
                }
                DeviceKey(onClick = { Player.togglePlay() }, active = Player.playing, modifier = Modifier.weight(1.4f)) {
                    Icon(if (Player.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Reproducir/pausar", tint = Color.White)
                }
                DeviceKey(onClick = { Player.next() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Siguiente", tint = Color.White)
                }
                DeviceKey(onClick = { Player.cycleRepeat() }, active = Player.repeat != 0, modifier = Modifier.weight(1f)) {
                    Icon(if (Player.repeat == 2) Icons.Filled.RepeatOne else Icons.Filled.Repeat, contentDescription = "Repetir", tint = if (Player.repeat == 0) Color.White else Gold)
                }
            }
            Spacer(Modifier.height(8.dp))
            SpeedChips()
        }
        Text("En cola", fontSize = 22.sp, fontFamily = Hand, color = Gold, modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 0.dp))
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            itemsIndexed(Player.queue) { i, q ->
                Row(
                    Modifier.fillMaxWidth().clickable { Player.jump(i) }.padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(q.title, fontSize = 22.sp, fontFamily = Hand, color = if (i == Player.index) Gold else Paper, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(q.subtitle, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(fmtTime(q.durationMs), fontSize = 12.sp, color = Muted)
                }
            }
        }
    }
}
