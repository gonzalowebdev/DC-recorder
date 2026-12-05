@file:OptIn(ExperimentalFoundationApi::class)

package com.gonzalowebdev.dcrecorder

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SPINE_COLORS = listOf(
    Color(0xFF2B2B30), Color(0xFF7D2F2F), Color(0xFF9C5B20), Color(0xFF2F5C61),
    Color(0xFF384B7E), Color(0xFF5F4569), Color(0xFF6F6B2F), Color(0xFF8A3B5A)
)

fun spineColor(id: String): Color = SPINE_COLORS[(id.hashCode() and 0x7fffffff) % SPINE_COLORS.size]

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

private fun DrawScope.reel(center: Offset, hub: Float, wound: Float, angle: Float) {
    drawCircle(Color(0xFF3B2F28), wound, center)
    drawCircle(Color(0xFF4A3B32), wound, center, alpha = 0.5f, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f))
    drawCircle(Color(0xFFE9E6DF), hub, center)
    drawCircle(Color(0xFF232326), hub * 0.66f, center)
    for (i in 0 until 6) {
        rotate(angle + i * 60f, center) {
            drawRect(Color(0xFFE9E6DF), Offset(center.x - hub * 0.09f, center.y - hub * 0.68f), Size(hub * 0.18f, hub * 0.26f))
        }
    }
    drawCircle(Color(0xFF232326), hub * 0.24f, center)
}

/** Casete dibujado: etiqueta de papel con el nombre a mano, ventana con carretes que giran. */
@Composable
fun CassetteView(
    title: String,
    spinning: Boolean,
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val angle = rememberReelAngle(spinning)
    Box(modifier.aspectRatio(1.62f).shadow(8.dp, RoundedCornerShape(10.dp))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFF45454B), Color(0xFF242427))),
                cornerRadius = CornerRadius(w * 0.03f)
            )
            // etiqueta
            val lx = w * 0.06f; val ly = h * 0.08f; val lw = w * 0.88f; val lh = h * 0.52f
            drawRoundRect(
                Brush.verticalGradient(listOf(Paper, PaperDark), startY = ly, endY = ly + lh),
                Offset(lx, ly), Size(lw, lh), CornerRadius(w * 0.012f)
            )
            drawRect(accent, Offset(lx, ly), Size(lw, lh * 0.13f))
            drawRect(accent.copy(alpha = 0.55f), Offset(lx, ly + lh * 0.13f), Size(lw, lh * 0.03f))
            // ventana
            val wx = w * 0.26f; val wy = h * 0.31f; val ww = w * 0.48f; val wh = h * 0.27f
            drawRoundRect(Color(0xFF0F0F11), Offset(wx, wy), Size(ww, wh), CornerRadius(wh * 0.3f))
            val hub = wh * 0.22f
            val maxWound = wh * 0.46f
            val p = progress.coerceIn(0f, 1f)
            val leftC = Offset(wx + ww * 0.24f, wy + wh / 2)
            val rightC = Offset(wx + ww * 0.76f, wy + wh / 2)
            clipRect(wx, wy, wx + ww, wy + wh) {
                reel(leftC, hub, hub + (maxWound - hub) * (1f - p), angle)
                reel(rightC, hub, hub + (maxWound - hub) * p, angle)
            }
            // cinta tensa
            drawLine(Color(0xFF3B2F28), Offset(wx + ww * 0.34f, wy + wh * 0.98f), Offset(wx + ww * 0.66f, wy + wh * 0.98f), strokeWidth = 2f)
            // base trapezoidal con agujeros
            val base = Path().apply {
                moveTo(w * 0.17f, h * 0.97f); lineTo(w * 0.83f, h * 0.97f)
                lineTo(w * 0.75f, h * 0.68f); lineTo(w * 0.25f, h * 0.68f); close()
            }
            drawPath(base, Brush.verticalGradient(listOf(Color(0xFF1C1C1F), Color(0xFF111113)), startY = h * 0.68f, endY = h * 0.97f))
            for (cx in listOf(0.36f, 0.64f)) {
                drawCircle(Color(0xFF55555B), w * 0.026f, Offset(w * cx, h * 0.84f))
                drawCircle(Color(0xFF0A0A0B), w * 0.018f, Offset(w * cx, h * 0.84f))
            }
            drawRect(Color(0xFF0A0A0B), Offset(w * 0.46f, h * 0.80f), Size(w * 0.08f, h * 0.06f))
            // tornillos
            for ((sx, sy) in listOf(0.035f to 0.05f, 0.965f to 0.05f, 0.035f to 0.95f, 0.965f to 0.95f)) {
                drawCircle(Color(0xFF9A9AA0), w * 0.012f, Offset(w * sx, h * sy))
                drawCircle(Color(0xFF3A3A3F), w * 0.012f, Offset(w * sx, h * sy), style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
            }
        }
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.weight(0.17f))
            Box(Modifier.weight(0.15f).fillMaxWidth().padding(horizontal = 28.dp), contentAlignment = Alignment.Center) {
                Text(
                    title.ifBlank { "Sin título" }, fontFamily = Hand, fontSize = 24.sp, color = Ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.weight(0.68f))
        }
    }
}

/** Dos carretes pequeños para la barra de reproducción. */
@Composable
fun MiniReels(spinning: Boolean, modifier: Modifier = Modifier) {
    val angle = rememberReelAngle(spinning)
    Canvas(modifier.size(width = 46.dp, height = 28.dp)) {
        val r = size.height * 0.42f
        drawRoundRect(Color(0xFF0F0F11), cornerRadius = CornerRadius(size.height * 0.3f))
        reel(Offset(size.width * 0.28f, size.height / 2), r * 0.7f, r, angle)
        reel(Offset(size.width * 0.72f, size.height / 2), r * 0.7f, r, angle)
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
    val lcdText = Color(0xFF9FE6A0)
    Row(
        modifier.clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1B261D), Color(0xFF111A13))))
            .border(1.5.dp, Color(0xFF050706), RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(time, fontFamily = Lcd, fontSize = 44.sp, color = lcdText, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                if (recording) "● REC" else status, fontFamily = Lcd, fontSize = 18.sp,
                color = if (recording) Color(0xFFFF6A5F) else lcdText,
                modifier = Modifier.alpha(if (recording) a else 1f)
            )
            Text(take, fontFamily = Lcd, fontSize = 18.sp, color = lcdText.copy(alpha = 0.75f))
        }
    }
}

/** Tecla física: se hunde al apretarla. */
@Composable
fun DeviceKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    tint: Color = Color(0xFF4A4A50),
    content: @Composable () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val down = pressed || active
    val shape = RoundedCornerShape(10.dp)
    val top = if (active) lerp(tint, Color.White, 0.10f) else lerp(tint, Color.White, 0.20f)
    val bottom = if (active) lerp(tint, Color.Black, 0.10f) else tint
    Box(
        modifier.height(54.dp).offset(y = if (down) 2.dp else 0.dp)
            .shadow(if (down) 1.dp else 6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .border(1.dp, Color(0x40FFFFFF), shape)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** Lomo de casete apilable con el nombre escrito a mano en la etiqueta. */
@Composable
fun CassetteSpine(
    title: String,
    meta: String,
    tag: String,
    color: Color,
    done: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleDone: (() -> Unit)? = null,
    showSticker: Boolean = true,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.fillMaxWidth().height(68.dp)
            .shadow(5.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(color, Color.White, 0.14f), color, lerp(color, Color.Black, 0.35f))))
            .border(if (selected) 2.dp else 1.dp, if (selected) Gold else Color(0x33FFFFFF), shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 6.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            tag, color = Color(0xB3FFFFFF), fontFamily = Lcd, fontSize = 18.sp,
            textAlign = TextAlign.Center, modifier = Modifier.width(28.dp)
        )
        Box(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(4.dp))
                .background(Brush.verticalGradient(listOf(Paper, PaperDark)))
        ) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(lerp(color, Color.White, 0.25f)))
            Column(Modifier.align(Alignment.CenterStart).padding(start = 10.dp, end = 40.dp, top = 3.dp)) {
                Text(title.ifBlank { "Sin título" }, fontFamily = Hand, fontSize = 24.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(meta, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (showSticker) Box(
                Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(26.dp).clip(CircleShape)
                    .background(if (done) Gold else Color.Transparent)
                    .border(1.5.dp, if (done) Gold else PaperEdge, CircleShape)
                    .then(if (onToggleDone != null) Modifier.clickable(onClick = onToggleDone) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                if (done) Icon(Icons.Default.Check, contentDescription = "Terminada", tint = OnGold, modifier = Modifier.size(16.dp))
            }
        }
        trailing()
    }
}
