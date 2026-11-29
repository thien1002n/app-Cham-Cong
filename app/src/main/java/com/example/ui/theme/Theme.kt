package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = Color.White,
    primaryContainer = DeepTealContainer,
    onPrimaryContainer = OnDeepTealContainer,
    secondary = JadeEmerald,
    onSecondary = Color.White,
    secondaryContainer = JadeContainer,
    onSecondaryContainer = OnJadeContainer,
    tertiary = WarmAmber,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    error = CoralCrimson,
    onError = Color.White,
    errorContainer = CoralContainer,
    onErrorContainer = OnCoralContainer,
    background = AlabasterBg,
    onBackground = InkSlate,
    surface = PureWhite,
    onSurface = InkSlate,
    surfaceVariant = SageSurface,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = AlabasterBg,
    surfaceContainer = SageSurface,
    surfaceContainerHigh = SageSurfaceHigh,
    outline = SubtleBorder,
    outlineVariant = SageSurfaceHigh
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF4CC3DC),
    onPrimary = Color(0xFF002A34),
    primaryContainer = DeepTeal,
    onPrimaryContainer = DeepTealContainer,
    secondary = JadeEmeraldLight,
    onSecondary = Color(0xFF003824),
    secondaryContainer = Color(0xFF09593E),
    onSecondaryContainer = JadeContainer,
    tertiary = WarmAmberLight,
    onTertiary = Color(0xFF3E2400),
    tertiaryContainer = Color(0xFF6B4200),
    onTertiaryContainer = AmberContainer,
    error = Color(0xFFFF8A8A),
    onError = Color(0xFF5A0A0A),
    errorContainer = Color(0xFF7D1D1D),
    onErrorContainer = CoralContainer,
    background = DarkBg,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainerLowest = DarkBg,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceHigh,
    surfaceContainerHigh = Color(0xFF213840),
    outline = DarkBorder,
    outlineVariant = Color(0xFF1F353C)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ChamCongTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
