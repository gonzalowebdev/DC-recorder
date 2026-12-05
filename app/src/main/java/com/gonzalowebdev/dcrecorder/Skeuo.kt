@file:OptIn(ExperimentalFoundationApi::class)

package com.gonzalowebdev.dcrecorder

import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val KeyInk = Color(0xFF26262B)

private val TAB_COLORS = listOf(
    Color(0xFFE3B341), Color(0xFFD6453D), Color(0xFF4A74C9), Color(0xFFE8742C),
    Color(0xFF3FA7A0), Color(0xFFD9577E), Color(0xFF6FAF4F), Color(0xFF7A5AB8)
)
private val SPINES = listOf(
    R.drawable.spine_0, R.drawable.spine_1, R.drawable.spine_2, R.drawable.spine_3,
    R.drawable.spine_4, R.drawable.spine_5, R.drawable.spine_6, R.drawable.spine_7
)

fun spineIndex(id: String): Int = (id.hashCode() and 0x7fffffff) % SPINES.size
fun spineColor(id: String): Color = TAB_COLORS[spineIndex(id)]

/** Fondo de aluminio cepillado para toda la app. */
@Composable
fun AppBackground() {
    Box(Modifier.fillMaxSize()) {
        Image(painterResource(R.drawable.metal_dark), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x22000000), Color(0x77000000)))))
    }
}

/** Panel de metal con borde biselado. */
@Composable
fun MetalPanel(modifier: Modifier = Modifier, padding: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(modifier.shadow(10.dp, shape).clip(shape)) {
        Image(painterResource(R.drawable.metal_dark), contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x1CFFFFFF), Color(0x55000000)))))
        Box(Modifier.matchParentSize().border(1.dp, Brush.verticalGradient(listOf(Color(0x77FFFFFF), Color(0x11FFFFFF))), shape))
        Column(Modifier.padding(padding), content = content)
    }
}

/** Cuerpo del grabador: LED, marca y rejilla del parlante. */
@Composable
fun RecorderPanel(recording: Boolean, content: @Composable ColumnScope.() -> Unit) {
    MetalPanel(Modifier.fillMaxWidth()) {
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
        Image(painterResource(R.drawable.grille), contentDescription = null, modifier = Modifier.fillMaxWidth().height(30.dp), contentScale = ContentScale.FillBounds)
        Spacer(Modifier.height(10.dp))
        content()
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
                title.ifBlank { "Sin título" }, fontFamily = Hand, fontSize = 28.sp, color = Ink,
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

/** Pantallita LCD con contador, estado y número de toma. */
@Composable
fun LcdPanel(time: String, status: String, take: String, recording: Boolean, modifier: Modifier = Modifier) {
    val blink = rememberInfiniteTransition(label = "blink")
    val a by blink.animateFloat(
        initialValue = 1f, targetValue = 0.15f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "a"
    )
    val lcdText = Color(0xFF8FE39A)
    val outer = RoundedCornerShape(10.dp)
    Box(
        modifier.clip(outer)
            .background(Brush.verticalGradient(listOf(Color(0xFF050706), Color(0xFF2A2A2E))))
            .padding(3.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF2B4030), Color(0xFF16241A))))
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
                    color = if (recording) Color(0xFFFF7468) else lcdText,
                    modifier = Modifier.alpha(if (recording) a else 1f)
                )
                Text(take, fontFamily = Lcd, fontSize = 19.sp, color = lcdText.copy(alpha = 0.75f))
            }
        }
    }
}

/** Tecla de metal: cambia a la imagen "hundida" al apretarla. */
@Composable
fun DeviceKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    dark: Boolean = false,
    content: @Composable () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val down = pressed || active
    val res = if (dark) (if (down) R.drawable.keyd_down else R.drawable.keyd_up)
    else (if (down) R.drawable.key_down else R.drawable.key_up)
    Box(
        modifier.height(60.dp).alpha(if (enabled) 1f else 0.5f)
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(res), contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
        Box(Modifier.offset(y = if (down) 3.dp else (-2).dp)) {
            CompositionLocalProvider(LocalContentColor provides KeyInk) { content() }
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
                Text(tag, fontFamily = Lcd, fontSize = 22.sp, color = Color(0xFF1E1A14))
            }
            Spacer(Modifier.weight(0.017f))
            Box(Modifier.weight(0.672f).fillMaxHeight().padding(vertical = 5.dp)) {
                Column(Modifier.align(Alignment.CenterStart).padding(start = 10.dp, end = 34.dp)) {
                    Text(
                        title.ifBlank { "Sin título" }, fontFamily = Hand, fontSize = 25.sp, lineHeight = 25.sp,
                        color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(meta, fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (showSticker) {
                    Box(
                        Modifier.align(Alignment.CenterEnd).padding(end = 6.dp).size(24.dp).clip(CircleShape)
                            .background(if (done) Gold else Color.Transparent)
                            .border(1.5.dp, if (done) Gold else PaperEdge, CircleShape)
                            .then(if (onToggleDone != null) Modifier.clickable(onClick = onToggleDone) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) Icon(Icons.Default.Check, contentDescription = "Terminada", tint = OnGold, modifier = Modifier.size(15.dp))
                    }
                }
            }
            Spacer(Modifier.weight(0.017f))
            Row(Modifier.weight(0.111f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                trailing()
            }
            Spacer(Modifier.weight(0.026f))
        }
    }
}
