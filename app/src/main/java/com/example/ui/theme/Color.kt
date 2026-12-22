package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Obsidian & Neon Violet palette
val SunuObsidian = Color(0xFF07030E)
val SunuVoidPurple = Color(0xFF0E051B)
val SunuDeepSurface = Color(0xFF150929)
val SunuGlassCard = Color(0xCC1E0E38)
val SunuGlassCardHigh = Color(0xE029144B)
val SunuGlassBorder = Color(0x55A855F7)

val NeonViolet = Color(0xFFA855F7)
val NeonVioletBright = Color(0xFFC084FC)
val ElectricBlue = Color(0xFF38BDF8)
val SakuraPink = Color(0xFFF472B6)
val SoftLavender = Color(0xFFF5F0FF)
val MutedLilac = Color(0xFFB7A6D4)
val SubtlePlum = Color(0xFF7B67A3)

val SuccessEmerald = Color(0xFF34D399)
val WarningAmber = Color(0xFFFBBF24)
val ErrorRose = Color(0xFFFB7185)

// Alternate Theme Presets
enum class SunuThemePreset(
    val id: String,
    val label: String,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color
) {
    OBSIDIAN_VIOLET(
        id = "obsidian_violet",
        label = "Obsidian Violet",
        primary = Color(0xFFA855F7),
        secondary = Color(0xFF38BDF8),
        tertiary = Color(0xFFF472B6),
        background = Color(0xFF07030E),
        surface = Color(0xFF120722),
        surfaceVariant = Color(0xFF21103C)
    ),
    CYBER_CYAN(
        id = "cyber_cyan",
        label = "Cyber Cyan",
        primary = Color(0xFF22D3EE),
        secondary = Color(0xFF818CF8),
        tertiary = Color(0xFFF472B6),
        background = Color(0xFF030A14),
        surface = Color(0xFF0A1628),
        surfaceVariant = Color(0xFF132642)
    ),
    SAKURA_ROSE(
        id = "sakura_rose",
        label = "Sakura Rose",
        primary = Color(0xFFF472B6),
        secondary = Color(0xFFC084FC),
        tertiary = Color(0xFF60A5FA),
        background = Color(0xFF120410),
        surface = Color(0xFF1F091B),
        surfaceVariant = Color(0xFF32112D)
    ),
    MIDNIGHT_ROYAL(
        id = "midnight_royal",
        label = "Midnight Royal",
        primary = Color(0xFF8B5CF6),
        secondary = Color(0xFFF59E0B),
        tertiary = Color(0xFFEC4899),
        background = Color(0xFF060414),
        surface = Color(0xFF100B28),
        surfaceVariant = Color(0xFF1E1644)
    );

    companion object {
        fun fromId(id: String): SunuThemePreset =
            entries.firstOrNull { it.id == id } ?: OBSIDIAN_VIOLET
    }
}
