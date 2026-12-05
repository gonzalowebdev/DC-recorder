@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.gonzalowebdev.dcrecorder

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SongsScreen(
    lib: Library,
    onNew: () -> Unit,
    onOpen: (Song) -> Unit,
    onTrash: () -> Unit,
    onInspiration: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tracks = lib.live
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var status by remember { mutableIntStateOf(0) }
    var album by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var menu by remember { mutableStateOf(false) }
    var pickFor by remember { mutableStateOf<List<PlItem>?>(null) }
    val selecting = selected.isNotEmpty()

    BackHandler(enabled = selecting) { selected = emptySet() }

    val albums = remember(tracks) { tracks.map { it.album.trim() }.filter { it.isNotEmpty() }.distinct().sorted() }
    val sel = album?.takeIf { it in albums }
    val q = query.trim()
    val shown = tracks.filter { t ->
        (status == 0 || (status == 1 && !t.done) || (status == 2 && t.done)) &&
            (sel == null || t.album.trim() == sel) &&
            (q.isEmpty() || listOf(t.title, t.album, t.chords, t.lyrics, t.notes).any { it.contains(q, ignoreCase = true) })
    }
    val chosen = tracks.filter { it.id in selected }

    fun toggle(id: String) { selected = if (id in selected) selected - id else selected + id }

    fun backup() {
        Toast.makeText(context, "Preparando respaldo…", Toast.LENGTH_SHORT).show()
        scope.launch(Dispatchers.IO) {
            val out = cacheShareFile(context, "DC-recorder-respaldo.zip")
            exportZip(lib.store, lib.live, out)
            withContext(Dispatchers.Main) { shareFile(context, out, "application/zip", "Respaldo de DC recorder") }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                if (selecting) {
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selected = emptySet() }) { Icon(painterResource(R.drawable.ic_close), contentDescription = "Cancelar") }
                        Text("${selected.size} seleccionada${if (selected.size == 1) "" else "s"}", fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { Player.playQueue(lib.forSongs(chosen)); selected = emptySet() }) {
                            Icon(painterResource(R.drawable.ic_play), contentDescription = "Reproducir", tint = Gold)
                        }
                        IconButton(onClick = { pickFor = lib.plItems(chosen) }) {
                            Icon(painterResource(R.drawable.ic_playlist_add), contentDescription = "Agregar a lista")
                        }
                        IconButton(onClick = {
                            chosen.forEach { lib.update(it.copy(deletedAt = System.currentTimeMillis())) }
                            selected = emptySet()
                        }) { Icon(painterResource(R.drawable.ic_trash), contentDescription = "Mover a la papelera") }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("DC recorder", fontSize = 22.sp, fontFamily = Hand)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                            Icon(painterResource(R.drawable.ic_search), contentDescription = "Buscar")
                        }
                        IconButton(onClick = onInspiration) { Icon(painterResource(R.drawable.ic_star), contentDescription = "Inspiración", tint = Gold) }
                        IconButton(onClick = onTrash) { Icon(painterResource(R.drawable.ic_trash), contentDescription = "Papelera") }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(painterResource(R.drawable.ic_more), contentDescription = "Más") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Respaldo de todo (ZIP)") }, onClick = { menu = false; backup() })
                            }
                        }
                    }
                }
                if (searching) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        placeholder = { Text("Título, álbum, letra, acordes…") },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Paper, unfocusedContainerColor = Paper,
                            focusedTextColor = Ink, unfocusedTextColor = Ink,
                            focusedBorderColor = Gold, unfocusedBorderColor = PaperEdge, cursorColor = Ink,
                            focusedPlaceholderColor = InkSoft, unfocusedPlaceholderColor = InkSoft
                        )
                    )
                }
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Todas", "En progreso", "Terminadas").forEachIndexed { i, label ->
                        ToggleKey(selected = status == i, onClick = { status = i }, label = { Text(label) })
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
                            ToggleKey(
                                selected = sel == a, onClick = { album = if (sel == a) null else a },
                                label = { Text(a) }
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (!selecting) {
                RoundKey(onClick = onNew) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = "Nueva canción")
                }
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
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                itemsIndexed(shown, key = { _, t -> t.id }) { i, t ->
                    val n = t.withAudio.size
                    val meta = listOfNotNull(
                        if (n > 0) "$n toma${if (n == 1) "" else "s"}" else null,
                        if (t.totalMs > 0) fmtTime(t.totalMs) else null,
                        t.capo.takeIf { it.isNotBlank() }?.let { "Capo $it" },
                        t.tempo.takeIf { it.isNotBlank() }?.let { "$it bpm" },
                        t.album.takeIf { it.isNotBlank() },
                        fmtDate(t.createdAt)
                    ).joinToString("  ·  ")
                    CassetteSpine(
                        title = t.title, meta = meta, tag = "%02d".format(i + 1),
                        variant = spineIndex(t.id), done = t.done, selected = t.id in selected,
                        onClick = { if (selecting) toggle(t.id) else onOpen(t) },
                        onLongClick = { toggle(t.id) },
                        onToggleDone = { if (selecting) toggle(t.id) else lib.update(t.copy(done = !t.done)) },
                        trailing = {
                            if (t.withAudio.isNotEmpty() && !selecting) {
                                IconButton(onClick = { Player.playQueue(lib.forSong(t, true)) }) {
                                    Icon(painterResource(R.drawable.ic_play), contentDescription = "Reproducir carpeta", tint = LocalContentColor.current)
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    pickFor?.let { items ->
        PlaylistPicker(lib, items, onDismiss = { pickFor = null; selected = emptySet() })
    }
}

@Composable
fun TrashScreen(
    items: List<Song>,
    onBack: () -> Unit,
    onRestore: (Song) -> Unit,
    onDeleteForever: (Song) -> Unit,
    onEmpty: () -> Unit
) {
    BackHandler(onBack = onBack)
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Volver") }
            Text("Papelera", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            if (items.isNotEmpty()) {
                TextButton(onClick = { confirm = "¿Vaciar la papelera? Se eliminan para siempre." to onEmpty }) {
                    Text("Vaciar", color = Rec)
                }
            }
        }
        Text(
            "Las canciones se eliminan solas a los 30 días.", fontSize = 13.sp, color = Muted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("La papelera está vacía", color = Muted)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.id }) { t ->
                    val daysLeft = (30 - (System.currentTimeMillis() - t.deletedAt) / 86_400_000L).coerceAtLeast(0)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(Brush.verticalGradient(listOf(Paper, PaperDark)))
                            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title.ifBlank { "Sin título" }, fontSize = 12.sp, fontFamily = Hand, color = Ink)
                            Text("Se elimina en $daysLeft días", fontSize = 12.sp, color = InkSoft)
                        }
                        IconButton(onClick = { onRestore(t) }) {
                            Icon(painterResource(R.drawable.ic_restore), contentDescription = "Restaurar", tint = Teal)
                        }
                        IconButton(onClick = {
                            confirm = "¿Eliminar \"${t.title.ifBlank { "Sin título" }}\" para siempre?" to { onDeleteForever(t) }
                        }) {
                            Icon(painterResource(R.drawable.ic_close), contentDescription = "Eliminar para siempre", tint = Rec)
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
