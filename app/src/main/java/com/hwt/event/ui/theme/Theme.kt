package com.hwt.event.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

internal object EventElevation {
    val button = 0.dp
    val buttonPressed = 0.dp
    val surface = 1.dp
    val surfacePressed = 2.dp
    val dialog = 12.dp
    val toast = 4.dp
    val floatingButton = 4.dp
    val floatingButtonPressed = 6.dp
}

/**
 * Accent choices shown as swatches in Settings, using the BoardUI palette dots
 * (blue, purple, pink, red, orange, green, teal). Preference values of the
 * original "green"/"blue" options are kept so existing installs migrate cleanly.
 */
enum class EventPalette(val label: String, val preferenceValue: String, val previewColor: Color) {
    BLUE("蓝", "blue", BoardUi.Blue),
    PURPLE("紫", "purple", BoardUi.Purple),
    PINK("粉", "pink", BoardUi.Pink),
    RED("红", "red", BoardUi.Red),
    ORANGE("橙", "orange", BoardUi.Orange),
    GREEN("绿", "green", BoardUi.Green),
    TEAL("青", "teal", BoardUi.Teal);

    companion object {
        fun fromPreference(value: String?): EventPalette =
            entries.firstOrNull { it.preferenceValue == value } ?: BLUE
    }
}

/** Light/dark appearance preference; the default follows the system setting. */
enum class EventThemeMode(val label: String, val preferenceValue: String) {
    SYSTEM("跟随系统", "system"),
    LIGHT("浅色", "light"),
    DARK("深色", "dark");

    companion object {
        fun fromPreference(value: String?): EventThemeMode =
            entries.firstOrNull { it.preferenceValue == value } ?: SYSTEM
    }
}

/** Picks black or white text for a solid accent fill. */
internal fun Color.contrastInk(): Color = if (luminance() > 0.42f) BoardUi.Ink else Color.White

private fun boardLightScheme(accent: Color): ColorScheme = lightColorScheme(
    primary = accent,
    onPrimary = accent.contrastInk(),
    primaryContainer = lerp(Color.White, accent, 0.14f),
    onPrimaryContainer = lerp(accent, Color.Black, 0.36f),
    inversePrimary = lerp(accent, Color.White, 0.45f),
    secondary = Color(0xFF5F6368),
    onSecondary = Color.White,
    secondaryContainer = BoardUi.Paper,
    onSecondaryContainer = Color(0xFF1A1A1A),
    tertiary = BoardUi.Purple,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF0EDFF),
    onTertiaryContainer = Color(0xFF3B2A9E),
    background = BoardUi.White,
    onBackground = BoardUi.Ink,
    surface = BoardUi.White,
    onSurface = BoardUi.Ink,
    surfaceVariant = BoardUi.Paper,
    onSurfaceVariant = BoardUi.InkSecondary,
    surfaceTint = accent,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFF0F0F0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFCFCFC),
    surfaceContainer = Color(0xFFF9F9F9),
    surfaceContainerHigh = Color(0xFFF7F7F7),
    surfaceContainerHighest = Color(0xFFF2F2F2),
    inverseSurface = Color(0xFF1A1A1A),
    inverseOnSurface = Color(0xFFF5F5F5),
    outline = Color(0xFFB5B5B5),
    outlineVariant = BoardUi.Hairline,
    scrim = Color(0xFF000000),
    error = BoardUi.Error,
    onError = Color.White,
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF9B1C22)
)

private fun boardDarkScheme(accent: Color): ColorScheme = darkColorScheme(
    primary = lerp(accent, Color.White, 0.22f),
    onPrimary = lerp(accent, Color.Black, 0.84f),
    primaryContainer = lerp(BoardUi.NightSurface, accent, 0.30f),
    onPrimaryContainer = lerp(accent, Color.White, 0.74f),
    inversePrimary = accent,
    secondary = Color(0xFFB5B5B5),
    onSecondary = Color(0xFF1A1A1A),
    secondaryContainer = Color(0xFF242424),
    onSecondaryContainer = Color(0xFFEDEDED),
    tertiary = Color(0xFFB9A8FF),
    onTertiary = Color(0xFF21165C),
    tertiaryContainer = Color(0xFF34286B),
    onTertiaryContainer = Color(0xFFE4DDFF),
    background = BoardUi.Night,
    onBackground = BoardUi.NightInk,
    surface = BoardUi.NightSurface,
    onSurface = BoardUi.NightInk,
    surfaceVariant = BoardUi.NightPanel,
    onSurfaceVariant = BoardUi.NightInkSecondary,
    surfaceTint = accent,
    surfaceBright = Color(0xFF222222),
    surfaceDim = BoardUi.Night,
    surfaceContainerLowest = Color(0xFF080808),
    surfaceContainerLow = Color(0xFF101010),
    surfaceContainer = Color(0xFF161616),
    surfaceContainerHigh = Color(0xFF1C1C1C),
    surfaceContainerHighest = Color(0xFF232323),
    inverseSurface = Color(0xFFF5F5F5),
    inverseOnSurface = Color(0xFF1A1A1A),
    outline = Color(0xFF5E5E5E),
    outlineVariant = BoardUi.NightHairline,
    scrim = Color(0xFF000000),
    error = BoardUi.ErrorDark,
    onError = Color(0xFF3B0A0D),
    errorContainer = Color(0xFF4A1518),
    onErrorContainer = Color(0xFFFFD6D8)
)

@Composable
fun EventTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: EventPalette = EventPalette.BLUE,
    content: @Composable () -> Unit
) {
    val colorScheme = remember(palette, darkTheme) {
        if (darkTheme) boardDarkScheme(palette.previewColor) else boardLightScheme(palette.previewColor)
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
