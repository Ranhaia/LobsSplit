package com.lobslab.lobssplit.domain.ai

import com.lobslab.lobssplit.domain.model.ReceiptLineItem
import com.lobslab.lobssplit.domain.model.ReceiptSourceType
import com.lobslab.lobssplit.domain.parser.ParsedReceiptDraft
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class AiReceiptEnrichment(
    val normalizedMerchantName: String? = null,
    val merchantCnpj: String? = null,
    val issueDate: LocalDate? = null,
    val totalCents: Long? = null,
    val normalizedItems: List<ReceiptLineItem> = emptyList(),
    val suggestedTags: List<String> = emptyList(),
    val consumptionSummary: String? = null,
    val matchedTransactionId: String? = null,
    val modelUsed: String = ""
)

object ReceiptAiResponseParser {

    private val brDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    fun parseEnrichmentJson(
        rawJson: String,
        modelUsed: String = ""
    ): AiReceiptEnrichment {
        val cleaned = extractJsonObject(rawJson)
        val obj = JSONObject(cleaned)

        val merchant = obj.optCleanString("merchantName", maxLen = 120)
        val cnpj = obj.optCleanString("merchantCnpj", maxLen = 20)
        val issueDate = obj.optCleanString("issueDate", maxLen = 20)?.let(::parseFlexibleDate)

        val totalCentsRaw = if (obj.has("totalCents") && !obj.isNull("totalCents")) {
            obj.optLong("totalCents", -1L)
        } else {
            -1L
        }
        val totalCents = totalCentsRaw.takeIf { it > 0L }

        val itemsList = mutableListOf<ReceiptLineItem>()
        val itemsArray = obj.optJSONArray("items")
        if (itemsArray != null) {
            val count = itemsArray.length().coerceAtMost(80)
            for (i in 0 until count) {
                val itemObj = itemsArray.optJSONObject(i) ?: continue
                val name = itemObj.optCleanString("name", maxLen = 120) ?: continue
                val quantityText = itemObj.optCleanString("quantityText", maxLen = 32) ?: "1x"
                val itemTotalCents = itemObj.optLong("totalCents", 0L).coerceAtLeast(0L)
                itemsList.add(
                    ReceiptLineItem(
                        name = name,
                        quantityText = quantityText,
                        totalCents = itemTotalCents
                    )
                )
            }
        }

        val tagsList = mutableListOf<String>()
        val seenTags = hashSetOf<String>()
        val tagsArray = obj.optJSONArray("suggestedTags")
        if (tagsArray != null) {
            for (i in 0 until tagsArray.length()) {
                val tag = tagsArray.optString(i, "")
                    .trim()
                    .takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                    ?.take(32)
                    ?: continue
                val key = tag.lowercase()
                if (seenTags.add(key)) {
                    tagsList.add(tag)
                    if (tagsList.size >= 5) break
                }
            }
        }

        val summary = obj.optCleanString("consumptionSummary", maxLen = 180)
        val matchedTxId = obj.optCleanString("matchedTransactionId", maxLen = 128)

        return AiReceiptEnrichment(
            normalizedMerchantName = merchant,
            merchantCnpj = cnpj,
            issueDate = issueDate,
            totalCents = totalCents,
            normalizedItems = itemsList,
            suggestedTags = tagsList,
            consumptionSummary = summary,
            matchedTransactionId = matchedTxId,
            modelUsed = modelUsed
        )
    }

    /**
     * Funde enriquecimento da IA no rascunho atual sem nunca sobrescrever totais ou
     * centavos já verificados via QR Code / portal da SEFAZ.
     */
    fun mergeEnrichmentIntoDraft(
        draft: ParsedReceiptDraft,
        ai: AiReceiptEnrichment
    ): ParsedReceiptDraft {
        val verifiedTotalCents = if (draft.totalCents != null && draft.totalCents > 0L) {
            draft.totalCents
        } else {
            ai.totalCents
        }
        val safeCnpj = draft.merchantCnpj?.takeIf { it.isNotBlank() } ?: ai.merchantCnpj
        val safeDate = draft.issueDate ?: ai.issueDate
        val safeMerchant = ai.normalizedMerchantName?.takeIf { it.isNotBlank() } ?: draft.merchantName

        val mergedItems = when {
            draft.items.isNotEmpty() && ai.normalizedItems.size == draft.items.size -> {
                draft.items.zip(ai.normalizedItems).map { (orig, aiItem) ->
                    orig.copy(
                        name = aiItem.name.takeIf { it.isNotBlank() } ?: orig.name,
                        quantityText = orig.quantityText.ifBlank { aiItem.quantityText }
                    )
                }
            }
            draft.items.isEmpty() && ai.normalizedItems.isNotEmpty() -> ai.normalizedItems
            else -> draft.items
        }

        val mergedTags = (draft.suggestedTags + ai.suggestedTags)
            .map { it.trim().take(32) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(5)

        val extractedUsefulData = !safeMerchant.isNullOrBlank() ||
            mergedItems.isNotEmpty() ||
            (verifiedTotalCents ?: 0L) > 0L

        val safeNote = if (
            mergedItems.isNotEmpty() ||
            (draft.sourceType == ReceiptSourceType.MANUAL_LINK && extractedUsefulData)
        ) {
            null
        } else {
            draft.enrichmentNote
        }

        return draft.copy(
            merchantName = safeMerchant,
            merchantCnpj = safeCnpj,
            issueDate = safeDate,
            totalCents = verifiedTotalCents,
            items = mergedItems,
            enrichmentNote = safeNote,
            suggestedTags = mergedTags,
            aiSummary = ai.consumptionSummary ?: draft.aiSummary,
            aiMatchedTransactionId = ai.matchedTransactionId ?: draft.aiMatchedTransactionId,
            aiEnriched = true
        )
    }

    private fun extractJsonObject(raw: String): String {
        val withoutFence = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = withoutFence.indexOf('{')
        val end = withoutFence.lastIndexOf('}')
        return if (start in 0 until end) {
            withoutFence.substring(start, end + 1)
        } else {
            withoutFence
        }
    }

    private fun parseFlexibleDate(value: String): LocalDate? {
        return runCatching { LocalDate.parse(value.take(10)) }.getOrNull()
            ?: runCatching { LocalDate.parse(value.take(10), brDateFormatter) }.getOrNull()
    }

    private fun JSONObject.optCleanString(key: String, maxLen: Int): String? {
        if (!has(key) || isNull(key)) return null
        val text = optString(key, "").trim()
        if (text.isEmpty() || text.equals("null", ignoreCase = true)) return null
        return text.take(maxLen)
    }
}
