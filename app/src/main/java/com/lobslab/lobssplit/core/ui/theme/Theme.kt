package com.lobslab.lobssplit.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LobsExtendedColors(
    val border: Color,
    val muted: Color,
    val mutedForeground: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerText: Color,
    val dangerContainer: Color,
    val credit: Color,
    val creditContainer: Color,
    val aiSurface: Color,
    val aiTextLow: Color,
    val aiTextHigh: Color
)

private val LightExtendedColors = LobsExtendedColors(
    border = LobsColors.LightBorder,
    muted = LobsColors.LightMuted,
    mutedForeground = LobsColors.LightMutedForeground,
    success = LobsColors.SuccessLight,
    successContainer = LobsColors.SuccessContainerLight,
    warning = LobsColors.WarningLight,
    warningContainer = LobsColors.WarningContainerLight,
    danger = LobsColors.DangerLight,
    dangerText = LobsColors.DangerLight,
    dangerContainer = LobsColors.DangerContainerLight,
    credit = LobsColors.CreditLight,
    creditContainer = LobsColors.CreditContainerLight,
    aiSurface = LobsColors.AiSurfaceLight,
    aiTextLow = LobsColors.AiTextLowLight,
    aiTextHigh = LobsColors.AiTextHighLight
)

private val DarkExtendedColors = LobsExtendedColors(
    border = LobsColors.DarkBorder,
    muted = LobsColors.DarkMuted,
    mutedForeground = LobsColors.DarkMutedForeground,
    success = LobsColors.SuccessDark,
    successContainer = LobsColors.SuccessContainerDark,
    warning = LobsColors.WarningDark,
    warningContainer = LobsColors.WarningContainerDark,
    danger = LobsColors.DangerDark,
    dangerText = LobsColors.DangerTextDark,
    dangerContainer = LobsColors.DangerContainerDark,
    credit = LobsColors.CreditDark,
    creditContainer = LobsColors.CreditContainerDark,
    aiSurface = LobsColors.AiSurfaceDark,
    aiTextLow = LobsColors.AiTextLowDark,
    aiTextHigh = LobsColors.AiTextHighDark
)

val LocalLobsExtendedColors = staticCompositionLocalOf { LightExtendedColors }

private val LobsLightColorScheme = lightColorScheme(
    primary = LobsColors.LightPrimary,
    onPrimary = LobsColors.LightPrimaryForeground,
    secondary = LobsColors.LightSecondary,
    onSecondary = LobsColors.LightSecondaryForeground,
    background = LobsColors.LightBackground,
    onBackground = LobsColors.LightForeground,
    surface = LobsColors.LightCard,
    onSurface = LobsColors.LightCardForeground,
    surfaceVariant = LobsColors.LightMuted,
    onSurfaceVariant = LobsColors.LightMutedForeground,
    outline = LobsColors.LightBorder,
    outlineVariant = LobsColors.LightBorder,
    error = LobsColors.DangerLight,
    onError = Color.White,
    errorContainer = LobsColors.DangerContainerLight,
    onErrorContainer = LobsColors.DangerLight
)

private val LobsDarkColorScheme = darkColorScheme(
    primary = LobsColors.DarkPrimary,
    onPrimary = LobsColors.DarkPrimaryForeground,
    secondary = LobsColors.DarkSecondary,
    onSecondary = LobsColors.DarkSecondaryForeground,
    background = LobsColors.DarkBackground,
    onBackground = LobsColors.DarkForeground,
    surface = LobsColors.DarkCard,
    onSurface = LobsColors.DarkCardForeground,
    surfaceVariant = LobsColors.DarkMuted,
    onSurfaceVariant = LobsColors.DarkMutedForeground,
    outline = LobsColors.DarkBorder,
    outlineVariant = LobsColors.DarkBorder,
    error = LobsColors.DangerDark,
    onError = Color.White,
    errorContainer = LobsColors.DangerContainerDark,
    onErrorContainer = LobsColors.DangerTextDark
)

private val LobsMaterialShapes = Shapes(
    small = RoundedCornerShape(RdsShapes.RadiusSm),
    medium = RoundedCornerShape(RdsShapes.RadiusLg),
    large = RoundedCornerShape(RdsShapes.RadiusXl),
    extraLarge = RoundedCornerShape(RdsShapes.Radius2x)
)

object LobsTheme {
    val colors: LobsExtendedColors
        @Composable
        get() = LocalLobsExtendedColors.current
}

@Composable
fun LobsSplitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) LobsDarkColorScheme else LobsLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalLobsExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LobsTypography,
            shapes = LobsMaterialShapes,
            content = content
        )
    }
}
