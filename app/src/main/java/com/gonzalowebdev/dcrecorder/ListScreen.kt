@file:OptIn(ExperimentalMaterial3Api::class)

package com.gonzalowebdev.dcrecorder

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ListScreen(
    tracks: List<Track>,
    onNew: () -> Unit,
    onOpen: (Track) -> Unit,
    onToggleDone: (Track) -> Unit,
    onTrash: () -> Unit,
    onInspiration: () -> Unit
) {
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var status by remember { mutableIntStateOf(0) }
    var album by remember { mutableStateOf<String?>(null) }

    val albums = remember(tracks) { tracks.map { it.album.trim() }.filter { it.isNotEmpty() }.distinct().sorted() }
    val sel = album?.takeIf { it in albums }
    val q = query.trim()
    val shown = tracks.filter { t ->
        (status == 0 || (status == 1 && !t.done) || (status == 2 && t.done)) &&
            (sel == null || t.album.trim() == sel) &&
            (q.isEmpty() || listOf(t.title, t.album, t.chords, t.lyrics, t.notes).any { it.contains(q, ignoreCase = true) })
    }
    val chipColors = FilterChipDefaults.filterChipColors(selectedContainerColor = Gold, selectedLabelColor = OnGold)
    val dateFmt = remember { SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("es-AR")) }

    Scaffold(
        containerColor = Bg,
        topBar = {
            Column {
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("DC recorder", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                        Icon(Icons.Default.Search, contentDescription = "Buscar")
                    }
                    IconButton(onClick = onInspiration) {
                        Icon(Icons.Default.Star, contentDescription = "Inspiración", tint = Gold)
                    }
                    IconButton(onClick = onTrash) {
                        Icon(Icons.Default.Delete, contentDescription = "Papelera")
                    }
                }
                if (searching) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        placeholder = { Text("Título, álbum, letra, acordes…") },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Gold, unfocusedBorderColor = Color(0xFF3A3A40), cursorColor = Gold
                        )
                    )
                }
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Todas", "En progreso", "Terminadas").forEachIndexed { i, label ->
                        FilterChip(selected = status == i, onClick = { status = i }, label = { Text(label) }, colors = chipColors)
                    }
                }
                if (albums.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item { Text("Álbum:", color = Muted, fontSize = 13.sp) }
                        items(albums) { a ->
                            FilterChip(
                                selected = sel == a, onClick = { album = if (sel == a) null else a },
                                label = { Text(a) }, colors = chipColors
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNew, containerColor = Gold, contentColor = OnGold) {
                Icon(Icons.Default.Add, contentDescription = "Nueva pista")
            }
        }
    ) { pad ->
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) {
                Text(if (tracks.isEmpty()) "Tocá + para grabar tu primera idea" else "Sin resultados", color = Muted)
            }
        } else {
            LazyColumn(
                Modifier.padding(pad),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shown, key = { it.id }) { t ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBg)
                            .clickable { onOpen(t) }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CheckCircle(t.done, { onToggleDone(t) })
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                t.title.ifBlank { "Sin título" }, fontSize = 17.sp, fontWeight = FontWeight.Medium,
                                color = if (t.done) Muted else MaterialTheme.colorScheme.onSurface
                            )
                            if (t.album.isNotBlank()) Text(t.album, fontSize = 12.sp, color = Gold)
                            Spacer(Modifier.height(4.dp))
                            val meta = listOfNotNull(
                                if (t.durationMs > 0) fmtTime(t.durationMs) else null,
                                t.capo.takeIf { it.isNotBlank() }?.let { "Capo $it" },
                                t.tempo.takeIf { it.isNotBlank() }?.let { "$it bpm" },
                                dateFmt.format(Date(t.createdAt))
                            ).joinToString("  ·  ")
                            Text(meta, fontSize = 13.sp, color = Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrashScreen(
    items: List<Track>,
    onBack: () -> Unit,
    onRestore: (Track) -> Unit,
    onDeleteForever: (Track) -> Unit,
    onEmpty: () -> Unit
) {
    BackHandler(onBack = onBack)
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
            Text("Papelera", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            if (items.isNotEmpty()) {
                TextButton(onClick = { confirm = "¿Vaciar la papelera? Se eliminan para siempre." to onEmpty }) {
                    Text("Vaciar", color = Rec)
                }
            }
        }
        Text(
            "Las pistas se eliminan solas a los 30 días.", fontSize = 13.sp, color = Muted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("La papelera está vacía", color = Muted)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items, key = { it.id }) { t ->
                    val daysLeft = (30 - (System.currentTimeMillis() - t.deletedAt) / 86_400_000L).coerceAtLeast(0)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBg).padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title.ifBlank { "Sin título" }, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Text("Se elimina en $daysLeft días", fontSize = 12.sp, color = Muted)
                        }
                        IconButton(onClick = { onRestore(t) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Restaurar", tint = Gold)
                        }
                        IconButton(onClick = {
                            confirm = "¿Eliminar \"${t.title.ifBlank { "Sin título" }}\" para siempre?" to { onDeleteForever(t) }
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Eliminar para siempre", tint = Rec)
                        }
                    }
                }
            }
        }
    }

    confirm?.let { (msg, action) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { action(); confirm = null }) { Text("Eliminar", color = Rec) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancelar") } }
        )
    }
}
