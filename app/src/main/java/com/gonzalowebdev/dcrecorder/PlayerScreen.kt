@file:OptIn(ExperimentalMaterial3Api::class)

package com.gonzalowebdev.dcrecorder

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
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
            Column(Modifier.weight(1f)) {
                Text(cur.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            Text("Reproduciendo", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        }
        if (cur == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No hay nada en reproducción", color = Muted) }
            return
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.size(120.dp))
            Spacer(Modifier.height(12.dp))
            Text(cur.title, fontSize = 22.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(cur.subtitle, fontSize = 14.sp, color = Muted)
            SeekBar(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Text(fmtTime(Player.positionMs.toLong()), fontSize = 12.sp, color = Muted)
                Spacer(Modifier.weight(1f))
                Text(fmtTime(Player.durationMs.toLong()), fontSize = 12.sp, color = Muted)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconButton(onClick = { Player.toggleShuffle() }) {
                    Icon(Icons.Filled.Shuffle, contentDescription = "Aleatorio", tint = if (Player.shuffle) Gold else Muted)
                }
                IconButton(onClick = { Player.prev() }) { Icon(Icons.Filled.SkipPrevious, contentDescription = "Anterior", modifier = Modifier.size(32.dp)) }
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(Gold).clickable { Player.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(if (Player.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Reproducir/pausar", tint = OnGold, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { Player.next() }) { Icon(Icons.Filled.SkipNext, contentDescription = "Siguiente", modifier = Modifier.size(32.dp)) }
                IconButton(onClick = { Player.cycleRepeat() }) {
                    Icon(
                        if (Player.repeat == 2) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        contentDescription = "Repetir", tint = if (Player.repeat == 0) Muted else Gold
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            SpeedChips()
        }
        Text("En cola", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Gold, modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 4.dp))
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            itemsIndexed(Player.queue) { i, q ->
                Row(
                    Modifier.fillMaxWidth().clickable { Player.jump(i) }.padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(q.title, fontSize = 15.sp, color = if (i == Player.index) Gold else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(q.subtitle, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(fmtTime(q.durationMs), fontSize = 12.sp, color = Muted)
                }
            }
        }
    }
}
