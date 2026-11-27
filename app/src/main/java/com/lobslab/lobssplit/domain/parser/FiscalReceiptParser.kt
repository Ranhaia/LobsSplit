package com.lobslab.lobssplit.domain.parser

import com.lobslab.lobssplit.core.util.CurrencyFormatter
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.domain.model.ReceiptLineItem
import com.lobslab.lobssplit.domain.model.ReceiptSourceType
import com.lobslab.lobssplit.domain.model.Transaction
import org.jsoup.Jsoup
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs

data class ParsedReceiptDraft(
    val accessKey: String? = null,
    val sourceType: ReceiptSourceType = ReceiptSourceType.NFCE,
    val rawQrContent: String = "",
    val consultationUrl: String? = null,
    val merchantName: String? = null,
    val merchantCnpj: String? = null,
    val issueDate: LocalDate? = null,
    val totalCents: Long? = null,
    val items: List<ReceiptLineItem> = emptyList(),
    val enrichmentNote: String? = null,
    val suggestedTags: List<String> = emptyList(),
    val aiSummary: String? = null,
    val aiMatchedTransactionId: String? = null,
    val aiEnriched: Boolean = false
)

object FiscalReceiptParser {

    private val accessKeyRegex = Regex("\\b(\\d{44})\\b")
    private val cnpjRegex = Regex("(\\d{2}\\.\\d{3}\\.\\d{3}/\\d{4}-\\d{2})")
    private val cnpjDigitsRegex = Regex("CNPJ[:\\s]*([0-9./-]{14,18})", RegexOption.IGNORE_CASE)
    private val ptBrDateRegex = Regex("\\b(\\d{2}/\\d{2}/\\d{4})\\b")
    private val basicDateFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val brDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    private val captchaMarkers = listOf(
        "g-recaptcha",
        "h-captcha",
        "cf-turnstile",
        "recaptcha/api.js",
        "não sou um robô",
        "nao sou um robo",
        "digite os caracteres",
        "digite o texto da imagem",
        "imagemcaptcha"
    )

    private val wafBlockMarkers = listOf(
        "bloqueia acessos provenientes desses endereços ip",
        "bloqueia acessos",
        "catálogos internacionais",
        "catalogos internacionais",
        "the requested url was rejected",
        "número de id é:"
    )

    fun parseQrCode(raw: String): ParsedReceiptDraft {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return ParsedReceiptDraft(
                sourceType = ReceiptSourceType.MANUAL_LINK,
                rawQrContent = "",
                enrichmentNote = "Informe ou leia o QR Code de uma nota fiscal."
            )
        }

        val normalizedSat = trimmed.removePrefix("CFe").removePrefix("cfe")
        val satParts = normalizedSat.split("|")
        val hasHttpScheme = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        val looksLikeSchemelessUrl = !hasHttpScheme &&
            (trimmed.startsWith("www.", ignoreCase = true) || trimmed.contains(".gov.br/", ignoreCase = true))
        val isHttpUrl = hasHttpScheme || looksLikeSchemelessUrl

        if (!isHttpUrl && satParts.size >= 3 && satParts[0].matches(Regex("\\d{44}"))) {
            val accessKey = satParts[0]
            val issueDate = parseSatTimestampDate(satParts.getOrNull(1))
                ?: extractDateFallbackFromKey(accessKey)
            val totalCents = satParts.getOrNull(2)?.let(CurrencyFormatter::parseBrlInputToCents)
            return ParsedReceiptDraft(
                accessKey = accessKey,
                sourceType = ReceiptSourceType.SAT,
                rawQrContent = trimmed.take(1000),
                consultationUrl = null,
                merchantName = null,
                merchantCnpj = extractFormattedCnpjFromKey(accessKey),
                issueDate = issueDate,
                totalCents = totalCents,
                items = emptyList(),
                enrichmentNote = if (totalCents != null) {
                    "Cupom SAT lido direto do QR Code. Informe o nome do estabelecimento se desejar."
                } else {
                    "Chave SAT identificada; revise o valor e o estabelecimento."
                }
            )
        }

        val accessKey = extractAccessKeyFromText(trimmed)
        val cnpj = accessKey?.let(::extractFormattedCnpjFromKey)
        val consultationUrl = when {
            hasHttpScheme -> trimmed
            looksLikeSchemelessUrl -> "https://$trimmed"
            else -> null
        }
        val urlTotalCents = extractUrlTotalCents(trimmed)
        val issueDate = extractUrlDate(trimmed) ?: accessKey?.let(::extractDateFallbackFromKey)

        return ParsedReceiptDraft(
            accessKey = accessKey,
            sourceType = if (consultationUrl != null) ReceiptSourceType.NFCE else ReceiptSourceType.MANUAL_LINK,
            rawQrContent = trimmed.take(1000),
            consultationUrl = consultationUrl,
            merchantName = null,
            merchantCnpj = cnpj,
            issueDate = issueDate,
            totalCents = urlTotalCents,
            items = emptyList()
        )
    }

    fun parseSefazHtml(html: String, baseDraft: ParsedReceiptDraft): ParsedReceiptDraft {
        if (html.isBlank()) {
            return baseDraft.copy(
                enrichmentNote = "Não foi possível obter o detalhamento online; complete manualmente."
            )
        }

        val lowerHtml = html.lowercase()
        if (captchaMarkers.any { lowerHtml.contains(it) }) {
            return baseDraft.copy(
                enrichmentNote = "Portal da SEFAZ pediu verificação humana; abra no navegador ou preencha os dados manualmente."
            )
        }
        if (wafBlockMarkers.any { lowerHtml.contains(it) }) {
            return baseDraft.copy(
                enrichmentNote = "A SEFAZ bloqueou o acesso desta rede/IP (comum no Wi-Fi residencial com a SEFAZ-RJ). Tente usar 4G/5G, abrir no navegador ou tirar foto do cupom."
            )
        }

        val doc = Jsoup.parse(html)

        val merchantName = listOfNotNull(
            doc.selectFirst(".txtTopo")?.text(),
            doc.selectFirst("[id$=u20]")?.text(),
            doc.selectFirst("div.txtCenter .txtTopo")?.text(),
            doc.selectFirst(".NFCo_Estab")?.text(),
            doc.selectFirst("[id$=lblRazaoSocial]")?.text(),
            doc.selectFirst(".razaoSocial")?.text(),
            doc.selectFirst("table thead th h4")?.text(),
            doc.selectFirst("h4.text-center b")?.text(),
            doc.selectFirst("h4.text-center")?.text()
        )
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .firstOrNull { candidate ->
                candidate.isNotEmpty() &&
                    !candidate.startsWith("CNPJ", ignoreCase = true) &&
                    !candidate.startsWith("DANFE", ignoreCase = true) &&
                    !candidate.startsWith("DOCUMENTO AUXILIAR", ignoreCase = true) &&
                    !candidate.startsWith("CONSULTA", ignoreCase = true)
            }
            ?.take(120)
            ?: baseDraft.merchantName

        val fullText = doc.body()?.text().orEmpty()
        val parsedCnpj = cnpjRegex.find(fullText)?.groupValues?.get(1)
            ?: cnpjDigitsRegex.find(fullText)?.groupValues?.get(1)?.let { formatCnpjDigits(it) }
            ?: baseDraft.merchantCnpj

        val resolvedMerchantName = merchantName
            ?: extractMerchantFromBodyText(fullText)
            ?: baseDraft.merchantName

        val emissionText = doc.select("[id$=infos], .ui-collapsible-content, ul[data-role=listview], #collapse4, .panel-body")
            .text()
            .ifBlank { fullText }
        val emissionIdx = emissionText.indexOf("Emiss", ignoreCase = true)
        val dateSearchWindow = if (emissionIdx >= 0) {
            emissionText.substring(emissionIdx, (emissionIdx + 120).coerceAtMost(emissionText.length))
        } else {
            emissionText
        }
        val parsedDate = ptBrDateRegex.find(dateSearchWindow)?.groupValues?.get(1)?.let { dateStr ->
            runCatching { LocalDate.parse(dateStr, brDateFormatter) }.getOrNull()
        } ?: baseDraft.issueDate

        val rawTotalText = listOfNotNull(
            doc.selectFirst("span.totalNumb.txtMax")?.text(),
            doc.selectFirst("[id$=linhaTotal] .totalNumb")?.text(),
            doc.selectFirst("[id$=totalNota] .totalNumb")?.text(),
            doc.selectFirst("[id$=lblValorTotal]")?.text()
        ).firstOrNull { it.isNotBlank() }

        val parsedTotalCents = rawTotalText?.let(CurrencyFormatter::parseBrlInputToCents)
            ?: extractTotalFromBodyText(fullText)
            ?: baseDraft.totalCents

        val items = mutableListOf<ReceiptLineItem>()
        for (row in doc.select("[id$=tabResult] tr, table.table tr, [id$=myTable] tr, [id$=tbItens] tr")) {
            if (items.size >= 80) break
            val titleEl = row.selectFirst(".txtTit, .txtTit2, .txtTitProd") ?: continue
            val name = titleEl.text().replace(Regex("\\s+"), " ").trim().take(120)
            if (name.isEmpty()) continue

            val qtyText = row.selectFirst(".Rqtd")
                ?.text()
                ?.replace(Regex("Qtde\\.?\\s*:?", RegexOption.IGNORE_CASE), "")
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.take(32)
                ?.ifEmpty { "1" }
                ?: "1"

            val rawPrice = row.selectFirst("span.valor, .RvlTotal .valor, .valor")
                ?.text()
                ?.trim()
            val itemTotalCents = rawPrice?.let(CurrencyFormatter::parseBrlInputToCents) ?: 0L

            items.add(
                ReceiptLineItem(
                    name = name,
                    quantityText = qtyText,
                    totalCents = itemTotalCents
                )
            )
        }

        // Fallback estrutural para portais sem classes .txtTit (ex: SEFAZ-MG #myTable / Bootstrap table)
        if (items.isEmpty()) {
            val brlMoneyRegex = Regex("(?:R\\$\\s*)?(\\d{1,6}(?:\\.\\d{3})*,\\d{2})")
            for (row in doc.select("#myTable tr, table.table tbody tr, table#tbItens tr")) {
                if (items.size >= 80) break
                val cells = row.select("td")
                if (cells.size < 3) continue

                val rawName = (cells[0].selectFirst("h7, strong, b")?.text() ?: cells[0].text())
                    .replace(Regex("\\s+"), " ")
                    .trim()
                if (rawName.isEmpty() ||
                    rawName.startsWith("Descri", ignoreCase = true) ||
                    rawName.startsWith("Produto", ignoreCase = true) ||
                    rawName.startsWith("Código", ignoreCase = true) ||
                    rawName.startsWith("Codigo", ignoreCase = true)
                ) {
                    continue
                }

                val qtyCellText = cells.drop(1).dropLast(1)
                    .map { it.text().replace(Regex("\\s+"), " ").trim() }
                    .firstOrNull { it.contains("Qtde", ignoreCase = true) || it.matches(Regex("[0-9.,]+\\s*[A-Za-z]{0,4}")) }
                    ?.replace(Regex("Qtde\\.?\\s*(?:total\\s*de\\s*itens)?\\s*:?", RegexOption.IGNORE_CASE), "")
                    ?.trim()
                    ?.take(32)
                    ?.ifEmpty { "1" }
                    ?: "1"

                val priceMatch = cells.asReversed()
                    .firstNotNullOfOrNull { cell -> brlMoneyRegex.find(cell.text()) }
                val itemTotalCents = priceMatch?.groupValues?.get(1)
                    ?.let(CurrencyFormatter::parseBrlInputToCents)
                    ?: continue

                items.add(
                    ReceiptLineItem(
                        name = rawName.take(120),
                        quantityText = qtyCellText,
                        totalCents = itemTotalCents
                    )
                )
            }
        }

        // Fallback textual para DANFE NFC-e (XSLT 2.07 / SEFAZ-RJ) caso as classes CSS variem
        if (items.isEmpty()) {
            items.addAll(extractItemsFromDanfeText(fullText))
        }

        val itemsSum = items.sumOf { it.totalCents }
        val effectiveTotalCents = parsedTotalCents?.takeIf { it > 0L }
            ?: itemsSum.takeIf { it > 0L }

        val note = when {
            items.isEmpty() && resolvedMerchantName == null -> {
                val snippet = fullText
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .take(100)
                if (snippet.isBlank()) {
                    "Portal da SEFAZ retornou página em branco; abra no navegador ou tire foto do cupom."
                } else {
                    "Portal da SEFAZ não retornou os itens neste formato (retorno: \"$snippet\")."
                }
            }
            items.isEmpty() ->
                "Dados básicos lidos; itens detalhados indisponíveis neste portal."
            else -> null
        }

        return baseDraft.copy(
            merchantName = resolvedMerchantName,
            merchantCnpj = parsedCnpj,
            issueDate = parsedDate,
            totalCents = effectiveTotalCents,
            items = items,
            enrichmentNote = note
        )
    }

    fun findMatchingTransactions(
        draft: ParsedReceiptDraft,
        transactions: List<Transaction>
    ): List<Transaction> {
        val targetTotal = draft.totalCents ?: return emptyList()
        if (targetTotal <= 0L) return emptyList()

        val tolerance = maxOf(100L, (targetTotal * 2L) / 100L)
        val issueDate = draft.issueDate
        val cutoffRecent = LocalDate.now().minusDays(30)

        return transactions
            .filter { tx ->
                if (tx.direction != MoneyDirection.EXPENSE) return@filter false
                val amountDiff = abs(tx.amountCents - targetTotal)
                if (amountDiff > tolerance) return@filter false
                if (issueDate != null) {
                    abs(ChronoUnit.DAYS.between(issueDate, tx.date)) <= 3L
                } else {
                    !tx.date.isBefore(cutoffRecent)
                }
            }
            .sortedWith(
                compareBy<Transaction> { abs(it.amountCents - targetTotal) }
                    .thenBy { tx ->
                        if (issueDate != null) abs(ChronoUnit.DAYS.between(issueDate, tx.date)) else 0L
                    }
                    .thenByDescending { it.date }
            )
    }

    private fun extractAccessKeyFromText(text: String): String? {
        val queryParamMatch = Regex("[?&](?:chNFe|p)=([0-9]{44})").find(text)
        if (queryParamMatch != null) return queryParamMatch.groupValues[1]
        return accessKeyRegex.find(text)?.groupValues?.get(1)
    }

    private fun extractUrlTotalCents(url: String): Long? {
        val vnfMatch = Regex("[?&]vNF=([0-9.,]+)", RegexOption.IGNORE_CASE).find(url)
        if (vnfMatch != null) {
            return CurrencyFormatter.parseBrlInputToCents(vnfMatch.groupValues[1])
        }
        val pipeMatch = Regex("[?&]p=([^&]+)", RegexOption.IGNORE_CASE).find(url)
        if (pipeMatch != null) {
            val decoded = pipeMatch.groupValues[1].replace("%7C", "|", ignoreCase = true)
            val parts = decoded.split("|")
            if (parts.size >= 6) {
                val candidate = parts[4]
                if (candidate.contains(".") || candidate.contains(",")) {
                    return CurrencyFormatter.parseBrlInputToCents(candidate)
                }
            }
        }
        return null
    }

    private fun extractUrlDate(url: String): LocalDate? {
        val dhEmiMatch = Regex("dhEmi=([0-9]{4})-([0-9]{2})-([0-9]{2})", RegexOption.IGNORE_CASE).find(url)
        if (dhEmiMatch != null) {
            val dateStr = "${dhEmiMatch.groupValues[1]}-${dhEmiMatch.groupValues[2]}-${dhEmiMatch.groupValues[3]}"
            return runCatching { LocalDate.parse(dateStr) }.getOrNull()
        }
        return null
    }

    private fun parseSatTimestampDate(raw: String?): LocalDate? {
        val digits = raw?.filter(Char::isDigit).orEmpty()
        if (digits.length < 8) return null
        return runCatching {
            LocalDate.parse(digits.substring(0, 8), basicDateFormatter)
        }.getOrNull()
    }

    private fun extractDateFallbackFromKey(accessKey: String): LocalDate? {
        if (accessKey.length != 44) return null
        val yy = accessKey.substring(2, 4).toIntOrNull() ?: return null
        val mm = accessKey.substring(4, 6).toIntOrNull() ?: return null
        if (mm !in 1..12) return null
        val ym = YearMonth.of(2000 + yy, mm)
        val today = LocalDate.now()
        return if (YearMonth.from(today) == ym) today else ym.atDay(1)
    }

    private fun extractFormattedCnpjFromKey(accessKey: String): String? {
        if (accessKey.length != 44) return null
        return formatCnpjDigits(accessKey.substring(6, 20))
    }

    private fun formatCnpjDigits(raw: String): String? {
        val digits = raw.filter(Char::isDigit)
        if (digits.length != 14) return null
        return "${digits.substring(0, 2)}.${digits.substring(2, 5)}.${digits.substring(5, 8)}/" +
            "${digits.substring(8, 12)}-${digits.substring(12, 14)}"
    }

    private fun extractTotalFromBodyText(text: String): Long? {
        val paidMatch = Regex(
            "(?:Valor a pagar|Valor pago)\\s*(?:R\\$)?\\s*:?\\s*(?:R\\$)?\\s*([\\d.,]+)",
            RegexOption.IGNORE_CASE
        ).findAll(text).lastOrNull()
        if (paidMatch != null) {
            CurrencyFormatter.parseBrlInputToCents(paidMatch.groupValues[1])?.let { return it }
        }
        val totalMatch = Regex(
            "Valor total\\s*(?:R\\$)?\\s*:?\\s*(?:R\\$)?\\s*([\\d.,]+)",
            RegexOption.IGNORE_CASE
        ).findAll(text).lastOrNull() ?: return null
        return CurrencyFormatter.parseBrlInputToCents(totalMatch.groupValues[1])
    }

    private fun extractMerchantFromBodyText(text: String): String? {
        val cnpjIdx = text.indexOf("CNPJ", ignoreCase = true)
        if (cnpjIdx <= 0) return null
        val beforeCnpj = text.substring(0, cnpjIdx).trim()
        val headerMatch = Regex("CONSUMIDOR\\s+ELETR[ÔO]NICA", RegexOption.IGNORE_CASE)
            .findAll(beforeCnpj)
            .lastOrNull()
        val afterDanfeHeader = if (headerMatch != null) {
            beforeCnpj.substring(headerMatch.range.last + 1)
        } else {
            beforeCnpj
        }
            .replace(Regex("\\s+"), " ")
            .trim()
        if (afterDanfeHeader.length !in 3..120) return null
        if (afterDanfeHeader.startsWith("NFC", ignoreCase = true)) return null
        return afterDanfeHeader
    }

    private fun extractItemsFromDanfeText(text: String): List<ReceiptLineItem> {
        val itemRegex = Regex(
            "([A-Za-zÀ-ÿ0-9][A-Za-zÀ-ÿ0-9\\s./%+\\-]{1,100}?)\\s*\\(C[óo]digo:\\s*[^)]+\\)\\s*Qtde\\.?\\s*:?\\s*([0-9.,]+).*?Vl\\.\\s*Total\\s*([0-9.,]+)",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val results = mutableListOf<ReceiptLineItem>()
        for (match in itemRegex.findAll(text)) {
            if (results.size >= 80) break
            val rawName = match.groupValues[1]
                .substringAfterLast("Filtrar itens...", match.groupValues[1])
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(120)
            val qty = match.groupValues[2].trim().ifEmpty { "1" }.take(32)
            val cents = CurrencyFormatter.parseBrlInputToCents(match.groupValues[3]) ?: continue
            if (rawName.isNotEmpty()) {
                results.add(ReceiptLineItem(name = rawName, quantityText = qty, totalCents = cents))
            }
        }
        return results
    }
}
