package com.motionx.editor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0D0F14)
val PanelDark = Color(0xFF161922)
val CardDark = Color(0xFF1F2430)
val AccentMint = Color(0xFF00E5A0)
val AccentCyan = Color(0xFF00C2FF)
val AccentViolet = Color(0xFF8A5CFF)
val AccentAmber = Color(0xFFFFC107)
val TextPrimary = Color(0xFFF3F6FA)
val TextMuted = Color(0xFF8E97A8)

private val MotionXColorScheme = darkColorScheme(
    primary = AccentMint,
    onPrimary = Color(0xFF061611),
    secondary = AccentCyan,
    tertiary = AccentViolet,
    background = BgDark,
    surface = PanelDark,
    surfaceVariant = CardDark,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextMuted
)

@Composable
fun MotionXTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MotionXColorScheme,
        content = content
    )
}
