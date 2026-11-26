package com.lobslab.lobssplit.domain.calculator

import com.lobslab.lobssplit.domain.model.FiscalReceipt
import com.lobslab.lobssplit.domain.model.ReceiptLineItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ConsumptionInsightsCalculatorTest {

    private fun sampleReceipt(
        id: String,
        date: LocalDate,
        totalCents: Long,
        tags: List<String>,
        items: List<ReceiptLineItem>
    ) = FiscalReceipt(
        id = id,
        merchantName = "Mercado",
        issueDate = date,
        totalCents = totalCents,
        items = items,
        tags = tags
    )

    @Test
    fun summarizesMonthlyConsumptionByCustomCategories() {
        val receipts = listOf(
            sampleReceipt(
                id = "r1",
                date = LocalDate.of(2026, 11, 5),
                totalCents = 15000L,
                tags = listOf("Mercado"),
                items = listOf(ReceiptLineItem("Arroz 5kg", "1x", 3000L))
            ),
            sampleReceipt(
                id = "r2",
                date = LocalDate.of(2026, 11, 10),
                totalCents = 5000L,
                tags = listOf("Delivery"),
                items = listOf(ReceiptLineItem("Pizza", "1x", 5000L))
            )
        )

        val summary = ConsumptionInsightsCalculator.summarizeByCategory(
            receipts = receipts,
            customCategories = listOf("Mercado", "Delivery", "Restaurante"),
            month = YearMonth.of(2026, 11)
        )

        assertEquals(3, summary.size)
        assertEquals("Mercado", summary[0].category)
        assertEquals(15000L, summary[0].totalCents)
        assertEquals(75, summary[0].sharePercent)
        assertEquals("Delivery", summary[1].category)
        assertEquals(25, summary[1].sharePercent)
        assertEquals("Restaurante", summary[2].category)
        assertEquals(0L, summary[2].totalCents)
    }

    @Test
    fun buildsMonthlyRankingWithTrendAgainstPreviousMonth() {
        val receipts = listOf(
            // Outubro: Leite #1 (2x), Café #2 (1x)
            sampleReceipt(
                id = "oct1",
                date = LocalDate.of(2026, 10, 5),
                totalCents = 2000L,
                tags = listOf("Mercado"),
                items = listOf(
                    ReceiptLineItem("Leite Integral", "1x", 600L),
                    ReceiptLineItem("Café em Pó", "1x", 1400L)
                )
            ),
            sampleReceipt(
                id = "oct2",
                date = LocalDate.of(2026, 10, 18),
                totalCents = 600L,
                tags = listOf("Mercado"),
                items = listOf(ReceiptLineItem("Leite Integral", "1x", 600L))
            ),
            // Novembro: Café #1 (2x -> subiu de #2 para #1), Leite #2 (1x -> caiu), Banana #3 (NEW)
            sampleReceipt(
                id = "nov1",
                date = LocalDate.of(2026, 11, 4),
                totalCents = 2500L,
                tags = listOf("Mercado"),
                items = listOf(
                    ReceiptLineItem("Café em Pó", "1x", 1500L),
                    ReceiptLineItem("Leite Integral", "1x", 600L),
                    ReceiptLineItem("Banana Prata", "1kg", 400L)
                )
            ),
            sampleReceipt(
                id = "nov2",
                date = LocalDate.of(2026, 11, 20),
                totalCents = 1500L,
                tags = listOf("Mercado"),
                items = listOf(ReceiptLineItem("Café em Pó", "1x", 1500L))
            )
        )

        val ranking = ConsumptionInsightsCalculator.buildMonthlyItemRanking(
            receipts = receipts,
            month = YearMonth.of(2026, 11),
            byValue = false
        )

        assertEquals(3, ranking.size)
        assertEquals("Café em Pó", ranking[0].displayName)
        assertEquals(RankTrend.UP, ranking[0].trend)
        assertEquals(1, ranking[0].rankDelta)

        assertEquals("Leite Integral", ranking[1].displayName)
        assertEquals(RankTrend.DOWN, ranking[1].trend)
        assertEquals(-1, ranking[1].rankDelta)

        assertEquals("Banana Prata", ranking[2].displayName)
        assertEquals(RankTrend.NEW, ranking[2].trend)
    }

    @Test
    fun ranksByTotalValueWhenByValueEnabled() {
        val receipts = listOf(
            sampleReceipt(
                id = "r1",
                date = LocalDate.of(2026, 11, 2),
                totalCents = 10000L,
                tags = listOf("Mercado"),
                items = listOf(
                    ReceiptLineItem("Pão", "1x", 500L),
                    ReceiptLineItem("Pão", "1x", 500L),
                    ReceiptLineItem("Azeite Extra Virgem", "1x", 4500L)
                )
            )
        )

        val ranking = ConsumptionInsightsCalculator.buildMonthlyItemRanking(
            receipts = receipts,
            month = YearMonth.of(2026, 11),
            byValue = true
        )

        assertEquals("Azeite Extra Virgem", ranking.first().displayName)
        assertEquals(4500L, ranking.first().totalCents)
    }

    @Test
    fun suggestsRestockItemsBasedOnPurchaseFrequency() {
        val receipts = listOf(
            sampleReceipt(
                id = "r1",
                date = LocalDate.of(2026, 11, 1),
                totalCents = 1800L,
                tags = listOf("Mercado"),
                items = listOf(ReceiptLineItem("Café em Pó", "1x", 1800L))
            ),
            sampleReceipt(
                id = "r2",
                date = LocalDate.of(2026, 11, 13),
                totalCents = 1900L,
                tags = listOf("Mercado"),
                items = listOf(ReceiptLineItem("Café em Pó", "1x", 1900L))
            )
        )

        val suggestions = ConsumptionInsightsCalculator.buildShoppingSuggestions(
            receipts = receipts,
            today = LocalDate.of(2026, 11, 26)
        )

        assertEquals(1, suggestions.size)
        assertEquals("Café em Pó", suggestions[0].itemName)
        assertEquals(12, suggestions[0].averageIntervalDays)
        assertEquals(13, suggestions[0].daysSinceLastPurchase)
        assertEquals(1900L, suggestions[0].estimatedPriceCents)
        assertTrue(suggestions[0].urgencyLabel.contains("acabando", ignoreCase = true))
    }
}
