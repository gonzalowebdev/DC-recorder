package com.gonzalowebdev.dcrecorder

import androidx.compose.foundation.background
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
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

// Paleta "Retro Clash"
val Teal900 = Color(0xFF1A3437)
val Teal = Color(0xFF255D6B)
val RedP = Color(0xFFC93C41)
val Orange = Color(0xFFF69550)
val Cream = Color(0xFFFBF0D6)

val Gold = Orange
val Bg = Teal900
val CardBg = Color(0xFF1F4045)
val Rec = RedP
val Muted = Color(0xFF9DB3AE)
val ChipBg = Color(0xFF2B5057)
val OnGold = Color(0xFF2A1608)

// Papel de etiqueta de casete
val Paper = Cream
val PaperDark = Color(0xFFEBDDB8)
val PaperEdge = Color(0xFFCDBE96)
val Ink = Teal900
val InkSoft = Color(0xFF4C6A6E)

val LocalDark = staticCompositionLocalOf { true }
/** Color de texto sobre paneles/fondo según el modo. */
val OnPanel: Color @Composable @ReadOnlyComposable get() = if (LocalDark.current) Cream else Teal900
val MutedC: Color @Composable @ReadOnlyComposable get() = if (LocalDark.current) Color(0xFF9DB3AE) else Color(0xFF47656A)
val Accent: Color @Composable @ReadOnlyComposable get() = if (LocalDark.current) Orange else Color(0xFFB4501A)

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

fun appTypography(f: FontFamily): Typography {
    val t = Typography()
    return Typography(
        displayLarge = t.displayLarge.copy(fontFamily = f), displayMedium = t.displayMedium.copy(fontFamily = f),
        displaySmall = t.displaySmall.copy(fontFamily = f), headlineLarge = t.headlineLarge.copy(fontFamily = f),
        headlineMedium = t.headlineMedium.copy(fontFamily = f), headlineSmall = t.headlineSmall.copy(fontFamily = f),
        titleLarge = t.titleLarge.copy(fontFamily = f), titleMedium = t.titleMedium.copy(fontFamily = f),
        titleSmall = t.titleSmall.copy(fontFamily = f), bodyLarge = t.bodyLarge.copy(fontFamily = f),
        bodyMedium = t.bodyMedium.copy(fontFamily = f), bodySmall = t.bodySmall.copy(fontFamily = f),
        labelLarge = t.labelLarge.copy(fontFamily = f), labelMedium = t.labelMedium.copy(fontFamily = f),
        labelSmall = t.labelSmall.copy(fontFamily = f)
    )
}

@Composable
fun CheckCircle(checked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(28.dp).clip(CircleShape).background(if (checked) Gold else ChipBg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (checked) Icon(painterResource(R.drawable.ic_check), contentDescription = "Marcado", tint = OnGold, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun TabHeader(title: String, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 24.sp, fontFamily = Hand)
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
            fontSize = if (hand) 19.sp else 16.sp,
            fontFamily = if (mono) FontFamily.Monospace else Hand,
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
