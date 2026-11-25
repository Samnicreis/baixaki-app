package com.sam.baixaki.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDeepDark = Color(0xFF080811)
val SurfaceCardDark = Color(0xFF131324)
val SurfaceElevatedDark = Color(0xFF1C1C34)
val NeonPurple = Color(0xFFA855F7)
val NeonCyan = Color(0xFF06B6D4)
val NeonPink = Color(0xFFEC4899)
val NeonGreen = Color(0xFF10B981)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)

private val BaixakiDarkColors = darkColorScheme(
    primary = NeonPurple,
    onPrimary = Color.White,
    secondary = NeonCyan,
    onSecondary = Color.Black,
    tertiary = NeonPink,
    background = BgDeepDark,
    onBackground = TextPrimary,
    surface = SurfaceCardDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevatedDark,
    onSurfaceVariant = TextSecondary
)

@Composable
fun BaixakiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BaixakiDarkColors,
        content = content
    )
}
