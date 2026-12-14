package com.capkarr.filemanager.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Accent = Color(0xFF22D3EE)
val AccentDim = Color(0xFF0E7490)
val Bg = Color(0xFF0E1116)
val Panel = Color(0xFF161B22)
val PanelHigh = Color(0xFF1F2630)
val Muted = Color(0xFF8B949E)
val Warn = Color(0xFFF59E0B)
val Good = Color(0xFF34D399)
val Bad = Color(0xFFF87171)

private val colors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF00222A),
    primaryContainer = AccentDim,
    onPrimaryContainer = Color.White,
    secondary = Warn,
    background = Bg,
    onBackground = Color(0xFFE6EDF3),
    surface = Panel,
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = PanelHigh,
    onSurfaceVariant = Muted,
    error = Bad,
)

// Slightly larger type than phone defaults: panels sit a metre or two away in VR.
private val type = Typography(
    titleLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 18.sp),
    bodyMedium = TextStyle(fontSize = 16.sp),
    labelLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 14.sp),
)

@Composable
fun CapKarrTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = type, content = content)
}
