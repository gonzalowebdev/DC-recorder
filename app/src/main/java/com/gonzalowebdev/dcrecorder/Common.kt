package com.gonzalowebdev.dcrecorder

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Gold = Color(0xFFEBA23C)
val Bg = Color(0xFF141416)
val CardBg = Color(0xFF1F1F23)
val Rec = Color(0xFFE5484D)
val Muted = Color(0xFF8A8A93)
val ChipBg = Color(0xFF2A2A2F)
val OnGold = Color(0xFF1A1405)

// Papel de etiqueta de casete
val Paper = Color(0xFFEDE6D3)
val PaperDark = Color(0xFFDCD3BB)
val PaperEdge = Color(0xFFC9BFA5)
val Ink = Color(0xFF2B2622)
val InkSoft = Color(0xFF6B6154)

val Hand = FontFamily(Font(R.font.hand))
val Lcd = FontFamily(Font(R.font.lcd))

val ES: Locale = Locale.forLanguageTag("es-AR")

fun fmtTime(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

fun fmtSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.2f MB".format(bytes / 1048576.0)
}

fun fmtDate(ms: Long): String = SimpleDateFormat("d MMM yyyy", ES).format(Date(ms))
fun fmtDateTime(ms: Long): String = SimpleDateFormat("d MMM yyyy · HH:mm", ES).format(Date(ms))

@Composable
fun CheckCircle(checked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(28.dp).clip(CircleShape).background(if (checked) Gold else ChipBg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (checked) Icon(Icons.Default.Check, contentDescription = "Marcado", tint = OnGold, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun TabHeader(title: String, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 30.sp, fontFamily = Hand)
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun Field(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    number: Boolean = false, mono: Boolean = false, minLines: Int = 1, hand: Boolean = false
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        modifier = modifier.fillMaxWidth(), minLines = minLines,
        shape = RoundedCornerShape(6.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
        textStyle = TextStyle(
            fontSize = if (hand) 24.sp else 16.sp,
            fontFamily = if (hand) Hand else if (mono) FontFamily.Monospace else FontFamily.Default,
            color = Ink
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Paper, unfocusedContainerColor = Paper,
            focusedTextColor = Ink, unfocusedTextColor = Ink,
            focusedBorderColor = Gold, unfocusedBorderColor = PaperEdge,
            focusedLabelColor = InkSoft, unfocusedLabelColor = InkSoft, cursorColor = Ink
        )
    )
}
