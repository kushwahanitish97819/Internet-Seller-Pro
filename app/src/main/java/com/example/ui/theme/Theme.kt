package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FintechLightColorScheme = lightColorScheme(
    primary = NavyBlue,
    onPrimary = CrispWhite,
    primaryContainer = LightBlueTint,
    onPrimaryContainer = NavyBlue,
    secondary = IndigoAccent,
    onSecondary = CrispWhite,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = IndigoAccent,
    tertiary = SuccessEmerald,
    onTertiary = CrispWhite,
    tertiaryContainer = SuccessContainer,
    onTertiaryContainer = SuccessEmerald,
    background = IceBackground,
    onBackground = DarkText,
    surface = CrispWhite,
    onSurface = DarkText,
    surfaceVariant = SoftSurface,
    onSurfaceVariant = GreyText,
    surfaceContainerLowest = CrispWhite,
    surfaceContainerLow = IceBackground,
    surfaceContainer = CrispWhite,
    surfaceContainerHigh = ElevatedSurface,
    surfaceContainerHighest = HairlineBorder,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder.copy(alpha = 0.7f),
    error = AlertRed,
    onError = CrispWhite,
    errorContainer = AlertContainer,
    onErrorContainer = AlertRed
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun InternetSellerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FintechLightColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
