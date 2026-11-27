package com.lobslab.lobssplit.data.receipt

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONTokener
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class WebViewLoadResult(
    val html: String?,
    val finalUrl: String? = null,
    val errorDescription: String? = null
)

/**
 * Fallback offscreen via Chromium WebView para portais da SEFAZ que exigem
 * execução de JavaScript, redirecionamentos JSF/sessão (ex: SEFAZ-RJ),
 * iframes ou resolução de cadeia TLS feita pelo engine do navegador.
 */
@Singleton
class SefazWebViewLoader @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun loadRenderedHtml(url: String, timeoutMs: Long = 16_000L): WebViewLoadResult {
        return withContext(Dispatchers.Main) {
            withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine { continuation ->
                    val webView = try {
                        WebView(context.applicationContext)
                    } catch (err: Throwable) {
                        if (continuation.isActive) {
                            continuation.resume(WebViewLoadResult(html = null, errorDescription = err.localizedMessage))
                        }
                        return@suspendCancellableCoroutine
                    }

                    val mainScope = CoroutineScope(Dispatchers.Main)
                    var pollJob: Job? = null
                    var settled = false

                    fun finish(result: WebViewLoadResult) {
                        if (settled) return
                        settled = true
                        pollJob?.cancel()
                        runCatching {
                            webView.stopLoading()
                            webView.webViewClient = WebViewClient()
                            webView.loadUrl("about:blank")
                            webView.destroy()
                        }
                        if (continuation.isActive) {
                            continuation.resume(result)
                        }
                    }

                    continuation.invokeOnCancellation {
                        mainScope.launch { finish(WebViewLoadResult(html = null, errorDescription = "cancelado")) }
                    }

                    runCatching {
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(webView, true)
                    }

                    webView.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        loadsImagesAutomatically = true
                        blockNetworkImage = false
                        cacheMode = WebSettings.LOAD_DEFAULT
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        // Remove o marcador "; wv" do User-Agent padrão do Android WebView,
                        // que WAFs como o F5 BIG-IP da SEFAZ-RJ frequentemente tratam como bot.
                        val cleanedUa = userAgentString
                            .replace("; wv", "")
                            .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
                            .trim()
                        if (cleanedUa.isNotBlank()) {
                            userAgentString = cleanedUa
                        }
                    }

                    // Garante viewport válido e timers JS ativos mesmo fora da árvore de Views
                    runCatching {
                        webView.layout(0, 0, 1080, 1920)
                        webView.onResume()
                    }

                    webView.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            // Mantém todos os redirecionamentos (ex: www4 -> consultadfe -> resultadoQRCode2.faces)
                            // dentro do próprio WebView com cookies preservados.
                            return false
                        }

                        override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                            if (settled || loadedUrl == null || loadedUrl == "about:blank") return
                            pollJob?.cancel()
                            pollJob = mainScope.launch {
                                val delaysMs = listOf(500L, 1000L, 1800L, 2800L)
                                var lastHtml: String? = null
                                for ((index, waitMs) in delaysMs.withIndex()) {
                                    delay(waitMs)
                                    if (settled) return@launch
                                    val html = evaluatePageHtml(webView)
                                    if (!html.isNullOrBlank()) {
                                        lastHtml = html
                                        if (looksReadyForParsing(html) || index == delaysMs.lastIndex) {
                                            finish(WebViewLoadResult(html = html, finalUrl = webView.url ?: loadedUrl))
                                            return@launch
                                        }
                                    }
                                }
                                finish(WebViewLoadResult(html = lastHtml, finalUrl = webView.url ?: loadedUrl))
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                finish(
                                    WebViewLoadResult(
                                        html = null,
                                        finalUrl = request.url?.toString(),
                                        errorDescription = error?.description?.toString()
                                    )
                                )
                            }
                        }
                    }

                    webView.loadUrl(url)
                }
            } ?: WebViewLoadResult(html = null, errorDescription = "tempo limite excedido")
        }
    }

    private suspend fun evaluatePageHtml(webView: WebView): String? =
        suspendCancellableCoroutine { cont ->
            val script = """
                (function() {
                  var html = document.documentElement ? document.documentElement.outerHTML : '';
                  try {
                    var frames = document.querySelectorAll('iframe');
                    for (var i = 0; i < frames.length; i++) {
                      var doc = frames[i].contentDocument;
                      if (doc && doc.documentElement) {
                        html += '\n<!-- IFRAME -->\n' + doc.documentElement.outerHTML;
                      }
                    }
                  } catch (e) {}
                  return html;
                })();
            """.trimIndent()

            webView.evaluateJavascript(script) { raw ->
                val decoded = decodeJsString(raw)
                if (cont.isActive) cont.resume(decoded)
            }
        }

    private fun decodeJsString(raw: String?): String? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return runCatching {
            JSONTokener(raw).nextValue() as? String
        }.getOrNull()
    }

    private fun looksReadyForParsing(html: String): Boolean {
        val lower = html.lowercase()
        return lower.contains("tabresult") ||
            lower.contains("txttopo") ||
            lower.contains("totalnumb") ||
            lower.contains("valor a pagar") ||
            lower.contains("valor total") ||
            lower.contains("valor pago") ||
            lower.contains("mytable") ||
            lower.contains("bloqueia acessos") ||
            lower.contains("g-recaptcha") ||
            lower.contains("h-captcha") ||
            lower.contains("cf-turnstile")
    }
}
