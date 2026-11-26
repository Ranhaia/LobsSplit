package com.lobslab.lobssplit.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Tokens de cor do Design System R.DS documentados em DESIGN_SYSTEM.md.
 */
object LobsColors {
    // --- Superfícies & Neutros (Light — :root do R.DS) ---
    val LightBackground = Color(0xFFF5F3F1)
    val LightForeground = Color(0xFF1C1B19)
    val LightCard = Color(0xFFFFFFFF)
    val LightCardForeground = Color(0xFF1C1B19)
    val LightPrimary = Color(0xFF171717)
    val LightPrimaryForeground = Color(0xFFFFFFFF)
    val LightSecondary = Color(0xFFE2E2E2)
    val LightSecondaryForeground = Color(0xFF1B1B1B)
    val LightMuted = Color(0xFFEFEEEB)
    val LightMutedForeground = Color(0xFF494741)
    val LightBorder = Color(0xFFC9C6BF)
    val LightInput = Color(0xFF797771)
    val LightRing = Color(0xFF5E5E5E)

    // --- Superfícies & Neutros (Dark — .dark do R.DS) ---
    val DarkBackground = Color(0xFF141311)
    val DarkForeground = Color(0xFFE3E2DF)
    val DarkCard = Color(0xFF201F1D)
    val DarkCardForeground = Color(0xFFE3E2DF)
    val DarkPrimary = Color(0xFFE2E2E2)
    val DarkPrimaryForeground = Color(0xFF1B1B1B)
    val DarkSecondary = Color(0xFF474747)
    val DarkSecondaryForeground = Color(0xFFE2E2E2)
    val DarkMuted = Color(0xFF2B2A28)
    val DarkMutedForeground = Color(0xFFC9C6BF)
    val DarkBorder = Color(0xFF494741)
    val DarkInput = Color(0xFF93908A)
    val DarkRing = Color(0xFFC6C6C6)

    // --- Semântica Financeira (Primitivos globais do R.DS) ---
    val SuccessLight = Color(0xFF007A11)
    val SuccessDark = Color(0xFF83D186)
    val SuccessContainerLight = Color(0xFFEDF9ED)
    val SuccessContainerDark = Color(0xFF003C00)

    val WarningLight = Color(0xFF8F5500)
    val WarningDark = Color(0xFFE1B34D)
    val WarningContainerLight = Color(0xFFFBF4E6)
    val WarningContainerDark = Color(0xFF492400)

    val DangerLight = Color(0xFFB91B25)
    val DangerDark = Color(0xFFC82E32)
    val DangerTextDark = Color(0xFFFF998C)
    val DangerContainerLight = Color(0xFFFFF0EE)
    val DangerContainerDark = Color(0xFF5C0205)

    val CreditLight = Color(0xFF305AC2)
    val CreditDark = Color(0xFF90B9FF)
    val CreditContainerLight = Color(0xFFEEF5FF)
    val CreditContainerDark = Color(0xFF0D2769)

    // --- Tokens de IA (--ai-* do R.DS) ---
    val AiSurfaceLight = Color(0xFFF9F9FF)
    val AiTextLowLight = Color(0xFF47359C)
    val AiTextHighLight = Color(0xFF20005F)
    val AiSurfaceDark = Color(0xFF20005F)
    val AiTextLowDark = Color(0xFFC2C1FF)
    val AiTextHighDark = Color(0xFFEFEFFF)

    // --- Paleta Categórica para Gráficos (--color-categorical-1..10 do R.DS) ---
    val CategoricalCharts = listOf(
        Color(0xFF007CC1),
        Color(0xFF008D57),
        Color(0xFFB45100),
        Color(0xFF8C52B8),
        Color(0xFFBD4049),
        Color(0xFF008A96),
        Color(0xFF936B00),
        Color(0xFF5366CE)
    )
}
