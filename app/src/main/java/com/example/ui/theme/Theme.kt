package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

data class ThemePresetOption(
    val id: String,
    val label: String,
    val primaryColor: Color,
)

val THEME_PRESET_OPTIONS: List<ThemePresetOption> = listOf(
    ThemePresetOption(id = "pinus", label = "Hijau Pinus", primaryColor = PinePrimary),
    ThemePresetOption(id = "samudra", label = "Biru Samudra", primaryColor = Color(0xFF0F4C81)),
    ThemePresetOption(id = "terakota", label = "Terakota", primaryColor = Color(0xFF9A3412)),
    ThemePresetOption(id = "plum", label = "Ungu Plum", primaryColor = Color(0xFF581C87)),
    ThemePresetOption(id = "batu", label = "Batu Arang", primaryColor = Color(0xFF27272A)),
)

fun primaryColorForPreset(presetId: String): Color =
    THEME_PRESET_OPTIONS.firstOrNull { it.id == presetId }?.primaryColor ?: PinePrimary

private fun joembeLightColorScheme(primaryAccent: Color): ColorScheme = lightColorScheme(
    primary = primaryAccent,
    onPrimary = PureWhite,
    primaryContainer = primaryAccent.copy(alpha = 0.12f),
    onPrimaryContainer = primaryAccent,
    secondary = InkDark,
    onSecondary = PureWhite,
    secondaryContainer = StageNeutral,
    onSecondaryContainer = InkDark,
    background = CanvasWarm,
    onBackground = InkDark,
    surface = PureWhite,
    onSurface = InkDark,
    surfaceVariant = StageNeutral,
    onSurfaceVariant = MutedText,
    outline = BorderHairline,
    outlineVariant = StageNeutral,
    error = ErrorRed,
    onError = PureWhite,
    errorContainer = ErrorBg,
    onErrorContainer = ErrorRed,
)

@Composable
fun JoembeTheme(
    themePreset: String = "pinus",
    content: @Composable () -> Unit,
) {
    val accent = primaryColorForPreset(themePreset)
    MaterialTheme(
        colorScheme = joembeLightColorScheme(accent),
        typography = JoembeTypography,
        shapes = JoembeShapes,
        content = content,
    )
}
