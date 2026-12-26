@file:OptIn(ExperimentalMaterial3Api::class)

package com.gonzalowebdev.dcrecorder

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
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
private fun SectionTitle(text: String, hint: String? = null) {
    Column(Modifier.padding(top = 28.dp, bottom = 12.dp)) {
        Text(text, fontFamily = Hand, fontSize = 22.sp, color = Accent)
        if (hint != null) Text(hint, fontSize = 12.sp, color = MutedC)
    }
}

@Composable
fun InspirationScreen(
    onBack: () -> Unit,
    onApply: ((chords: String?, tempo: String?) -> Unit)?
) {
    val context = LocalContext.current
    var root by remember { mutableIntStateOf(0) }
    var minor by remember { mutableStateOf(false) }
    var seed by remember { mutableIntStateOf((System.currentTimeMillis() % 1000).toInt()) }
    BackHandler(onBack = onBack)

    val scale = if (minor) MINOR_SCALE else MAJOR_SCALE
    val progs = if (minor) MINOR_PROGS else MAJOR_PROGS
    val rnd = remember(seed, minor) { kotlin.random.Random(seed * 7919 + if (minor) 1 else 0) }
    val ideaProg = remember(seed, minor) { progs[rnd.nextInt(progs.size)] }
    val ideaGenre = remember(seed, minor) { GENRES[rnd.nextInt(GENRES.size)] }
    val ideaBpm = (ideaGenre.bpm.first + ideaGenre.bpm.last) / 2
    val ideaChords = ideaProg.chords.joinToString(" – ") { chordName(root, it) }

    fun copy(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("acordes", text))
        Toast.makeText(context, "Copiado", Toast.LENGTH_SHORT).show()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Volver") }
            Text("Inspiración", fontSize = 24.sp, fontFamily = Hand)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            // ---- Idea rápida ----
            MetalPanel(Modifier.fillMaxWidth(), 14.dp) {
                Text("IDEA RÁPIDA", fontFamily = Lcd, fontSize = 17.sp, color = MutedC)
                Spacer(Modifier.height(8.dp))
                LcdScreen(Modifier.fillMaxWidth()) {
                    Text(ideaChords, fontFamily = Lcd, fontSize = 34.sp, color = Orange, maxLines = 2)
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${ideaProg.name} · ${ideaGenre.name}", fontFamily = Lcd, fontSize = 19.sp, color = Orange.copy(alpha = 0.8f), modifier = Modifier.weight(1f), maxLines = 1)
                        Text("$ideaBpm BPM", fontFamily = Lcd, fontSize = 19.sp, color = Orange)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeviceKey(onClick = { seed += 1 }, kind = "red", modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp)); Text("Otra idea", fontSize = 14.sp)
                        }
                    }
                    DeviceKey(onClick = { copy(ideaChords) }, modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_copy), contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp)); Text("Copiar", fontSize = 14.sp)
                        }
                    }
                    if (onApply != null) {
                        DeviceKey(onClick = { onApply(ideaChords, ideaBpm.toString()) }, modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp)); Text("Usar", fontSize = 14.sp)
                            }
                        }
                    }
                }
            }

            // ---- Tonalidad ----
            SectionTitle("Tonalidad")
            NOTES.chunked(6).forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEachIndexed { c, n ->
                        val i = r * 6 + c
                        ToggleKey(selected = root == i, onClick = { root = i }, label = { Text(n) }, modifier = Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text("Mayor", fontSize = 17.sp, color = if (!minor) Orange else MutedC)
                Spacer(Modifier.width(14.dp))
                SlideSwitch(minor) { minor = it }
                Spacer(Modifier.width(14.dp))
                Text("Menor", fontSize = 17.sp, color = if (minor) Orange else MutedC)
            }

            // ---- Acordes de la tonalidad ----
            SectionTitle("Acordes de la tonalidad", "Tónica en naranja, subdominante en verde azulado, dominante en rojo")
            scale.chunked(4).forEach { rowItems ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowItems.forEach { pair ->
                        val idx = scale.indexOf(pair)
                        val band = when (idx) { 0 -> Orange; 3 -> Teal; 4 -> RedP; else -> Color(0xFF8FA9A4) }
                        val shape = RoundedCornerShape(8.dp)
                        Column(
                            Modifier.weight(1f).shadow(4.dp, shape).clip(shape)
                                .background(Brush.verticalGradient(listOf(Paper, PaperDark)))
                        ) {
                            Box(Modifier.fillMaxWidth().height(7.dp).background(band))
                            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(chordName(root, pair.first), fontFamily = Hand, fontSize = 22.sp, color = Ink)
                                Text(pair.second, fontSize = 13.sp, color = InkSoft)
                            }
                        }
                    }
                    repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            // ---- Progresiones ----
            SectionTitle(
                "Progresiones",
                if (onApply != null) "Tocá un lomo para copiar · el botón + las inserta en tu canción" else "Tocá un lomo para copiar los acordes"
            )
            progs.forEachIndexed { i, p ->
                val text = p.chords.joinToString(" – ") { chordName(root, it) }
                CassetteSpine(
                    title = text, meta = "${p.name} · ${p.roman}", tag = "%02d".format(i + 1), variant = i,
                    done = false, selected = false, showSticker = false,
                    onClick = { copy(text) },
                    trailing = {
                        IconButton(onClick = { if (onApply != null) onApply(text, null) else copy(text) }) {
                            Icon(
                                painterResource(if (onApply != null) R.drawable.ic_add else R.drawable.ic_copy),
                                contentDescription = if (onApply != null) "Insertar en la pista" else "Copiar",
                                tint = LocalContentColor.current
                            )
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
            }

            // ---- Tempo y ritmo ----
            SectionTitle("Tempo y ritmo", "Valores orientativos por género")
            GENRES.forEach { g ->
                val mid = (g.bpm.first + g.bpm.last) / 2
                MetalPanel(Modifier.fillMaxWidth().padding(bottom = 12.dp), 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LcdScreen(Modifier.width(120.dp)) {
                            Text("${g.bpm.first}–${g.bpm.last}", fontFamily = Lcd, fontSize = 30.sp, color = Orange, maxLines = 1)
                            Text("BPM", fontFamily = Lcd, fontSize = 15.sp, color = Orange.copy(alpha = 0.7f))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.name, fontFamily = Hand, fontSize = 20.sp, color = OnPanel)
                            Text(g.meter, fontSize = 14.sp, color = Orange)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                            .background(Brush.verticalGradient(listOf(Paper, PaperDark))).padding(horizontal = 12.dp, vertical = 10.dp)
                    ) { Text(g.rhythm, fontFamily = Hand, fontSize = 16.sp, color = Ink) }
                    Spacer(Modifier.height(10.dp))
                    Text(g.tip, fontSize = 13.sp, color = MutedC)
                    if (onApply != null) {
                        Spacer(Modifier.height(12.dp))
                        DeviceKey(onClick = { onApply(null, mid.toString()) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Usar $mid bpm", fontSize = 15.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
