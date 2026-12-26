package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
    primary = TacticalAmber,
    onPrimary = SlateBg,
    primaryContainer = TacticalAmberDark,
    onPrimaryContainer = InkWhite,
    secondary = GlooCyan,
    onSecondary = SlateBg,
    secondaryContainer = GlooCyanDark,
    onSecondaryContainer = InkWhite,
    tertiary = CapaCrimson,
    onTertiary = InkWhite,
    background = SlateBg,
    onBackground = InkWhite,
    surface = SlateSurface,
    onSurface = InkWhite,
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = InkMuted,
    outline = HairlineSlate,
    error = CapaCrimson,
    onError = InkWhite
)

private val TacticalShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = Typography,
        shapes = TacticalShapes,
        content = content
    )
}
