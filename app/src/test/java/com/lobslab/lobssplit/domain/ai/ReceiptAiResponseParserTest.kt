package com.lobslab.lobssplit.domain.ai

import com.lobslab.lobssplit.domain.model.ReceiptLineItem
import com.lobslab.lobssplit.domain.model.ReceiptSourceType
import com.lobslab.lobssplit.domain.parser.ParsedReceiptDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReceiptAiResponseParserTest {

    @Test
    fun parsesCleanGeminiJsonIntoEnrichment() {
        val json = """
            {
              "merchantName": "Supermercado Hirota",
              "merchantCnpj": "12.345.678/0001-90",
              "issueDate": "2026-11-26",
              "totalCents": 14890,
              "items": [
                {"name": "Arroz Camil Tipo 1 5kg", "quantityText": "1un", "totalCents": 2990},
                {"name": "Detergente Ypê Neutro", "quantityText": "2un", "totalCents": 650}
              ],
              "suggestedTags": ["Mercado", "Limpeza", "mercado"],
              "consumptionSummary": "Compras de despensa e limpeza básica para a casa.",
              "matchedTransactionId": "tx_pluggy_99"
            }
        """.trimIndent()

        val result = ReceiptAiResponseParser.parseEnrichmentJson(json, modelUsed = "gemini-3.5-flash-lite")

        assertEquals("Supermercado Hirota", result.normalizedMerchantName)
        assertEquals("12.345.678/0001-90", result.merchantCnpj)
        assertEquals(LocalDate.of(2026, 11, 26), result.issueDate)
        assertEquals(14890L, result.totalCents)
        assertEquals(2, result.normalizedItems.size)
        assertEquals("Arroz Camil Tipo 1 5kg", result.normalizedItems[0].name)
        assertEquals(2990L, result.normalizedItems[0].totalCents)
        assertEquals(listOf("Mercado", "Limpeza"), result.suggestedTags)
        assertEquals("tx_pluggy_99", result.matchedTransactionId)
        assertEquals("gemini-3.5-flash-lite", result.modelUsed)
    }

    @Test
    fun parsesMarkdownFencedJsonWithBrDate() {
        val fenced = """
            ```json
            {
              "merchantName": "Droga Raia",
              "merchantCnpj": null,
              "issueDate": "25/11/2026",
              "totalCents": 7450,
              "items": [
                {"name": "Dipirona Sódica", "quantityText": "", "totalCents": 1990}
              ],
              "suggestedTags": ["Farmácia", "Saúde"],
              "consumptionSummary": null,
              "matchedTransactionId": ""
            }
            ```
        """.trimIndent()

        val result = ReceiptAiResponseParser.parseEnrichmentJson(fenced)

        assertEquals("Droga Raia", result.normalizedMerchantName)
        assertNull(result.merchantCnpj)
        assertEquals(LocalDate.of(2026, 11, 25), result.issueDate)
        assertEquals(7450L, result.totalCents)
        assertEquals("1x", result.normalizedItems.first().quantityText)
        assertNull(result.consumptionSummary)
        assertNull(result.matchedTransactionId)
    }

    @Test
    fun mergePreservesVerifiedTotalsAndItemCentsOnSefazDraft() {
        val sefazDraft = ParsedReceiptDraft(
            accessKey = "35261112345678000190650010000123451000123456",
            sourceType = ReceiptSourceType.NFCE,
            rawQrContent = "https://www.nfce.fazenda.sp.gov.br/...",
            merchantName = "HIROTA COMERCIO LTDA",
            merchantCnpj = "12.345.678/0001-90",
            issueDate = LocalDate.of(2026, 11, 26),
            totalCents = 14890L,
            items = listOf(
                ReceiptLineItem(name = "ARR T1 CAMIL 5KG", quantityText = "1UN", totalCents = 2990L),
                ReceiptLineItem(name = "DET LIQ YPE 500ML", quantityText = "2UN", totalCents = 650L)
            )
        )
        val ai = AiReceiptEnrichment(
            normalizedMerchantName = "Supermercado Hirota",
            issueDate = LocalDate.of(2026, 11, 20), // IA sugeriu data errada -> SEFAZ deve prevalecer
            totalCents = 99999L, // IA alucinou total diferente -> SEFAZ deve prevalecer
            normalizedItems = listOf(
                ReceiptLineItem(name = "Arroz Camil 5kg", quantityText = "1x", totalCents = 100L),
                ReceiptLineItem(name = "Detergente Ypê", quantityText = "2x", totalCents = 200L)
            ),
            suggestedTags = listOf("Mercado", "Limpeza"),
            consumptionSummary = "Alimentos básicos e itens de limpeza.",
            matchedTransactionId = "tx_1"
        )

        val merged = ReceiptAiResponseParser.mergeEnrichmentIntoDraft(sefazDraft, ai)

        assertEquals(14890L, merged.totalCents)
        assertEquals(LocalDate.of(2026, 11, 26), merged.issueDate)
        assertEquals("Supermercado Hirota", merged.merchantName)
        assertEquals("Arroz Camil 5kg", merged.items[0].name)
        assertEquals("1UN", merged.items[0].quantityText)
        assertEquals(2990L, merged.items[0].totalCents)
        assertEquals(650L, merged.items[1].totalCents)
        assertEquals(listOf("Mercado", "Limpeza"), merged.suggestedTags)
        assertEquals("tx_1", merged.aiMatchedTransactionId)
        assertTrue(merged.aiEnriched)
    }

    @Test
    fun mergePopulatesEmptyPhotoDraftIncludingAmountsAndClearsCaptchaWarning() {
        val emptyPhotoDraft = ParsedReceiptDraft(
            accessKey = "35261112345678000190650010000123451000123456",
            sourceType = ReceiptSourceType.MANUAL_LINK,
            rawQrContent = "Foto de cupom (Gemini AI)",
            enrichmentNote = "Portal da SEFAZ pediu verificação humana (CAPTCHA)."
        )
        val ai = AiReceiptEnrichment(
            normalizedMerchantName = "Padaria Bella Paulista",
            merchantCnpj = "98.765.432/0001-10",
            issueDate = LocalDate.of(2026, 11, 26),
            totalCents = 4250L,
            normalizedItems = listOf(
                ReceiptLineItem(name = "Pão Francês", quantityText = "500g", totalCents = 1250L),
                ReceiptLineItem(name = "Café Expresso", quantityText = "2x", totalCents = 3000L)
            ),
            suggestedTags = listOf("Padaria", "Café"),
            consumptionSummary = "Café da manhã e padaria."
        )

        val merged = ReceiptAiResponseParser.mergeEnrichmentIntoDraft(emptyPhotoDraft, ai)

        assertEquals("Padaria Bella Paulista", merged.merchantName)
        assertEquals("98.765.432/0001-10", merged.merchantCnpj)
        assertEquals(LocalDate.of(2026, 11, 26), merged.issueDate)
        assertEquals(4250L, merged.totalCents)
        assertEquals(2, merged.items.size)
        assertEquals(listOf("Padaria", "Café"), merged.suggestedTags)
        assertNull(merged.enrichmentNote)
        assertTrue(merged.aiEnriched)
    }
}
