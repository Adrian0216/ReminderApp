package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 1. Professional Sage
private val SageLight = lightColorScheme(
    primary = Color(0xFF5D6400), secondary = Color(0xFFC2CC16),
    background = Color(0xFFFDFEF0), surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1C1D00), onSurface = Color(0xFF1C1D00),
    primaryContainer = Color(0xFFE4E9BC), onPrimaryContainer = Color(0xFF1C1D00)
)
private val SageDark = darkColorScheme(
    primary = Color(0xFFC2CC16), secondary = Color(0xFFE4E9BC),
    background = Color(0xFF1C1D00), surface = Color(0xFF2D2E15),
    onBackground = Color(0xFFFDFEF0), onSurface = Color(0xFFFDFEF0),
    primaryContainer = Color(0xFF4A4F00), onPrimaryContainer = Color(0xFFE4E9BC)
)

// 2. CAD Slate
private val CadLight = lightColorScheme(
    primary = Color(0xFF00897B), secondary = Color(0xFF0277BD),
    background = Color(0xFFE0F2F1), surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF00363A), onSurface = Color(0xFF00363A),
    primaryContainer = Color(0xFFB2DFDB), onPrimaryContainer = Color(0xFF004D40)
)
private val CadDark = darkColorScheme(
    primary = CadPrimary, secondary = CadSecondary,
    background = CadBackground, surface = CadSurface,
    onBackground = CadOnBackground, onSurface = CadOnSurface,
    primaryContainer = Color(0xFF1A263B), onPrimaryContainer = Color(0xFF00FFC4)
)

// 3. Botanist Forest
private val BotanistLight = lightColorScheme(
    primary = GreenPrimary, secondary = YellowAccent,
    background = GreenBackground, surface = GreenSurface,
    onBackground = GreenOnBackground, onSurface = GreenOnSurface,
    primaryContainer = Color(0xFFE8F5E9), onPrimaryContainer = Color(0xFF1B5E20)
)
private val BotanistDark = darkColorScheme(
    primary = Color(0xFF81C784), secondary = YellowAccent,
    background = Color(0xFF1B3B2B), surface = Color(0xFF2E5B36),
    onBackground = Color(0xFFE8F5E9), onSurface = Color(0xFFF5FFF5),
    primaryContainer = Color(0xFF1B5E20), onPrimaryContainer = Color(0xFFA5D6A7)
)

// 4. Lavender Dusk
private val LavenderLight = lightColorScheme(
    primary = Color(0xFF7E57C2), secondary = Color(0xFFB39DDB),
    background = Color(0xFFF3EAFB), surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF262035), onSurface = Color(0xFF291F38),
    primaryContainer = Color(0xFFE1DDEC), onPrimaryContainer = Color(0xFF4527A0)
)
private val LavenderDark = darkColorScheme(
    primary = LavenderPrimary, secondary = LavenderSecondary,
    background = LavenderBackground, surface = LavenderSurface,
    onBackground = LavenderOnBackground, onSurface = LavenderOnSurface,
    primaryContainer = Color(0xFF291F38), onPrimaryContainer = Color(0xFFD1C4E9)
)

// 5. Onyx Cyberpunk
private val OnyxLight = lightColorScheme(
    primary = Color(0xFF0083B0), secondary = Color(0xFFD81B60),
    background = Color(0xFFF5F5F5), surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF14141A), onSurface = Color(0xFF0F0F12),
    primaryContainer = Color(0xFFE1F5FE), onPrimaryContainer = Color(0xFF01579B)
)
private val OnyxDark = darkColorScheme(
    primary = OnyxPrimary, secondary = OnyxSecondary,
    background = OnyxBackground, surface = OnyxSurface,
    onBackground = OnyxOnBackground, onSurface = OnyxOnSurface,
    primaryContainer = Color(0xFF14141A), onPrimaryContainer = Color(0xFF00FFE0)
)

// 6. Ocean Breeze
private val OceanLight = lightColorScheme(
    primary = OceanPrimary, secondary = OceanSecondary,
    background = OceanBackground, surface = OceanSurface,
    onBackground = OceanOnBackground, onSurface = OceanOnSurface,
    primaryContainer = Color(0xFFB3E5FC), onPrimaryContainer = Color(0xFF01579B)
)
private val OceanDark = darkColorScheme(
    primary = Color(0xFF4FC3F7), secondary = Color(0xFF81D4FA),
    background = Color(0xFF011A27), surface = Color(0xFF01304A),
    onBackground = Color(0xFFE1F5FE), onSurface = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF01579B), onPrimaryContainer = Color(0xFFE1F5FE)
)

// 7. Solar Flare
private val SolarLight = lightColorScheme(
    primary = Color(0xFFE65100), secondary = Color(0xFFFF8F00),
    background = Color(0xFFFFF3E0), surface = Color(0xFFFFE0B2),
    onBackground = Color(0xFF3E2723), onSurface = Color(0xFF2E1C11),
    primaryContainer = Color(0xFFFFCC80), onPrimaryContainer = Color(0xFFE65100)
)
private val SolarDark = darkColorScheme(
    primary = SolarPrimary, secondary = SolarSecondary,
    background = SolarBackground, surface = SolarSurface,
    onBackground = SolarOnBackground, onSurface = SolarOnSurface,
    primaryContainer = Color(0xFF3E2723), onPrimaryContainer = Color(0xFFFF8F00)
)

// 8. Cherry Blossom
private val CherryLight = lightColorScheme(
    primary = CherryPrimary, secondary = CherrySecondary,
    background = CherryBackground, surface = CherrySurface,
    onBackground = CherryOnBackground, onSurface = CherryOnSurface,
    primaryContainer = Color(0xFFF8BBD0), onPrimaryContainer = Color(0xFFD81B60)
)
private val CherryDark = darkColorScheme(
    primary = Color(0xFFF48FB1), secondary = Color(0xFFF06292),
    background = Color(0xFF310B1B), surface = Color(0xFF4D1229),
    onBackground = Color(0xFFFCE4EC), onSurface = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF880E4F), onPrimaryContainer = Color(0xFFF8BBD0)
)

// 9. Midnight City
private val MidnightLight = lightColorScheme(
    primary = Color(0xFF1E283A), secondary = Color(0xFFFBC02D),
    background = Color(0xFFF0F2F5), surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF131722), onSurface = Color(0xFF263238),
    primaryContainer = Color(0xFFCFD8DC), onPrimaryContainer = Color(0xFF1E283A)
)
private val MidnightDark = darkColorScheme(
    primary = MidnightPrimary, secondary = MidnightSecondary,
    background = MidnightBackground, surface = MidnightSurface,
    onBackground = MidnightOnBackground, onSurface = MidnightOnSurface,
    primaryContainer = Color(0xFF263238), onPrimaryContainer = Color(0xFFFFD54F)
)

// 10. Retro Sunset
private val RetroLight = lightColorScheme(
    primary = RetroPrimary, secondary = RetroSecondary,
    background = RetroBackground, surface = RetroSurface,
    onBackground = RetroOnBackground, onSurface = RetroOnSurface,
    primaryContainer = Color(0xFFFFCC80), onPrimaryContainer = Color(0xFFE64A19)
)
private val RetroDark = darkColorScheme(
    primary = Color(0xFFFF8A65), secondary = Color(0xFF9575CD),
    background = Color(0xFF251613), surface = Color(0xFF3E2723),
    onBackground = Color(0xFFFFE0B2), onSurface = Color(0xFFFFF3E0),
    primaryContainer = Color(0xFF4E342E), onPrimaryContainer = Color(0xFFFFAB91)
)

@Composable
fun ReminderTheme(
    themeName: String,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeName) {
        "cad_dark" -> CadDark
        "botanist" -> if (darkTheme) BotanistDark else BotanistLight
        "lavender_dusk" -> if (darkTheme) LavenderDark else LavenderLight
        "onyx_neon" -> if (darkTheme) OnyxDark else OnyxLight
        "ocean_breeze" -> if (darkTheme) OceanDark else OceanLight
        "solar_flare" -> if (darkTheme) SolarDark else SolarLight
        "cherry_blossom" -> if (darkTheme) CherryDark else CherryLight
        "midnight_city" -> if (darkTheme) MidnightDark else MidnightLight
        "retro_sunset" -> if (darkTheme) RetroDark else RetroLight
        else -> if (darkTheme) SageDark else SageLight
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
