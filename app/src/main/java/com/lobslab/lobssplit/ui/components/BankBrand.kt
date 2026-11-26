package com.lobslab.lobssplit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes

@Immutable
data class BankBrandStyle(
    val markText: String,
    val badgeBackground: Color,
    val badgeContent: Color,
    val accent: Color,
    val container: Color,
    val needsBadgeBorder: Boolean = false
)

@Composable
fun rememberBankBrand(
    institutionName: String?,
    isDark: Boolean = isSystemInDarkTheme()
): BankBrandStyle {
    val fallbackCredit = LobsTheme.colors.credit
    val fallbackContainer = LobsTheme.colors.creditContainer
    val normalized = institutionName?.trim()?.lowercase().orEmpty()

    return remember(normalized, isDark, fallbackCredit, fallbackContainer) {
        when {
            normalized.contains("itaú") || normalized.contains("itau") -> BankBrandStyle(
                markText = "itaú",
                badgeBackground = Color(0xFFEC7000),
                badgeContent = Color.White,
                accent = if (isDark) Color(0xFFFF9E44) else Color(0xFFC85A00),
                container = if (isDark) Color(0xFF3D2100) else Color(0xFFFFF3E6)
            )
            normalized.contains("c6") -> BankBrandStyle(
                markText = "C6",
                badgeBackground = if (isDark) Color(0xFF2B2A28) else Color(0xFF171717),
                badgeContent = Color.White,
                accent = if (isDark) Color(0xFFE2E2E2) else Color(0xFF171717),
                container = if (isDark) Color(0xFF2B2A28) else Color(0xFFEFEEEB),
                needsBadgeBorder = isDark
            )
            normalized.contains("nubank") || normalized.contains("nu ") || normalized == "nu" -> BankBrandStyle(
                markText = "nu",
                badgeBackground = Color(0xFF820AD1),
                badgeContent = Color.White,
                accent = if (isDark) Color(0xFFC78BFF) else Color(0xFF820AD1),
                container = if (isDark) Color(0xFF2D0A47) else Color(0xFFF4E8FC)
            )
            normalized.contains("mercado pago") || normalized.contains("mercadopago") -> BankBrandStyle(
                markText = "MP",
                badgeBackground = Color(0xFF009EE3),
                badgeContent = Color.White,
                accent = if (isDark) Color(0xFF4FC3F7) else Color(0xFF0077B6),
                container = if (isDark) Color(0xFF002F47) else Color(0xFFE6F6FD)
            )
            else -> {
                val fallbackMark = institutionName
                    ?.filter { it.isLetterOrDigit() }
                    ?.take(2)
                    ?.uppercase()
                    ?.ifEmpty { "CC" }
                    ?: "CC"
                BankBrandStyle(
                    markText = fallbackMark,
                    badgeBackground = fallbackCredit,
                    badgeContent = Color.White,
                    accent = fallbackCredit,
                    container = fallbackContainer
                )
            }
        }
    }
}

@Composable
fun BankLogoBadge(
    brand: BankBrandStyle,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val baseModifier = modifier
        .size(size)
        .clip(shape)
        .background(brand.badgeBackground)
    val styledModifier = if (brand.needsBadgeBorder) {
        baseModifier.border(RdsShapes.BorderWidth, LobsTheme.colors.border, shape)
    } else {
        baseModifier
    }

    val fontSize = when {
        brand.markText.length >= 4 -> 9.sp
        brand.markText.length == 3 -> 10.sp
        else -> 11.sp
    }

    Box(
        modifier = styledModifier,
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = brand.markText,
            color = brand.badgeContent,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            lineHeight = fontSize,
            maxLines = 1
        )
    }
}
