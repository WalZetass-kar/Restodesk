package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class RestoDeksExtendedColors(
    val pendingBg: Color,
    val pendingInk: Color,
    val processingBg: Color,
    val processingInk: Color,
    val completedBg: Color,
    val completedInk: Color,
    val cancelledBg: Color,
    val cancelledInk: Color,
    val cardBorder: Color,
    val heroDarkStart: Color,
    val heroDarkEnd: Color
)

private val LightExtendedColors = RestoDeksExtendedColors(
    pendingBg = StatusPendingBgLight,
    pendingInk = StatusPendingInkLight,
    processingBg = StatusProcessingBgLight,
    processingInk = StatusProcessingInkLight,
    completedBg = StatusCompletedBgLight,
    completedInk = StatusCompletedInkLight,
    cancelledBg = StatusCancelledBgLight,
    cancelledInk = StatusCancelledInkLight,
    cardBorder = WarmHairline,
    heroDarkStart = Color(0xFF281912),
    heroDarkEnd = Color(0xFF5C2612)
)

private val DarkExtendedColors = RestoDeksExtendedColors(
    pendingBg = StatusPendingBgDark,
    pendingInk = StatusPendingInkDark,
    processingBg = StatusProcessingBgDark,
    processingInk = StatusProcessingInkDark,
    completedBg = StatusCompletedBgDark,
    completedInk = StatusCompletedInkDark,
    cancelledBg = StatusCancelledBgDark,
    cancelledInk = StatusCancelledInkDark,
    cardBorder = EspressoHairline,
    heroDarkStart = Color(0xFF261A14),
    heroDarkEnd = Color(0xFF562310)
)

val LocalRestoColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = TerracottaOnPrimary,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = TerracottaOnContainer,
    secondary = PandanSecondary,
    onSecondary = PandanOnSecondary,
    secondaryContainer = PandanContainer,
    onSecondaryContainer = PandanOnContainer,
    tertiary = TurmericTertiary,
    onTertiary = TurmericOnTertiary,
    tertiaryContainer = TurmericContainer,
    onTertiaryContainer = TurmericOnContainer,
    background = AlabasterBackground,
    onBackground = EspressoOnBackground,
    surface = CrispIvorySurface,
    onSurface = EspressoOnBackground,
    surfaceVariant = WarmParchmentVariant,
    onSurfaceVariant = WarmMutedInk,
    outline = WarmOutline,
    outlineVariant = WarmHairline,
    error = ErrorCrimson,
    errorContainer = ErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = TerracottaDarkPrimary,
    onPrimary = TerracottaDarkOnPrimary,
    primaryContainer = TerracottaDarkContainer,
    onPrimaryContainer = TerracottaDarkOnContainer,
    secondary = PandanDarkSecondary,
    onSecondary = PandanDarkOnSecondary,
    secondaryContainer = PandanDarkContainer,
    onSecondaryContainer = PandanDarkOnContainer,
    tertiary = TurmericDarkTertiary,
    onTertiary = TurmericDarkOnTertiary,
    tertiaryContainer = TurmericDarkContainer,
    onTertiaryContainer = TurmericDarkOnContainer,
    background = EspressoBackground,
    onBackground = IvoryOnDark,
    surface = EspressoSurface,
    onSurface = IvoryOnDark,
    surfaceVariant = EspressoSurfaceVariant,
    onSurfaceVariant = WarmAshInk,
    outline = EspressoOutline,
    outlineVariant = EspressoHairline
)

@Composable
fun RestoDeksTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalRestoColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
