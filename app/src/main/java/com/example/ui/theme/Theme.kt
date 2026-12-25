package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SohanDarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color.White,
    primaryContainer = DeepPurple,
    onPrimaryContainer = SoftLavender,
    secondary = RoyalBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFBFDBFE),
    tertiary = AzureGlow,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = ElevatedSurface,
    surfaceContainerHigh = GlassCardSurface,
    surfaceContainerHighest = Color(0xFF231E42),
    outline = SubtleBorder,
    outlineVariant = Color(0xFF1F1B3A),
    error = StatusRejected,
    onError = Color.White,
    errorContainer = StatusRejectedBg,
    onErrorContainer = Color(0xFFFECACA)
)

private val SohanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SohanVirtualSpaceTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SohanDarkColorScheme,
        typography = Typography,
        shapes = SohanShapes,
        content = content
    )
}
