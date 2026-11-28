@file:OptIn(ExperimentalMaterial3Api::class)

package com.gonzalowebdev.dcrecorder

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val NOTES = listOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")

private data class Ch(val offset: Int, val quality: String)
private data class Prog(val name: String, val roman: String, val chords: List<Ch>)
private data class Genre(val name: String, val bpm: IntRange, val meter: String, val rhythm: String, val tip: String)

private val MAJOR_SCALE = listOf(
    Ch(0, "") to "I", Ch(2, "m") to "ii", Ch(4, "m") to "iii", Ch(5, "") to "IV",
    Ch(7, "") to "V", Ch(9, "m") to "vi", Ch(11, "dim") to "vii°"
)
private val MINOR_SCALE = listOf(
    Ch(0, "m") to "i", Ch(2, "dim") to "ii°", Ch(3, "") to "III", Ch(5, "m") to "iv",
    Ch(7, "m") to "v", Ch(8, "") to "VI", Ch(10, "") to "VII"
)

private val MAJOR_PROGS = listOf(
    Prog("Pop", "I – V – vi – IV", listOf(Ch(0, ""), Ch(7, ""), Ch(9, "m"), Ch(5, ""))),
    Prog("Balada emotiva", "vi – IV – I – V", listOf(Ch(9, "m"), Ch(5, ""), Ch(0, ""), Ch(7, ""))),
    Prog("Años 50", "I – vi – IV – V", listOf(Ch(0, ""), Ch(9, "m"), Ch(5, ""), Ch(7, ""))),
    Prog("Rock clásico", "I – IV – V – IV", listOf(Ch(0, ""), Ch(5, ""), Ch(7, ""), Ch(5, ""))),
    Prog("Folk", "I – IV – I – V", listOf(Ch(0, ""), Ch(5, ""), Ch(0, ""), Ch(7, ""))),
    Prog("Luminosa", "I – iii – IV – V", listOf(Ch(0, ""), Ch(4, "m"), Ch(5, ""), Ch(7, ""))),
    Prog("Rock mixolidio", "I – ♭VII – IV", listOf(Ch(0, ""), Ch(10, ""), Ch(5, ""))),
    Prog("Jazz ii–V–I", "ii7 – V7 – Imaj7 – vi7", listOf(Ch(2, "m7"), Ch(7, "7"), Ch(0, "maj7"), Ch(9, "m7"))),
    Prog(
        "Blues de 12 compases", "I7 ×4 – IV7 ×2 – I7 ×2 – V7 – IV7 – I7 – V7",
        listOf(
            Ch(0, "7"), Ch(0, "7"), Ch(0, "7"), Ch(0, "7"), Ch(5, "7"), Ch(5, "7"),
            Ch(0, "7"), Ch(0, "7"), Ch(7, "7"), Ch(5, "7"), Ch(0, "7"), Ch(7, "7")
        )
    )
)
private val MINOR_PROGS = listOf(
    Prog("Andaluza", "i – ♭VII – ♭VI – V", listOf(Ch(0, "m"), Ch(10, ""), Ch(8, ""), Ch(7, ""))),
    Prog("Épica", "i – ♭VI – ♭III – ♭VII", listOf(Ch(0, "m"), Ch(8, ""), Ch(3, ""), Ch(10, ""))),
    Prog("Melancólica", "i – iv – ♭VII – ♭III", listOf(Ch(0, "m"), Ch(5, "m"), Ch(10, ""), Ch(3, ""))),
    Prog("Clásica menor", "i – iv – V", listOf(Ch(0, "m"), Ch(5, "m"), Ch(7, ""))),
    Prog("Pop menor", "i – ♭VII – ♭VI – ♭VII", listOf(Ch(0, "m"), Ch(10, ""), Ch(8, ""), Ch(10, ""))),
    Prog("Jazz menor", "iiø – V7 – i7", listOf(Ch(2, "m7b5"), Ch(7, "7"), Ch(0, "m7")))
)

private val GENRES = listOf(
    Genre("Balada", 60..80, "4/4", "↓ · ↓↑ · ↑↓↑  (o arpegio)", "Dejá respirar los acordes y subí la intensidad hacia el estribillo."),
    Genre("Pop", 100..125, "4/4", "↓ ↓↑ ↑↓↑", "El patrón más universal. Probá palm mute en las estrofas."),
    Genre("Rock", 110..140, "4/4", "↓ ↓ ↓↑ ↓↑", "Corcheas parejas y mucho ataque en el estribillo."),
    Genre("Folk / acústico", 90..110, "4/4", "↓ ↓↑ ↑↓↑  o  ↓ ↓ ↓↑", "Rasgueo abierto; bajo alternado con el pulgar."),
    Genre("Blues", 70..100, "12/8 (shuffle)", "↓ ·↑ ↓ ·↑  (ternario)", "Las corcheas van con swing."),
    Genre("Reggae", 70..90, "4/4", "· ↓ · ↓  (acento en 2 y 4)", "Acordes cortos y secos en el contratiempo."),
    Genre("Bossa nova", 110..140, "4/4", "↓ · ↓↑ · ↑↓ ·", "Tocada con dedos; el bajo marca 1 y 3."),
    Genre("Vals", 80..130, "3/4", "↓ ↓↑ ↓↑  (bajo – acorde – acorde)", "Acento fuerte en el primer tiempo."),
    Genre("Cumbia", 85..105, "4/4", "↓ ↑↓ ↑↓ ↑  (contratiempo)", "Valores orientativos; la guitarra marca el contratiempo."),
    Genre("Chacarera", 100..125, "6/8 ↔ 3/4", "alterna 6/8 y 3/4 (hemiola)", "Valores orientativos; el carácter está en la alternancia.")
)

private fun chordName(root: Int, ch: Ch) = NOTES[(root + ch.offset) % 12] + ch.quality

@Composable
fun InspirationScreen(
    onBack: () -> Unit,
    onApply: ((chords: String?, tempo: String?) -> Unit)?
) {
    val context = LocalContext.current
    var root by remember { mutableIntStateOf(0) }
    var minor by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = Gold, selectedLabelColor = OnGold
    )
    val scale = if (minor) MINOR_SCALE else MAJOR_SCALE
    val progs = if (minor) MINOR_PROGS else MAJOR_PROGS

    fun copy(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("acordes", text))
        Toast.makeText(context, "Copiado", Toast.LENGTH_SHORT).show()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
            Text("Inspiración", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            SectionTitle("Tonalidad")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(NOTES) { i, n ->
                    FilterChip(selected = root == i, onClick = { root = i }, label = { Text(n) }, colors = chipColors)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !minor, onClick = { minor = false }, label = { Text("Mayor") }, colors = chipColors)
                FilterChip(selected = minor, onClick = { minor = true }, label = { Text("Menor") }, colors = chipColors)
            }

            SectionTitle("Acordes de la tonalidad")
            Row(Modifier.horizontalScroll2(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                scale.forEach { (ch, roman) ->
                    Column(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(CardBg).padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(chordName(root, ch), fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Gold)
                        Text(roman, fontSize = 12.sp, color = Muted)
                    }
                }
            }

            SectionTitle("Progresiones")
            progs.forEach { p ->
                val text = p.chords.joinToString(" – ") { chordName(root, it) }
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).background(CardBg).padding(16.dp)) {
                    Text(p.name, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(p.roman, fontSize = 12.sp, color = Muted)
                    Spacer(Modifier.height(8.dp))
                    Text(text, fontSize = 18.sp, fontFamily = FontFamily.Monospace, color = Gold)
                    Row {
                        TextButton(onClick = { copy(text) }) { Text("Copiar", color = Gold) }
                        if (onApply != null) {
                            TextButton(onClick = { onApply(text, null) }) { Text("Insertar en la pista", color = Gold) }
                        }
                    }
                }
            }

            SectionTitle("Tempo y ritmo")
            GENRES.forEach { g ->
                val mid = (g.bpm.first + g.bpm.last) / 2
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(16.dp)).background(CardBg).padding(16.dp)) {
                    Text(g.name, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text("${g.bpm.first}–${g.bpm.last} bpm  ·  ${g.meter}", fontSize = 13.sp, color = Gold)
                    Spacer(Modifier.height(6.dp))
                    Text(g.rhythm, fontSize = 15.sp, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(4.dp))
                    Text(g.tip, fontSize = 13.sp, color = Muted)
                    if (onApply != null) {
                        TextButton(onClick = { onApply(null, mid.toString()) }) { Text("Usar $mid bpm", color = Gold) }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Gold,
        modifier = Modifier.padding(top = 22.dp, bottom = 10.dp))
}

@Composable
private fun Modifier.horizontalScroll2(): Modifier =
    this.then(Modifier.horizontalScroll(rememberScrollState()))
