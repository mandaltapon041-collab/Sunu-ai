package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalSunuPreset = staticCompositionLocalOf { SunuThemePreset.OBSIDIAN_VIOLET }

val SunuShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SunuTheme(
    preset: SunuThemePreset = SunuThemePreset.OBSIDIAN_VIOLET,
    content: @Composable () -> Unit
) {
    val scheme = darkColorScheme(
        primary = preset.primary,
        onPrimary = Color(0xFF0A0314),
        primaryContainer = preset.primary.copy(alpha = 0.22f),
        onPrimaryContainer = SoftLavender,
        secondary = preset.secondary,
        onSecondary = Color(0xFF04101A),
        secondaryContainer = preset.secondary.copy(alpha = 0.2f),
        onSecondaryContainer = SoftLavender,
        tertiary = preset.tertiary,
        onTertiary = Color(0xFF1A0410),
        tertiaryContainer = preset.tertiary.copy(alpha = 0.2f),
        onTertiaryContainer = SoftLavender,
        background = preset.background,
        onBackground = SoftLavender,
        surface = preset.surface,
        onSurface = SoftLavender,
        surfaceVariant = preset.surfaceVariant,
        onSurfaceVariant = MutedLilac,
        outline = preset.primary.copy(alpha = 0.35f),
        outlineVariant = Color(0x33FFFFFF),
        error = ErrorRose,
        onError = Color(0xFF1C040A)
    )

    CompositionLocalProvider(LocalSunuPreset provides preset) {
        MaterialTheme(
            colorScheme = scheme,
            typography = SunuTypography,
            shapes = SunuShapes,
            content = content
        )
    }
}
