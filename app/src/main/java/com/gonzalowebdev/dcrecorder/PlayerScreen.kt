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
        colors = SliderDefaults.colors(thumbColor = OnPanel, activeTrackColor = Gold, inactiveTrackColor = ChipBg),
        modifier = modifier
    )
}

@Composable
fun SpeedChips() {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SPEEDS.forEach { v ->
            ToggleKey(
                selected = Player.speed == v, onClick = { Player.changeSpeed(v) },
                label = { Text(if (v == 1f) "1×" else "${v}×") }
            )
        }
    }
}

@Composable
fun MiniPlayer(onOpen: () -> Unit) {
    val cur = Player.current ?: return
    MetalBar(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        LinearProgressIndicator(
            progress = { if (Player.durationMs > 0) (Player.positionMs.toFloat() / Player.durationMs).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(2.dp), color = Accent, trackColor = ChipBg
        )
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniReels(Player.playing)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(cur.title, fontSize = 15.sp, fontFamily = Hand, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(cur.subtitle, fontSize = 12.sp, color = MutedC, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { Player.togglePlay() }) {
                Icon(if (Player.playing) painterResource(R.drawable.ic_pause) else painterResource(R.drawable.ic_play), contentDescription = "Reproducir/pausar", tint = Accent)
            }
            IconButton(onClick = { Player.next() }) { Icon(painterResource(R.drawable.ic_next), contentDescription = "Siguiente") }
            IconButton(onClick = { Player.stopAll() }) { Icon(painterResource(R.drawable.ic_close), contentDescription = "Cerrar", tint = MutedC) }
        }
    }
}

@Composable
fun PlayerScreen(onBack: () -> Unit, onLyrics: (QItem) -> Unit) {
    BackHandler(onBack = onBack)
    val cur = Player.current

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Volver") }
            Text("Reproduciendo", fontSize = 21.sp, fontFamily = Hand)
        }
        if (cur == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No hay nada en reproducción", color = MutedC) }
            return
        }
        RecorderPanel(recording = false) {
            Recess(Modifier.fillMaxWidth()) {
                CassetteView(
                    title = cur.title, spinning = Player.playing,
                    progress = if (Player.durationMs > 0) Player.positionMs.toFloat() / Player.durationMs else 0f,
                    accent = spineColor(cur.songId), modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                cur.subtitle, fontSize = 12.sp, color = MutedC, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp)
            )
            LcdPanel(
                time = fmtTime(Player.positionMs.toLong()), status = if (Player.playing) "PLAY" else "PAUSA",
                take = "${Player.index + 1}/${Player.queue.size}", recording = false, modifier = Modifier.fillMaxWidth()
            )
            SeekBar(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceKey(onClick = { Player.toggleShuffle() }, active = Player.shuffle, modifier = Modifier.weight(1f)) {
                    Icon(painterResource(R.drawable.ic_shuffle), contentDescription = "Aleatorio", tint = if (Player.shuffle) Color(0xFFB45F00) else KeyInk)
                }
                DeviceKey(onClick = { Player.prev() }, modifier = Modifier.weight(1f)) {
                    Icon(painterResource(R.drawable.ic_prev), contentDescription = "Anterior", tint = KeyInk)
                }
                DeviceKey(onClick = { Player.togglePlay() }, active = Player.playing, modifier = Modifier.weight(1f)) {
                    Icon(if (Player.playing) painterResource(R.drawable.ic_pause) else painterResource(R.drawable.ic_play), contentDescription = "Reproducir/pausar", tint = KeyInk)
                }
                DeviceKey(onClick = { Player.next() }, modifier = Modifier.weight(1f)) {
                    Icon(painterResource(R.drawable.ic_next), contentDescription = "Siguiente", tint = KeyInk)
                }
                DeviceKey(onClick = { Player.cycleRepeat() }, active = Player.repeat != 0, modifier = Modifier.weight(1f)) {
                    Icon(if (Player.repeat == 2) painterResource(R.drawable.ic_repeat_one) else painterResource(R.drawable.ic_repeat), contentDescription = "Repetir", tint = if (Player.repeat == 0) KeyInk else Color(0xFFB45F00))
                }
            }
            Spacer(Modifier.height(8.dp))
            SpeedChips()
            Spacer(Modifier.height(10.dp))
            ToggleKey(selected = false, onClick = { onLyrics(cur) }, label = { Text("Letra y acordes") })
        }
        Text("En cola", fontSize = 16.sp, fontFamily = Hand, color = Accent, modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 0.dp))
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            itemsIndexed(Player.queue) { i, q ->
                Row(
                    Modifier.fillMaxWidth().clickable { Player.jump(i) }.padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(q.title, fontSize = 16.sp, fontFamily = Hand, color = if (i == Player.index) Accent else OnPanel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(q.subtitle, fontSize = 12.sp, color = MutedC, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(fmtTime(q.durationMs), fontSize = 12.sp, color = MutedC)
                }
            }
        }
    }
}
