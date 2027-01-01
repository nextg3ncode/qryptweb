package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val QryptDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = VoidObsidian,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = PlasmaViolet,
    onSecondary = VoidObsidian,
    secondaryContainer = DeepVioletContainer,
    onSecondaryContainer = PlasmaViolet,
    tertiary = QuantumEmerald,
    onTertiary = VoidObsidian,
    tertiaryContainer = DeepEmeraldContainer,
    onTertiaryContainer = QuantumEmerald,
    error = NukeCrimson,
    onError = IceTextPrimary,
    errorContainer = DeepCrimsonContainer,
    onErrorContainer = NukeCrimson,
    background = VoidObsidian,
    onBackground = IceTextPrimary,
    surface = QuantumSlate,
    onSurface = IceTextPrimary,
    surfaceVariant = CyberPanel,
    onSurfaceVariant = IceTextSecondary,
    surfaceContainerLowest = VoidObsidian,
    surfaceContainerLow = QuantumSlate,
    surfaceContainer = CyberPanel,
    surfaceContainerHigh = CyberPanelElevated,
    outline = CyberBorder,
    outlineVariant = CyanMuted,
)

private val QryptShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun QryptWebTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = QryptDarkColorScheme,
        typography = QryptTypography,
        shapes = QryptShapes,
        content = content,
    )
}
