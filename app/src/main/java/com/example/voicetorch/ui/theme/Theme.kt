package com.example.voicetorch.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val OledBlack = Color(0xFF000000)
val DarkSurface = Color(0xFF141418)
val DarkSurfaceElevated = Color(0xFF1E1E24)
val AmberPrimary = Color(0xFFFFB300)
val AmberGlow = Color(0xFFFFD54F)
val SosRed = Color(0xFFFF4D4F)
val TextPrimary = Color(0xFFF5F5F7)
val TextSecondary = Color(0xFF9E9EA8)

private val VoiceTorchColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = Color.Black,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = DarkSurface,
    onSurface = TextPrimary,
    secondary = AmberGlow,
    error = SosRed
)

@Composable
fun VoiceTorchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VoiceTorchColorScheme,
        content = content
    )
}
