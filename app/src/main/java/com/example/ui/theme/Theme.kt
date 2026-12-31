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
    primary = ForestDeep,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldOnContainerLight,
    secondary = EmeraldVibrant,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2EC),
    onSecondaryContainer = ForestDeep,
    tertiary = WarningAmber,
    onTertiary = Color.White,
    tertiaryContainer = WarningAmberBgLight,
    onTertiaryContainer = Color(0xFF78350F),
    error = DangerCoral,
    onError = Color.White,
    errorContainer = DangerCoralBgLight,
    onErrorContainer = Color(0xFF7F1D1D),
    background = CanvasLight,
    onBackground = InkPrimaryLight,
    surface = SurfaceLight,
    onSurface = InkPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkSecondaryLight,
    outline = OutlineLight,
    outlineVariant = OutlineSubtleLight
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldMint,
    onPrimary = Color(0xFF04261D),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldOnContainerDark,
    secondary = EmeraldVibrant,
    onSecondary = Color(0xFF04261D),
    secondaryContainer = SurfaceVariantDark,
    onSecondaryContainer = InkPrimaryDark,
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF3E2600),
    tertiaryContainer = WarningAmberBgDark,
    onTertiaryContainer = Color(0xFFFDE68A),
    error = DangerCoralDark,
    onError = Color(0xFF450A0A),
    errorContainer = DangerCoralBgDark,
    onErrorContainer = Color(0xFFFECACA),
    background = CanvasDark,
    onBackground = InkPrimaryDark,
    surface = SurfaceDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = InkSecondaryDark,
    outline = OutlineDark,
    outlineVariant = OutlineSubtleDark
)

val ClearSpendShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ClearSpendTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ClearSpendTypography,
        shapes = ClearSpendShapes,
        content = content
    )
}
