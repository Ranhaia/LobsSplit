package com.lobslab.lobssplit.data.receipt

import com.lobslab.lobssplit.domain.parser.FiscalReceiptParser
import com.lobslab.lobssplit.domain.parser.ParsedReceiptDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FiscalReceiptFetcher @Inject constructor(
    private val webViewLoader: SefazWebViewLoader
) {

    suspend fun fetchAndParse(rawQrContent: String): ParsedReceiptDraft {
        val baseDraft = FiscalReceiptParser.parseQrCode(rawQrContent)
        val rawUrl = baseDraft.consultationUrl ?: return baseDraft
        val httpTargetUrl = sanitizeConsultationUrl(rawUrl)
        val browserTargetUrl = normalizeHttpsOnly(rawUrl)

        if (!httpTargetUrl.startsWith("https://", ignoreCase = true)) {
            return baseDraft
        }

        // 1) Tentativa rápida via HTTP direto com suporte a cookies de sessão,
        //    redirects manuais (inclusive http <-> https), charset e iframe/meta-refresh.
        val httpResult = fetchHtmlViaHttp(httpTargetUrl)
        val httpDraft = when (httpResult) {
            is HttpFetchResult.Success -> {
                val parsed = FiscalReceiptParser.parseSefazHtml(httpResult.html, baseDraft)
                if (hasUsefulData(parsed) || isCaptchaBlocked(parsed)) {
                    return parsed
                }
                parsed
            }
            is HttpFetchResult.HttpError -> baseDraft.copy(
                enrichmentNote = "Portal da SEFAZ respondeu HTTP ${httpResult.code}; revise e preencha os dados manualmente."
            )
            is HttpFetchResult.NetworkError -> baseDraft.copy(
                enrichmentNote = "Sem acesso direto ao portal da SEFAZ (${httpResult.error.javaClass.simpleName}); revise ou preencha manualmente."
            )
        }

        // 2) Fallback via WebView offscreen (Chromium) usando a URL original em HTTPS
        //    (como o navegador nativo faz) para portais com JS, JSF/Seam ou WAF F5 BIG-IP.
        val webResult = runCatching { webViewLoader.loadRenderedHtml(browserTargetUrl) }.getOrNull()
        val renderedHtml = webResult?.html
        if (!renderedHtml.isNullOrBlank()) {
            val webDraft = FiscalReceiptParser.parseSefazHtml(renderedHtml, baseDraft)
            if (hasUsefulData(webDraft) || isCaptchaBlocked(webDraft)) {
                return webDraft
            }
            return webDraft
        }

        if (!webResult?.errorDescription.isNullOrBlank() && httpResult is HttpFetchResult.NetworkError) {
            return baseDraft.copy(
                enrichmentNote = "Não foi possível carregar o portal da SEFAZ (${webResult.errorDescription}). Abra no navegador ou tire foto do cupom."
            )
        }

        return httpDraft
    }

    private suspend fun fetchHtmlViaHttp(startUrl: String): HttpFetchResult = withContext(Dispatchers.IO) {
        val cookies = linkedMapOf<String, String>()
        val firstAttempt = executeGetWithRedirects(startUrl, cookies)
        if (firstAttempt !is HttpFetchResult.Success) {
            return@withContext firstAttempt
        }

        // Alguns portais (ex: SVRS/RS, BA, GO) embutem a nota em um <iframe> ou usam meta-refresh.
        val doc = Jsoup.parse(firstAttempt.html, firstAttempt.finalUrl)
        val hasDirectContent = doc.selectFirst(
            "[id$=tabResult], .txtTopo, [id$=u20], [id$=myTable], .totalNumb"
        ) != null
        if (!hasDirectContent) {
            val nestedUrl = extractNestedNavigationUrl(doc)
            if (!nestedUrl.isNullOrBlank() && nestedUrl != firstAttempt.finalUrl) {
                val sanitizedNested = sanitizeConsultationUrl(nestedUrl)
                if (sanitizedNested.startsWith("https://", ignoreCase = true)) {
                    val nestedAttempt = executeGetWithRedirects(sanitizedNested, cookies)
                    if (nestedAttempt is HttpFetchResult.Success && nestedAttempt.html.isNotBlank()) {
                        return@withContext HttpFetchResult.Success(
                            html = firstAttempt.html + "\n<!-- NESTED -->\n" + nestedAttempt.html,
                            finalUrl = nestedAttempt.finalUrl
                        )
                    }
                }
            }
        }

        firstAttempt
    }

    private fun executeGetWithRedirects(
        startUrl: String,
        cookies: MutableMap<String, String>
    ): HttpFetchResult {
        var currentUrl = startUrl
        var redirects = 0

        while (redirects <= MAX_REDIRECTS) {
            val result = runCatching {
                val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", MOBILE_BROWSER_UA)
                    setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    setRequestProperty("Accept-Language", "pt-BR,pt;q=0.9,en-US;q=0.8,en;q=0.7")
                    setRequestProperty("Accept-Encoding", "gzip")
                    setRequestProperty("Upgrade-Insecure-Requests", "1")
                    setRequestProperty("Sec-Fetch-Dest", "document")
                    setRequestProperty("Sec-Fetch-Mode", "navigate")
                    setRequestProperty("Sec-Fetch-Site", "none")
                    setRequestProperty("Sec-Fetch-User", "?1")
                    if (cookies.isNotEmpty()) {
                        val cookieHeader = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
                        setRequestProperty("Cookie", cookieHeader)
                    }
                }

                try {
                    val code = connection.responseCode
                    collectCookies(connection, cookies)

                    if (code in REDIRECT_CODES) {
                        val location = connection.getHeaderField("Location")
                        if (!location.isNullOrBlank()) {
                            val resolved = URL(URL(currentUrl), location).toString()
                            return@runCatching StepOutcome.Redirect(sanitizeConsultationUrl(resolved))
                        }
                    }

                    if (code !in 200..299) {
                        return@runCatching StepOutcome.Done(HttpFetchResult.HttpError(code))
                    }

                    val contentEncoding = connection.contentEncoding.orEmpty()
                    val rawBytes = connection.inputStream.use { stream ->
                        val effective = if (contentEncoding.equals("gzip", ignoreCase = true)) {
                            GZIPInputStream(stream)
                        } else {
                            stream
                        }
                        effective.readBytes()
                    }
                    val charset = parseCharsetFromContentType(connection.contentType)
                    val decodedDoc = Jsoup.parse(ByteArrayInputStream(rawBytes), charset, currentUrl)
                    StepOutcome.Done(HttpFetchResult.Success(decodedDoc.outerHtml(), currentUrl))
                } finally {
                    connection.disconnect()
                }
            }.getOrElse { err ->
                StepOutcome.Done(HttpFetchResult.NetworkError(err))
            }

            when (result) {
                is StepOutcome.Redirect -> {
                    currentUrl = result.nextUrl
                    redirects++
                }
                is StepOutcome.Done -> return result.result
            }
        }

        return HttpFetchResult.NetworkError(IllegalStateException("Too many redirects"))
    }

    private fun collectCookies(connection: HttpURLConnection, cookies: MutableMap<String, String>) {
        val headerFields = connection.headerFields ?: return
        for ((key, values) in headerFields) {
            if (key != null && key.equals("Set-Cookie", ignoreCase = true)) {
                for (rawCookie in values) {
                    val pair = rawCookie.substringBefore(';').trim()
                    val eqIdx = pair.indexOf('=')
                    if (eqIdx > 0) {
                        val name = pair.substring(0, eqIdx).trim()
                        val value = pair.substring(eqIdx + 1).trim()
                        if (name.isNotEmpty()) {
                            cookies[name] = value
                        }
                    }
                }
            }
        }
    }

    private fun extractNestedNavigationUrl(doc: org.jsoup.nodes.Document): String? {
        val iframeSrc = doc.selectFirst("iframe[src]")?.absUrl("src")?.takeIf { it.isNotBlank() }
        if (iframeSrc != null) return iframeSrc

        val metaRefresh = doc.selectFirst("meta[http-equiv~=refresh i]")?.attr("content").orEmpty()
        val metaUrlMatch = Regex("url\\s*=\\s*['\"]?([^'\"\\s;]+)", RegexOption.IGNORE_CASE).find(metaRefresh)
        if (metaUrlMatch != null) {
            val rawTarget = metaUrlMatch.groupValues[1]
            return runCatching { URL(URL(doc.baseUri()), rawTarget).toString() }.getOrNull()
        }
        return null
    }

    private fun parseCharsetFromContentType(contentType: String?): String? {
        if (contentType.isNullOrBlank()) return null
        val match = Regex("charset\\s*=\\s*['\"]?([A-Za-z0-9._-]+)", RegexOption.IGNORE_CASE)
            .find(contentType)
        return match?.groupValues?.get(1)?.trim()
    }

    private fun hasUsefulData(draft: ParsedReceiptDraft): Boolean {
        return draft.items.isNotEmpty() || (!draft.merchantName.isNullOrBlank() && (draft.totalCents ?: 0L) > 0L)
    }

    private fun isCaptchaBlocked(draft: ParsedReceiptDraft): Boolean {
        return draft.enrichmentNote?.contains("verificação humana", ignoreCase = true) == true
    }

    private sealed interface StepOutcome {
        data class Redirect(val nextUrl: String) : StepOutcome
        data class Done(val result: HttpFetchResult) : StepOutcome
    }

    private sealed interface HttpFetchResult {
        data class Success(val html: String, val finalUrl: String) : HttpFetchResult
        data class HttpError(val code: Int) : HttpFetchResult
        data class NetworkError(val error: Throwable) : HttpFetchResult
    }

    companion object {
        private const val MAX_REDIRECTS = 8
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        private const val MOBILE_BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        internal fun normalizeHttpsOnly(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            return when {
                trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
                !trimmed.startsWith("https://", ignoreCase = true) &&
                    (trimmed.startsWith("www.", ignoreCase = true) || trimmed.contains(".gov.br/", ignoreCase = true)) ->
                    "https://$trimmed"
                else -> trimmed
            }
        }

        internal fun sanitizeConsultationUrl(rawUrl: String): String {
            // URLs de NFC-e trazem pipes '|' não encodados (?p=chave|2|1|1|hash) que
            // falham em alguns proxies/WAFs ou clientes HTTP Java quando enviados crus.
            return normalizeHttpsOnly(rawUrl)
                .replace("|", "%7C")
                .replace(" ", "%20")
        }
    }
}
