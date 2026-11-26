package com.lobslab.lobssplit.core.util

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/**
 * Formata valores monetários armazenados em centavos ([Long]) para Real Brasileiro (BRL).
 */
object CurrencyFormatter {
    private val ptBrLocale: Locale = Locale.forLanguageTag("pt-BR")

    fun formatBrl(
        amountCents: Long,
        showPositiveSign: Boolean = false,
        masked: Boolean = false
    ): String {
        if (masked) return "R$ •••••"

        val formatter = NumberFormat.getCurrencyInstance(ptBrLocale)
        val absDecimal = BigDecimal.valueOf(abs(amountCents), 2)
        val formattedAbs = formatter.format(absDecimal)

        return when {
            amountCents < 0 -> "-$formattedAbs"
            amountCents > 0 && showPositiveSign -> "+$formattedAbs"
            else -> formattedAbs
        }
    }

    /**
     * Converte entrada de texto (ex: "150,90", "1.200,50", "45") para centavos [Long]
     * usando [BigDecimal] sem passar por ponto flutuante.
     */
    fun parseBrlInputToCents(input: String): Long? {
        val cleaned = input.trim()
            .replace("R$", "")
            .replace(" ", "")
        if (cleaned.isEmpty()) return null

        val normalized = when {
            cleaned.contains(",") -> cleaned.replace(".", "").replace(",", ".")
            cleaned.count { it == '.' } > 1 -> cleaned.replace(".", "")
            else -> cleaned
        }

        return runCatching {
            val decimal = BigDecimal(normalized)
            if (decimal < BigDecimal.ZERO) return null
            decimal.multiply(BigDecimal(100)).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
        }.getOrNull()
    }
}
