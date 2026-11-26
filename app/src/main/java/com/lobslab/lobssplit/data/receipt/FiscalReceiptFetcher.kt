package com.lobslab.lobssplit.data.receipt

import com.lobslab.lobssplit.domain.parser.FiscalReceiptParser
import com.lobslab.lobssplit.domain.parser.ParsedReceiptDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FiscalReceiptFetcher @Inject constructor() {

    suspend fun fetchAndParse(rawQrContent: String): ParsedReceiptDraft {
        val baseDraft = FiscalReceiptParser.parseQrCode(rawQrContent)
        val rawUrl = baseDraft.consultationUrl ?: return baseDraft
        val secureUrl = if (rawUrl.startsWith("http://", ignoreCase = true)) {
            "https://" + rawUrl.substring(7)
        } else {
            rawUrl
        }

        if (!secureUrl.startsWith("https://", ignoreCase = true)) {
            return baseDraft
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(secureUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Android) LobsSplit/1.0")
                    setRequestProperty("Accept", "text/html,application/xhtml+xml")
                }
                try {
                    val code = connection.responseCode
                    if (code !in 200..299) {
                        return@withContext baseDraft.copy(
                            enrichmentNote = "Portal da SEFAZ respondeu HTTP $code; revise e preencha os dados manualmente."
                        )
                    }
                    val html = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    FiscalReceiptParser.parseSefazHtml(html, baseDraft)
                } finally {
                    connection.disconnect()
                }
            }.getOrElse {
                baseDraft.copy(
                    enrichmentNote = "Sem acesso ao portal da SEFAZ no momento; revise ou preencha os dados manualmente."
                )
            }
        }
    }
}
