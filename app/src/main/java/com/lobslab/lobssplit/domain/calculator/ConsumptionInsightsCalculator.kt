package com.lobslab.lobssplit.domain.calculator

import com.lobslab.lobssplit.domain.model.FiscalReceipt
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

data class CategoryConsumptionSummary(
    val category: String,
    val totalCents: Long,
    val receiptCount: Int,
    val itemCount: Int,
    val sharePercent: Int
)

enum class RankTrend {
    UP,
    DOWN,
    SAME,
    NEW
}

data class RankedItemInsight(
    val canonicalName: String,
    val displayName: String,
    val rank: Int,
    val previousRank: Int?,
    val rankDelta: Int,
    val trend: RankTrend,
    val purchaseCount: Int,
    val totalCents: Long,
    val lastPurchasedDate: LocalDate,
    val averageIntervalDays: Int?
)

data class ShoppingListSuggestion(
    val itemName: String,
    val averageIntervalDays: Int,
    val daysSinceLastPurchase: Int,
    val estimatedPriceCents: Long,
    val urgencyLabel: String
)

/**
 * Motor determinístico de hábitos de consumo alimentado exclusivamente por notas fiscais
 * (sem duplicar lançamentos financeiros e usando centavos inteiros Long).
 */
object ConsumptionInsightsCalculator {

    private data class ItemStats(
        val canonicalKey: String,
        val displayName: String,
        val purchaseCount: Int,
        val totalCents: Long,
        val lastDate: LocalDate
    )

    fun summarizeByCategory(
        receipts: List<FiscalReceipt>,
        customCategories: List<String>,
        month: YearMonth
    ): List<CategoryConsumptionSummary> {
        val monthReceipts = receipts.filter { YearMonth.from(it.issueDate) == month }
        val normalizedCustom = customCategories.associateBy { it.trim().lowercase() }

        val buckets = linkedMapOf<String, MutableList<FiscalReceipt>>()
        customCategories.forEach { cat ->
            val clean = cat.trim()
            if (clean.isNotEmpty()) {
                buckets.putIfAbsent(clean, mutableListOf())
            }
        }

        for (receipt in monthReceipts) {
            val matchedCategory = receipt.tags
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() && normalizedCustom.containsKey(it.lowercase()) }
                ?.let { normalizedCustom[it.lowercase()] }
                ?: receipt.tags.firstOrNull { it.isNotBlank() }?.trim()
                ?: "Outros"

            buckets.getOrPut(matchedCategory) { mutableListOf() }.add(receipt)
        }

        val totalMonthCents = monthReceipts.sumOf { it.totalCents }

        return buckets.entries.map { (category, list) ->
            val sumCents = list.sumOf { it.totalCents }
            val itemsCount = list.sumOf { it.items.size }
            val share = if (totalMonthCents > 0L) {
                ((sumCents * 100.0) / totalMonthCents.toDouble()).roundToInt().coerceIn(0, 100)
            } else {
                0
            }
            CategoryConsumptionSummary(
                category = category,
                totalCents = sumCents,
                receiptCount = list.size,
                itemCount = itemsCount,
                sharePercent = share
            )
        }.sortedWith(
            compareByDescending<CategoryConsumptionSummary> { it.totalCents }
                .thenByDescending { it.receiptCount }
                .thenBy { it.category.lowercase() }
        )
    }

    fun buildMonthlyItemRanking(
        receipts: List<FiscalReceipt>,
        month: YearMonth,
        byValue: Boolean = false
    ): List<RankedItemInsight> {
        val currentStats = aggregateItems(
            receipts.filter { YearMonth.from(it.issueDate) == month },
            byValue = byValue
        )
        val previousStats = aggregateItems(
            receipts.filter { YearMonth.from(it.issueDate) == month.minusMonths(1) },
            byValue = byValue
        )
        return buildRankedInsights(currentStats, previousStats, receipts)
    }

    fun buildYearlyItemRanking(
        receipts: List<FiscalReceipt>,
        year: Int,
        byValue: Boolean = false
    ): List<RankedItemInsight> {
        val currentStats = aggregateItems(
            receipts.filter { it.issueDate.year == year },
            byValue = byValue
        )
        val previousStats = aggregateItems(
            receipts.filter { it.issueDate.year == year - 1 },
            byValue = byValue
        )
        return buildRankedInsights(currentStats, previousStats, receipts)
    }

    fun buildShoppingSuggestions(
        receipts: List<FiscalReceipt>,
        today: LocalDate = LocalDate.now()
    ): List<ShoppingListSuggestion> {
        val datesByItem = linkedMapOf<String, MutableList<Pair<LocalDate, Long>>>()
        val displayByItem = linkedMapOf<String, String>()

        for (receipt in receipts.sortedBy { it.issueDate }) {
            for (item in receipt.items) {
                val key = normalizeItemKey(item.name)
                if (key.isEmpty()) continue
                displayByItem[key] = item.name.trim()
                datesByItem.getOrPut(key) { mutableListOf() }.add(receipt.issueDate to item.totalCents)
            }
        }

        val suggestions = mutableListOf<ShoppingListSuggestion>()
        for ((key, entries) in datesByItem) {
            val distinctDates = entries.map { it.first }.distinct().sorted()
            if (distinctDates.size < 2) continue

            val intervals = distinctDates.zipWithNext { a, b ->
                ChronoUnit.DAYS.between(a, b).toInt().coerceAtLeast(1)
            }
            val avgInterval = intervals.average().roundToInt().coerceAtLeast(1)
            val lastDate = distinctDates.last()
            val daysSince = ChronoUnit.DAYS.between(lastDate, today).toInt().coerceAtLeast(0)
            val threshold = (avgInterval * 0.75).roundToInt().coerceAtLeast(1)

            if (daysSince >= threshold) {
                val estimatedCents = entries.lastOrNull { it.second > 0L }?.second ?: 0L
                val urgency = when {
                    daysSince >= avgInterval -> "Provavelmente acabando"
                    else -> "Reposição em breve"
                }
                suggestions.add(
                    ShoppingListSuggestion(
                        itemName = displayByItem[key] ?: key,
                        averageIntervalDays = avgInterval,
                        daysSinceLastPurchase = daysSince,
                        estimatedPriceCents = estimatedCents,
                        urgencyLabel = urgency
                    )
                )
            }
        }

        return suggestions.sortedWith(
            compareByDescending<ShoppingListSuggestion> { it.daysSinceLastPurchase.toDouble() / it.averageIntervalDays.toDouble() }
                .thenByDescending { it.daysSinceLastPurchase }
        )
    }

    private fun buildRankedInsights(
        current: List<ItemStats>,
        previous: List<ItemStats>,
        allReceipts: List<FiscalReceipt>
    ): List<RankedItemInsight> {
        val previousRankMap = previous.mapIndexed { idx, stat -> stat.canonicalKey to (idx + 1) }.toMap()
        val avgIntervals = computeAverageIntervals(allReceipts)

        return current.mapIndexed { idx, stat ->
            val rank = idx + 1
            val prevRank = previousRankMap[stat.canonicalKey]
            val delta = if (prevRank != null) prevRank - rank else 0
            val trend = when {
                prevRank == null -> RankTrend.NEW
                delta > 0 -> RankTrend.UP
                delta < 0 -> RankTrend.DOWN
                else -> RankTrend.SAME
            }
            RankedItemInsight(
                canonicalName = stat.canonicalKey,
                displayName = stat.displayName,
                rank = rank,
                previousRank = prevRank,
                rankDelta = delta,
                trend = trend,
                purchaseCount = stat.purchaseCount,
                totalCents = stat.totalCents,
                lastPurchasedDate = stat.lastDate,
                averageIntervalDays = avgIntervals[stat.canonicalKey]
            )
        }
    }

    private fun aggregateItems(
        receipts: List<FiscalReceipt>,
        byValue: Boolean
    ): List<ItemStats> {
        val grouped = linkedMapOf<String, MutableList<Pair<LocalDate, Pair<String, Long>>>>()
        for (receipt in receipts) {
            for (item in receipt.items) {
                val key = normalizeItemKey(item.name)
                if (key.isEmpty()) continue
                grouped.getOrPut(key) { mutableListOf() }
                    .add(receipt.issueDate to (item.name.trim() to item.totalCents))
            }
        }

        val stats = grouped.entries.map { (key, list) ->
            val latest = list.maxBy { it.first }
            ItemStats(
                canonicalKey = key,
                displayName = latest.second.first,
                purchaseCount = list.size,
                totalCents = list.sumOf { it.second.second },
                lastDate = latest.first
            )
        }

        return if (byValue) {
            stats.sortedWith(
                compareByDescending<ItemStats> { it.totalCents }
                    .thenByDescending { it.purchaseCount }
                    .thenBy { it.displayName.lowercase() }
            )
        } else {
            stats.sortedWith(
                compareByDescending<ItemStats> { it.purchaseCount }
                    .thenByDescending { it.totalCents }
                    .thenBy { it.displayName.lowercase() }
            )
        }
    }

    private fun computeAverageIntervals(receipts: List<FiscalReceipt>): Map<String, Int> {
        val datesByKey = linkedMapOf<String, MutableList<LocalDate>>()
        for (receipt in receipts) {
            for (item in receipt.items) {
                val key = normalizeItemKey(item.name)
                if (key.isNotEmpty()) {
                    datesByKey.getOrPut(key) { mutableListOf() }.add(receipt.issueDate)
                }
            }
        }
        return datesByKey.mapNotNull { (key, dates) ->
            val distinct = dates.distinct().sorted()
            if (distinct.size < 2) return@mapNotNull null
            val avg = distinct.zipWithNext { a, b ->
                ChronoUnit.DAYS.between(a, b).toInt().coerceAtLeast(1)
            }.average().roundToInt().coerceAtLeast(1)
            key to avg
        }.toMap()
    }

    private fun normalizeItemKey(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), " ")
}
