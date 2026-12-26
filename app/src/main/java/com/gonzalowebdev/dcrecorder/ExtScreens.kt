package com.gonzalowebdev.dcrecorder

import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File

private fun paperStrip(m: Modifier) = m.clip(RoundedCornerShape(8.dp)).background(Brush.verticalGradient(listOf(Paper, PaperDark)))

/** Pestaña "Biblioteca": carpetas del teléfono (incluso ocultas) para reproducir. */
@Composable
fun ExtHomeScreen(ext: ExtLibrary, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasAllFilesAccess(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            granted = hasAllFilesAccess(context)
            delay(800)
        }
    }
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = hasAllFilesAccess(context)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TabHeader("Biblioteca")
            when {
                !granted -> Box(Modifier.padding(16.dp)) {
                    MetalPanel(Modifier.fillMaxWidth(), 16.dp) {
                        Text("Acceso a tus archivos", fontSize = 20.sp, color = Accent)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Para leer tus carpetas, incluso las ocultas, la app necesita el permiso de acceso a todos los archivos. Solo lee audio y no modifica nada.",
                            fontSize = 14.sp, color = OnPanel
                        )
                        Spacer(Modifier.height(16.dp))
                        DeviceKey(
                            onClick = {
                                if (android.os.Build.VERSION.SDK_INT >= 30) openAllFilesSettings(context)
                                else legacy.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                            },
                            kind = "red", modifier = Modifier.fillMaxWidth()
                        ) { Text("Dar permiso", fontSize = 16.sp) }
                    }
                }
                ext.folders.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Agregá una carpeta con el botón +", color = MutedC)
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    itemsIndexed(ext.folders, key = { _, f -> f.path }) { i, f ->
                        val n = f.tracks.size
                        CassetteSpine(
                            title = f.name,
                            meta = if (ext.scanning == f.path) "Buscando canciones…"
                            else "$n canción${if (n == 1) "" else "es"} · ${fmtTime(f.totalMs)}",
                            tag = "%02d".format(i + 1), variant = spineIndex(f.path),
                            done = false, selected = false, showSticker = false,
                            onClick = { onOpen(f.path) },
                            trailing = {
                                IconButton(onClick = { Player.playQueue(ext.queue(f)) }) {
                                    Icon(painterResource(R.drawable.ic_play), contentDescription = "Reproducir carpeta", tint = LocalContentColor.current)
                                }
                            }
                        )
                    }
                }
            }
        }
        if (granted) {
            RoundKey(onClick = onAdd, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = "Agregar carpeta")
            }
        }
    }
}

/** Explorador de carpetas propio: muestra también las ocultas (con punto). */
@Composable
fun FolderBrowserScreen(start: String, onChoose: (String) -> Unit, onBack: () -> Unit) {
    val root = remember { Environment.getExternalStorageDirectory().absolutePath }
    var path by remember { mutableStateOf(if (start.startsWith(root)) start else root) }

    fun up() {
        if (path == root) onBack() else path = File(path).parent ?: root
    }
    BackHandler { up() }

    val entries = remember(path) { File(path).listFiles()?.toList() ?: emptyList() }
    val dirs = remember(path) {
        entries.filter { it.isDirectory }.sortedWith(compareBy({ !it.name.startsWith(".") }, { it.name.lowercase() }))
    }
    val audioHere = remember(path) { entries.count { it.isFile && it.extension.lowercase() in AUDIO_EXTENSIONS } }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { up() }) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Subir") }
            Text("Elegir carpeta", fontSize = 24.sp, fontFamily = Hand)
        }
        Text(
            "Almacenamiento" + path.removePrefix(root),
            fontSize = 13.sp, color = MutedC, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )
        if (dirs.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No hay subcarpetas acá", color = MutedC)
            }
        } else {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(dirs, key = { it.absolutePath }) { d ->
                    val hidden = d.name.startsWith(".")
                    Row(
                        paperStrip(Modifier.fillMaxWidth()).clickable { path = d.absolutePath }.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(R.drawable.ic_nav_folder), contentDescription = null, tint = if (hidden) RedP else Teal)
                        Spacer(Modifier.width(12.dp))
                        Text(d.name, fontFamily = Hand, fontSize = 17.sp, color = Ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (hidden) Text("oculta", fontSize = 12.sp, color = RedP)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                if (audioHere > 0) "$audioHere archivo${if (audioHere == 1) "" else "s"} de audio en esta carpeta"
                else "Se buscará audio también dentro de las subcarpetas",
                fontSize = 13.sp, color = MutedC
            )
            Spacer(Modifier.height(10.dp))
            DeviceKey(onClick = { onChoose(path) }, kind = "red", modifier = Modifier.fillMaxWidth()) {
                Text("Elegir esta carpeta", fontSize = 16.sp)
            }
        }
    }
}

/** Canciones de una carpeta de la biblioteca. */
@Composable
fun ExtFolderScreen(ext: ExtLibrary, lib: Library, path: String, onBack: () -> Unit, onOpenTrack: (String) -> Unit) {
    BackHandler(onBack = onBack)
    val folder = ext.folders.firstOrNull { it.path == path }
    if (folder == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    var confirm by remember { mutableStateOf(false) }
    var pickFor by remember { mutableStateOf<List<PlItem>?>(null) }
    val items = ext.queue(folder)

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Volver") }
            Text(folder.name, fontSize = 22.sp, fontFamily = Hand, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            IconButton(onClick = { ext.rescan(path) }) { Icon(painterResource(R.drawable.ic_restore), contentDescription = "Actualizar") }
            IconButton(onClick = { confirm = true }) { Icon(painterResource(R.drawable.ic_trash), contentDescription = "Quitar carpeta", tint = MutedC) }
        }
        Text(
            if (ext.scanning == path) "Buscando canciones…"
            else "${folder.tracks.size} canciones · ${fmtTime(folder.totalMs)}",
            fontSize = 13.sp, color = MutedC, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeviceKey(onClick = { Player.playQueue(items) }, kind = "red", modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_play), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp)); Text("Reproducir", fontSize = 14.sp)
                }
            }
            DeviceKey(onClick = { Player.playQueue(items, 0, true) }, modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp)); Text("Aleatorio", fontSize = 14.sp)
                }
            }
            DeviceKey(
                onClick = { pickFor = folder.tracks.map { PlItem("ext:$path", it.path) } },
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_playlist_add), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp)); Text("A lista", fontSize = 14.sp)
                }
            }
        }
        if (folder.tracks.isEmpty() && ext.scanning != path) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No encontré audio en esta carpeta", color = MutedC)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(folder.tracks, key = { _, t -> t.path }) { i, t ->
                    Row(
                        paperStrip(Modifier.fillMaxWidth()).clickable { Player.playQueue(items, i) }.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, fontFamily = Hand, fontSize = 17.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (t.artist.isNotBlank()) Text(t.artist, fontSize = 12.sp, color = InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(fmtTime(t.durationMs), fontSize = 12.sp, color = InkSoft)
                        IconButton(onClick = { pickFor = listOf(PlItem("ext:$path", t.path)) }, modifier = Modifier.size(40.dp)) {
                            Icon(painterResource(R.drawable.ic_playlist_add), contentDescription = "Agregar a lista", tint = InkSoft)
                        }
                        IconButton(onClick = { onOpenTrack(t.path) }, modifier = Modifier.size(40.dp)) {
                            Icon(
                                painterResource(R.drawable.ic_edit), contentDescription = "Letra y acordes",
                                tint = if (ext.notes.containsKey(t.path)) RedP else InkSoft
                            )
                        }
                    }
                }
            }
        }
    }

    pickFor?.let { PlaylistPicker(lib, it, onDismiss = { pickFor = null }) }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            text = { Text("¿Quitar \"${folder.name}\" de la biblioteca? Los archivos no se borran.") },
            confirmButton = {
                TextButton(onClick = { ext.removeFolder(path); confirm = false; onBack() }) { Text("Quitar", color = Rec) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } }
        )
    }
}
