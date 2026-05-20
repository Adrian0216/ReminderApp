package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CleanLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    secondary = LightSecondary,
    background = LightBackground,
    surface = LightSurface,
    onBackground = LightOnBackground,
    onSurface = LightOnSurface,
    onPrimary = Color.White,
    onSecondary = LightOnBackground,
    primaryContainer = Color(0xFFE4E9BC),
    onPrimaryContainer = Color(0xFF1C1D00),
    secondaryContainer = Color(0xFFF1F5D8),
    onSecondaryContainer = Color(0xFF5D6400)
)

private val CadColorScheme = darkColorScheme(
    primary = CadPrimary,
    secondary = CadSecondary,
    background = CadBackground,
    surface = CadSurface,
    onBackground = CadOnBackground,
    onSurface = CadOnSurface,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    primaryContainer = Color(0xFF1A263B),
    onPrimaryContainer = Color(0xFF00FFC4)
)

private val BotanistColorScheme = lightColorScheme(
    primary = GreenPrimary,
    secondary = YellowAccent,
    background = GreenBackground,
    surface = GreenSurface,
    onBackground = GreenOnBackground,
    onSurface = GreenOnSurface,
    onPrimary = Color.White,
    onSecondary = Color.Black,
    primaryContainer = Color(0xFFE8F5E9),
    onPrimaryContainer = Color(0xFF1B5E20)
)

private val LavenderDuskColorScheme = darkColorScheme(
    primary = LavenderPrimary,
    secondary = LavenderSecondary,
    background = LavenderBackground,
    surface = LavenderSurface,
    onBackground = LavenderOnBackground,
    onSurface = LavenderOnSurface,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    primaryContainer = Color(0xFF291F38),
    onPrimaryContainer = Color(0xFFD1C4E9)
)

private val OnyxNeonColorScheme = darkColorScheme(
    primary = OnyxPrimary,
    secondary = OnyxSecondary,
    background = OnyxBackground,
    surface = OnyxSurface,
    onBackground = OnyxOnBackground,
    onSurface = OnyxOnSurface,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    primaryContainer = Color(0xFF14141A),
    onPrimaryContainer = Color(0xFF00FFE0)
)

@Composable
fun ReminderTheme(
    themeName: String,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeName) {
        "cad_dark" -> CadColorScheme
        "botanist" -> BotanistColorScheme
        "lavender_dusk" -> LavenderDuskColorScheme
        "onyx_neon" -> OnyxNeonColorScheme
        else -> CleanLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
