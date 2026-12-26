package com.gonzalowebdev.dcrecorder

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    lib: Library,
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    onTrash: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }

    fun backup() {
        Toast.makeText(context, "Preparando respaldo…", Toast.LENGTH_SHORT).show()
        scope.launch(Dispatchers.IO) {
            val out = cacheShareFile(context, "DC-recorder-respaldo.zip")
            exportZip(lib.store, lib.live, out)
            withContext(Dispatchers.Main) { shareFile(context, out, "application/zip", "Respaldo de DC recorder") }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Volver") }
            Text("Ajustes", fontSize = 24.sp, fontFamily = Hand)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            SettingsTitle("Apariencia")
            MetalPanel(Modifier.fillMaxWidth(), 16.dp) {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Modo oscuro", fontSize = 17.sp)
                        Text(if (dark) "Casetes sobre metal oscuro" else "Casetes sobre metal claro", fontSize = 12.sp, color = MutedC)
                    }
                    SlideSwitch(dark, onDark)
                }
            }

            SettingsTitle("Datos")
            MetalPanel(Modifier.fillMaxWidth(), 16.dp) {
                SettingsLink(
                    "Papelera",
                    if (lib.trashed.isEmpty()) "Vacía" else "${lib.trashed.size} canción${if (lib.trashed.size == 1) "" else "es"} · se borran solas a los 30 días",
                    onTrash
                )
                Spacer(Modifier.height(6.dp))
                SettingsLink("Respaldo de todo (ZIP)", "Audio, letras y acordes de tus canciones", ::backup)
            }

            SettingsTitle("Acerca de")
            MetalPanel(Modifier.fillMaxWidth(), 16.dp) {
                Text("DC recorder", fontSize = 17.sp)
                Text("Versión $version", fontSize = 13.sp, color = MutedC)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsTitle(text: String) {
    Text(text, fontFamily = Hand, fontSize = 20.sp, color = Accent, modifier = Modifier.padding(top = 24.dp, bottom = 10.dp))
}

@Composable
private fun SettingsLink(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp)
            Text(subtitle, fontSize = 12.sp, color = MutedC)
        }
        Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = MutedC)
    }
}
