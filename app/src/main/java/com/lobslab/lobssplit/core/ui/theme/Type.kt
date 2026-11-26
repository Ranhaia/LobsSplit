package com.lobslab.lobssplit.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Escala tipográfica do LobsSplit baseada em DESIGN_SYSTEM.md.
 * Valores monetários utilizam sempre fontFeatureSettings = "tnum" (números tabulares).
 */
object LobsTextStyles {
    val DisplayBalance = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontFeatureSettings = "tnum"
    )

    val HeadlineSection = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontFeatureSettings = "tnum"
    )

    val TitleCard = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    )

    val BodyItem = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp
    )

    val AmountRow = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum"
    )

    val CaptionMeta = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
}

val LobsTypography = Typography(
    displaySmall = LobsTextStyles.DisplayBalance,
    headlineSmall = LobsTextStyles.HeadlineSection,
    titleMedium = LobsTextStyles.TitleCard,
    bodyLarge = LobsTextStyles.BodyItem,
    bodyMedium = LobsTextStyles.AmountRow,
    bodySmall = LobsTextStyles.CaptionMeta,
    labelMedium = LobsTextStyles.CaptionMeta
)
