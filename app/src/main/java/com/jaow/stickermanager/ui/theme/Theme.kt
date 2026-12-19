package com.jaow.stickermanager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0B141A)
val SurfaceDark = Color(0xFF111B21)
val CardDark = Color(0xFF1A252C)
val CardElevated = Color(0xFF22303A)
val Emerald = Color(0xFF25D366)
val EmeraldDark = Color(0xFF00A884)
val TextPrimary = Color(0xFFE9EDEF)
val TextSecondary = Color(0xFF8696A0)
val DangerRed = Color(0xFFFF5C5C)
val AmberWarn = Color(0xFFFFB74D)

private val StickerColorScheme = darkColorScheme(
    primary = Emerald,
    onPrimary = Color(0xFF062312),
    primaryContainer = Color(0xFF0F3B25),
    onPrimaryContainer = Color(0xFF9DF7BE),
    secondary = EmeraldDark,
    onSecondary = Color(0xFF062312),
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = CardDark,
    onSurfaceVariant = TextSecondary,
    error = DangerRed,
    onError = Color.White,
    outline = Color(0xFF2C3B45)
)

@Composable
fun StickerManagerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StickerColorScheme,
        content = content
    )
}
