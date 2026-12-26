@file:OptIn(ExperimentalFoundationApi::class)

package com.gonzalowebdev.dcrecorder

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val KeyInk = Color(0xFF26262B)

private val TAB_COLORS = listOf(Orange, RedP, Teal)
/** Color de tinta que se lee bien sobre la pestaña de cada lomo. */
private val TAB_INK = listOf(Teal900, Teal900, Cream, Cream, Cream, Teal900, Teal900, Teal900)
private val SPINES = listOf(
    R.drawable.spine_0, R.drawable.spine_1, R.drawable.spine_2, R.drawable.spine_3,
    R.drawable.spine_4, R.drawable.spine_5, R.drawable.spine_6, R.drawable.spine_7
)

fun spineIndex(id: String): Int = (id.hashCode() and 0x7fffffff) % SPINES.size
fun spineColor(id: String): Color = TAB_COLORS[spineIndex(id) % TAB_COLORS.size]

/** Fondo de aluminio cepillado para toda la app (oscuro o claro). */
@Composable
fun AppBackground() {
    val dark = LocalDark.current
    Box(Modifier.fillMaxSize()) {
        Image(
            painterResource(if (dark) R.drawable.metal_dark else R.drawable.metal_light),
            contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(if (dark) listOf(Color(0x22000000), Color(0x77000000)) else listOf(Color(0x22FFFFFF), Color(0x26000000)))
            )
        )
    }
}

/** Panel de metal con borde biselado. */
@Composable
fun MetalPanel(modifier: Modifier = Modifier, padding: Dp = 14.dp, dark: Boolean = LocalDark.current, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(modifier.shadow(10.dp, shape).clip(shape)) {
        Image(
            painterResource(if (dark) R.drawable.metal_dark else R.drawable.metal_light),
            contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(if (dark) listOf(Color(0x1CFFFFFF), Color(0x55000000)) else listOf(Color(0x33FFFFFF), Color(0x1A000000)))
            )
        )
        Box(
            Modifier.matchParentSize().border(
                1.dp, Brush.verticalGradient(listOf(Color(0x77FFFFFF), if (dark) Color(0x11FFFFFF) else Color(0x22000000))), shape
            )
        )
        CompositionLocalProvider(LocalDark provides dark, LocalContentColor provides (if (dark) Cream else Teal900)) {
            Column(Modifier.padding(padding), content = content)
        }
    }
}

/** Cuerpo del grabador: LED, marca y rejilla del parlante. */
@Composable
fun RecorderPanel(recording: Boolean, content: @Composable ColumnScope.() -> Unit) {
    MetalPanel(Modifier.fillMaxWidth(), dark = true) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(11.dp).clip(CircleShape)
                    .background(if (recording) Brush.radialGradient(listOf(Color(0xFFFF8A80), Color(0xFFFF2D20))) else Brush.radialGradient(listOf(Color(0xFF6A2420), Color(0xFF3A100D))))
                    .border(1.dp, Color(0x99000000), CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Text("DC recorder", fontFamily = Lcd, fontSize = 20.sp, color = Color(0xFFD5D5DA))
            Spacer(Modifier.weight(1f))
            Text("MICRO CASSETTE", fontFamily = Lcd, fontSize = 15.sp, color = Color(0xFF9A9AA2))
        }
        SpeakerGrille(Modifier.fillMaxWidth().height(30.dp))
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/** Rejilla del parlante: puntos en panal sobre una chapa hundida. */
@Composable
fun SpeakerGrille(modifier: Modifier = Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(8.dp))) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0A1517), Color(0xFF16292C))))
        val gap = 8.dp.toPx()
        val r = 2.1.dp.toPx()
        var row = 0
        var y = gap * 0.75f
        while (y < size.height) {
            var x = gap * 0.7f + if (row % 2 == 1) gap / 2 else 0f
            while (x < size.width - gap * 0.4f) {
                drawCircle(Color(0x33FFFFFF), r + 0.8f, Offset(x, y + 1.2f))
                drawCircle(Color(0xFF020708), r, Offset(x, y))
                x += gap
            }
            y += gap * 0.9f
            row++
        }
    }
}

/** Barra de metal (barra inferior y mini reproductor). */
@Composable
fun MetalBar(modifier: Modifier = Modifier, dark: Boolean = LocalDark.current, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.shadow(12.dp)) {
        Image(
            painterResource(if (dark) R.drawable.metal_dark else R.drawable.metal_light),
            contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(if (dark) listOf(Color(0x33FFFFFF), Color(0x33000000), Color(0x77000000)) else listOf(Color(0x44FFFFFF), Color(0x11000000), Color(0x33000000)))
            )
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x66FFFFFF)))
        CompositionLocalProvider(LocalDark provides dark, LocalContentColor provides (if (dark) Cream else Teal900)) {
            Column(content = content)
        }
    }
}

class NavItem(val icon: Int, val label: String)

/** Barra inferior: tres teclas de función que se hunden. */
@Composable
fun SkeuoNavBar(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit) {
    MetalBar(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEachIndexed { i, it ->
                val sel = i == selected
                DeviceKey(onClick = { onSelect(i) }, active = sel, kind = "dark", modifier = Modifier.weight(1f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(painterResource(it.icon), contentDescription = it.label, tint = if (sel) Orange else Cream, modifier = Modifier.size(22.dp))
                        Text(it.label, fontFamily = Hand, fontSize = 11.sp, color = if (sel) Orange else Cream)
                    }
                }
            }
        }
    }
}

/** Botón-interruptor chico (reemplaza a los chips). */
@Composable
fun ToggleKey(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    val bg = if (selected) Brush.verticalGradient(listOf(Color(0xFFD9772F), Orange))
    else Brush.verticalGradient(listOf(Color(0xFF3C7482), Teal))
    Box(
        modifier.height(34.dp).shadow(if (selected) 0.dp else 3.dp, shape).clip(shape).background(bg)
            .border(1.dp, if (selected) Color(0x66000000) else Color(0x55FFFFFF), shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides (if (selected) Teal900 else Cream)) {
            ProvideTextStyle(androidx.compose.ui.text.TextStyle(fontFamily = Hand, fontSize = 13.sp)) { label() }
        }
    }
}

/** Interruptor deslizante con perilla. */
@Composable
fun SlideSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val track = RoundedCornerShape(14.dp)
    val x by animateDpAsState(if (checked) 24.dp else 0.dp, label = "sw")
    Box(
        Modifier.size(width = 54.dp, height = 30.dp).clip(track)
            .background(Brush.verticalGradient(listOf(Color(0xFF081213), Color(0xFF1F4045))))
            .border(1.dp, Color(0x55FFFFFF), track)
            .clickable { onCheckedChange(!checked) }.padding(3.dp)
    ) {
        Box(
            Modifier.offset(x = x).size(24.dp).shadow(3.dp, CircleShape).clip(CircleShape)
                .background(Brush.verticalGradient(if (checked) listOf(Color(0xFFFFC49A), Orange) else listOf(Cream, Color(0xFFCDBD93))))
                .border(1.dp, Color(0x66000000), CircleShape)
        )
    }
}

/** Botón redondo grande (reemplaza al FAB). */
@Composable
fun RoundKey(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Box(
        modifier.size(62.dp).shadow(if (pressed) 2.dp else 10.dp, CircleShape).clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0xFFFFC9A0), Orange, Color(0xFFD8742C))))
            .border(2.dp, Brush.verticalGradient(listOf(Color(0xAAFFFFFF), Color(0x66000000))), CircleShape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides Teal900) { content() }
    }
}

/** Hueco oscuro donde "entra" el casete. */
@Composable
fun Recess(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF040405), Color(0xFF17171B))))
            .border(1.5.dp, Brush.verticalGradient(listOf(Color(0xDD000000), Color(0x44FFFFFF))), shape)
            .padding(10.dp)
    ) { content() }
}

/** Ángulo que sigue girando mientras [spinning] sea verdadero y se queda quieto al parar. */
@Composable
fun rememberReelAngle(spinning: Boolean): Float {
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(spinning) {
        if (spinning) {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                angle = (angle + (now - last) / 1_000_000_000f * 140f) % 360f
                last = now
            }
        }
    }
    return angle
}

/** Casete: imagen realista con carretes que giran detrás de la ventana y el nombre a mano en la etiqueta. */
@Composable
fun CassetteView(
    title: String,
    spinning: Boolean,
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val angle = rememberReelAngle(spinning)
    BoxWithConstraints(modifier.aspectRatio(1000f / 620f)) {
        val w = maxWidth
        val h = maxHeight
        val p = progress.coerceIn(0f, 1f)
        val reelD = w * 0.166f
        Canvas(Modifier.fillMaxSize()) {
            val cw = size.width
            val cy = size.height * (295f / 620f)
            val minR = cw * 0.060f
            val maxR = cw * 0.0865f
            for ((cx, frac) in listOf(0.375f to (1f - p), 0.625f to p)) {
                val r = minR + (maxR - minR) * frac
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFF5E4838), Color(0xFF2B2018)), center = Offset(cw * cx, cy), radius = r),
                    r, Offset(cw * cx, cy)
                )
            }
        }
        for (cx in listOf(0.375f, 0.625f)) {
            Image(
                painterResource(R.drawable.reel_hub), contentDescription = null,
                modifier = Modifier.size(reelD).offset(x = w * cx - reelD / 2, y = h * (295f / 620f) - reelD / 2).rotate(angle)
            )
        }
        Image(painterResource(R.drawable.cassette_front), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        Box(Modifier.offset(x = w * 0.062f, y = h * (56f / 620f)).size(width = w * 0.876f, height = h * (14f / 620f)).background(accent))
        Box(
            Modifier.offset(x = w * 0.14f, y = h * (110f / 620f)).size(width = w * 0.72f, height = h * (96f / 620f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                title.ifBlank { "Sin título" }, fontFamily = Hand, fontSize = 21.sp, color = Ink,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
        }
    }
}

/** Dos carretes pequeños para la barra de reproducción. */
@Composable
fun MiniReels(spinning: Boolean, modifier: Modifier = Modifier) {
    val angle = rememberReelAngle(spinning)
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF0C0C0E)).padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(2) {
            Image(painterResource(R.drawable.reel_hub), contentDescription = null, modifier = Modifier.size(24.dp).rotate(angle))
        }
    }
}

/** Marco de pantalla LCD con líneas de barrido. */
@Composable
fun LcdScreen(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(10.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF050706), Color(0xFF2A2A2E))))
            .padding(3.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF14292C), Color(0xFF0B1A1C))))
                .drawWithContent {
                    drawContent()
                    var y = 0f
                    while (y < size.height) {
                        drawLine(Color(0x18000000), Offset(0f, y), Offset(size.width, y), 1f)
                        y += 4f
                    }
                }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            content = content
        )
    }
}

/** Pantallita LCD con contador, estado y número de toma. */
@Composable
fun LcdPanel(time: String, status: String, take: String, recording: Boolean, modifier: Modifier = Modifier) {
    val blink = rememberInfiniteTransition(label = "blink")
    val a by blink.animateFloat(
        initialValue = 1f, targetValue = 0.15f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "a"
    )
    val lcdText = Orange
    val outer = RoundedCornerShape(10.dp)
    Box(
        modifier.clip(outer)
            .background(Brush.verticalGradient(listOf(Color(0xFF050706), Color(0xFF2A2A2E))))
            .padding(3.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF14292C), Color(0xFF0B1A1C))))
                .drawWithContent {
                    drawContent()
                    var y = 0f
                    while (y < size.height) {
                        drawLine(Color(0x18000000), Offset(0f, y), Offset(size.width, y), 1f)
                        y += 4f
                    }
                }
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(time, fontFamily = Lcd, fontSize = 46.sp, color = lcdText, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    if (recording) "● REC" else status, fontFamily = Lcd, fontSize = 19.sp,
                    color = if (recording) Color(0xFFFF6E6A) else lcdText,
                    modifier = Modifier.alpha(if (recording) a else 1f)
                )
                Text(take, fontFamily = Lcd, fontSize = 19.sp, color = lcdText.copy(alpha = 0.75f))
            }
        }
    }
}

/** Tecla: cambia a la imagen "hundida" al apretarla. kind = cream | red | dark. */
@Composable
fun DeviceKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    kind: String = "cream",
    content: @Composable () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val down = pressed || active
    val res = when (kind) {
        "dark" -> if (down) R.drawable.keyd_down else R.drawable.keyd_up
        "red" -> if (down) R.drawable.keyr_down else R.drawable.keyr_up
        else -> if (down) R.drawable.key_down else R.drawable.key_up
    }
    Box(
        modifier.height(60.dp).alpha(if (enabled) 1f else 0.5f)
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(res), contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
        Box(Modifier.offset(y = if (down) 3.dp else (-2).dp)) {
            CompositionLocalProvider(LocalContentColor provides (if (kind == "cream") KeyInk else Cream)) { content() }
        }
    }
}

/** Lomo de casete apilable: etiqueta de papel con el nombre a mano entre dos pestañas de color. */
@Composable
fun CassetteSpine(
    title: String,
    meta: String,
    tag: String,
    variant: Int,
    done: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleDone: (() -> Unit)? = null,
    showSticker: Boolean = true,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Box(Modifier.fillMaxWidth().aspectRatio(1080f / 204f).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Image(painterResource(SPINES[variant % SPINES.size]), contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
        if (selected) {
            Box(Modifier.matchParentSize().padding(bottom = 7.dp).border(2.5.dp, Gold, RoundedCornerShape(12.dp)))
        }
        Row(Modifier.fillMaxSize().padding(bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(0.026f))
            Box(Modifier.weight(0.131f), contentAlignment = Alignment.Center) {
                Text(tag, fontFamily = Lcd, fontSize = 22.sp, color = TAB_INK[variant % TAB_INK.size])
            }
            Spacer(Modifier.weight(0.017f))
            Box(Modifier.weight(0.672f).fillMaxHeight().padding(vertical = 5.dp)) {
                Column(Modifier.align(Alignment.CenterStart).padding(start = 10.dp, end = 34.dp)) {
                    Text(
                        title.ifBlank { "Sin título" }, fontFamily = Hand, fontSize = 18.sp, lineHeight = 22.sp,
                        color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(meta, fontFamily = Hand, fontSize = 11.sp, color = InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (showSticker) {
                    Box(
                        Modifier.align(Alignment.CenterEnd).padding(end = 6.dp).size(24.dp).clip(CircleShape)
                            .background(if (done) Gold else Color.Transparent)
                            .border(1.5.dp, if (done) Gold else PaperEdge, CircleShape)
                            .then(if (onToggleDone != null) Modifier.clickable(onClick = onToggleDone) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) Icon(painterResource(R.drawable.ic_check), contentDescription = "Terminada", tint = OnGold, modifier = Modifier.size(15.dp))
                    }
                }
            }
            Spacer(Modifier.weight(0.017f))
            Row(Modifier.weight(0.111f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CompositionLocalProvider(LocalContentColor provides TAB_INK[variant % TAB_INK.size]) { trailing() }
            }
            Spacer(Modifier.weight(0.026f))
        }
    }
}
