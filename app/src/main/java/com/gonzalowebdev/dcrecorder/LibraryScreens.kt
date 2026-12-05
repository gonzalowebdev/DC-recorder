@file:OptIn(ExperimentalMaterial3Api::class)

package com.gonzalowebdev.dcrecorder

import androidx.activity.compose.BackHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AlbumsScreen(lib: Library, onOpenSong: (Song) -> Unit) {
    val groups = lib.live
        .groupBy { it.album.trim().ifBlank { "Sin álbum" } }
        .toList().sortedBy { it.first.lowercase() }
    var open by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        TabHeader("Álbumes")
        if (groups.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Todavía no hay canciones", color = Muted)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                itemsIndexed(groups, key = { _, g -> g.first }) { i, g ->
                    val name = g.first
                    val songs = g.second
                    Column {
                        CassetteSpine(
                            title = name,
                            meta = "${songs.size} canción${if (songs.size == 1) "" else "es"} · ${fmtTime(songs.sumOf { it.totalMs })}",
                            tag = "%02d".format(i + 1), variant = spineIndex(name), done = false,
                            selected = open == name, showSticker = false,
                            onClick = { open = if (open == name) null else name },
                            trailing = {
                                IconButton(onClick = { Player.playQueue(lib.forSongs(songs), 0, false) }) {
                                    Icon(painterResource(R.drawable.ic_play), contentDescription = "Reproducir álbum", tint = LocalContentColor.current)
                                }
                            }
                        )
                        if (open == name) {
                            Column(Modifier.padding(start = 24.dp, top = 4.dp, bottom = 4.dp)) {
                                TextButton(onClick = { Player.playQueue(lib.forSongs(songs), 0, true) }) {
                                    Text("Reproducir aleatorio", color = Gold)
                                }
                                songs.forEach { sg ->
                                    Row(
                                        Modifier.fillMaxWidth().clickable { onOpenSong(sg) }.padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(sg.title.ifBlank { "Sin título" }, Modifier.weight(1f), fontFamily = Hand, fontSize = 16.sp, color = Paper)
                                        Text(if (sg.totalMs > 0) fmtTime(sg.totalMs) else "—", fontSize = 13.sp, color = Muted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistsScreen(lib: Library, onOpen: (Playlist) -> Unit) {
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TabHeader("Mixtapes")
            if (lib.playlists.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Creá una lista con el botón +", color = Muted)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    itemsIndexed(lib.playlists, key = { _, p -> p.id }) { i, pl ->
                        val queue = lib.forPlaylist(pl)
                        CassetteSpine(
                            title = pl.name,
                            meta = "${queue.size} grabaci${if (queue.size == 1) "ón" else "ones"} · ${fmtTime(queue.sumOf { it.durationMs })}",
                            tag = "%02d".format(i + 1), variant = spineIndex(pl.id), done = false,
                            selected = false, showSticker = false,
                            onClick = { onOpen(pl) },
                            trailing = {
                                IconButton(onClick = { Player.playQueue(queue) }) {
                                    Icon(painterResource(R.drawable.ic_play), contentDescription = "Reproducir lista", tint = LocalContentColor.current)
                                }
                            }
                        )
                    }
                }
            }
        }
        RoundKey(
            onClick = { name = ""; creating = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) { Icon(painterResource(R.drawable.ic_add), contentDescription = "Nueva lista") }
    }

    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("Nueva lista") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Nombre") })
            },
            confirmButton = {
                TextButton(onClick = { lib.createPlaylist(name); creating = false }) { Text("Crear", color = Gold) }
            },
            dismissButton = { TextButton(onClick = { creating = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
fun PlaylistScreen(lib: Library, id: String, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val pl = lib.playlists.firstOrNull { it.id == id }
    if (pl == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val queue = lib.forPlaylist(pl)
    var renaming by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(pl.name) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Volver") }
            Text(pl.name, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            IconButton(onClick = { rename = pl.name; renaming = true }) { Icon(painterResource(R.drawable.ic_edit), contentDescription = "Renombrar") }
            IconButton(onClick = { confirmDelete = true }) { Icon(painterResource(R.drawable.ic_trash), contentDescription = "Eliminar lista", tint = Muted) }
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeviceKey(onClick = { Player.playQueue(queue) }, kind = "red", modifier = Modifier.width(150.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_play), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reproducir", fontFamily = Hand, fontSize = 11.sp)
                }
            }
            DeviceKey(onClick = { Player.playQueue(queue, 0, true) }, modifier = Modifier.width(150.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Aleatorio", fontFamily = Hand, fontSize = 11.sp)
                }
            }
        }
        if (pl.items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Agregá grabaciones desde una canción o desde la selección", color = Muted)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(pl.items) { i, pi ->
                    val q = queue.firstOrNull { it.takeId == pi.takeId }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(Brush.verticalGradient(listOf(Paper, PaperDark)))
                            .clickable {
                                val idx = queue.indexOfFirst { it.takeId == pi.takeId }
                                if (idx >= 0) Player.playQueue(queue, idx)
                            }.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(q?.title ?: "Grabación no disponible", fontSize = 12.sp, fontFamily = Hand, color = if (q == null) InkSoft else Ink)
                            if (q != null) Text("${q.subtitle} · ${fmtTime(q.durationMs)}", fontSize = 12.sp, color = InkSoft)
                        }
                        IconButton(onClick = {
                            lib.savePlaylists(lib.playlists.map { p ->
                                if (p.id == id) p.copy(items = p.items.filterIndexed { j, _ -> j != i }) else p
                            })
                        }) { Icon(painterResource(R.drawable.ic_close), contentDescription = "Quitar", tint = LocalContentColor.currentSoft) }
                    }
                }
            }
        }
    }

    if (renaming) {
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Renombrar lista") },
            text = { OutlinedTextField(value = rename, onValueChange = { rename = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    lib.savePlaylists(lib.playlists.map { if (it.id == id) it.copy(name = rename.trim().ifBlank { it.name }) else it })
                    renaming = false
                }) { Text("Guardar", color = Gold) }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancelar") } }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text("¿Eliminar la lista \"${pl.name}\"? Las grabaciones no se borran.") },
            confirmButton = {
                TextButton(onClick = {
                    lib.savePlaylists(lib.playlists.filter { it.id != id })
                    confirmDelete = false
                    onBack()
                }) { Text("Eliminar", color = Rec) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } }
        )
    }
}

/** Elegir una lista existente (o crear una) para agregar grabaciones. */
@Composable
fun PlaylistPicker(lib: Library, items: List<PlItem>, onDismiss: () -> Unit) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar a lista") },
        text = {
            Column {
                if (items.isEmpty()) Text("No hay grabaciones para agregar.", color = Muted)
                lib.playlists.forEach { pl ->
                    Text(
                        pl.name,
                        Modifier.fillMaxWidth().clickable { lib.addToPlaylist(pl.id, items); onDismiss() }.padding(vertical = 12.dp),
                        fontSize = 16.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newName, onValueChange = { newName = it }, singleLine = true,
                    label = { Text("Nueva lista") }, modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = newName.isNotBlank() && items.isNotEmpty(),
                onClick = { lib.createPlaylist(newName, items); onDismiss() }
            ) { Text("Crear y agregar", color = Gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
