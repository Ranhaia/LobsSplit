package com.lobslab.lobssplit.data.ai

import android.graphics.Bitmap
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.lobslab.lobssplit.domain.ai.AiReceiptEnrichment
import com.lobslab.lobssplit.domain.ai.ReceiptAiResponseParser
import com.lobslab.lobssplit.domain.calculator.ShoppingListSuggestion
import com.lobslab.lobssplit.domain.model.FiscalReceipt
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.domain.model.Transaction
import com.lobslab.lobssplit.domain.parser.ParsedReceiptDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Serviço de IA do LobsSplit com suporte a dois modos gratuitos sem chave embutida no APK:
 * 1) Chave do Google AI Studio salva localmente no DataStore deste aparelho (REST x-goog-api-key);
 * 2) Firebase AI Logic (Gemini Developer API - plano Spark) como padrão automático.
 */
@Singleton
class FirebaseReceiptAiService @Inject constructor(
    private val aiSettingsStore: AiSettingsStore
) {

    private val firebaseAiModels = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash"
    )

    private val aiStudioModels = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash",
        "gemini-4-hydrogen"
    )

    private val receiptEnrichmentSchema = Schema.obj(
        properties = mapOf(
            "merchantName" to Schema.string(
                description = "Nome comercial limpo do estabelecimento (sem sufixos crípticos de CNPJ/LTDA quando óbvio).",
                nullable = true
            ),
            "merchantCnpj" to Schema.string(
                description = "CNPJ formatado se visível no cupom (00.000.000/0000-00).",
                nullable = true
            ),
            "issueDate" to Schema.string(
                description = "Data de emissão no formato YYYY-MM-DD.",
                nullable = true
            ),
            "totalCents" to Schema.long(
                description = "Valor total em centavos inteiros positivos (ex: R$ 148,90 = 14890).",
                nullable = true
            ),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Nome limpo e legível do produto em PT-BR."),
                        "quantityText" to Schema.string(description = "Quantidade ou peso (ex: 1x, 2un, 0.5kg)."),
                        "totalCents" to Schema.long(description = "Subtotal do item em centavos inteiros (>= 0).")
                    ),
                    description = "Lista de itens do cupom fiscal."
                ),
                description = "Produtos normalizados na mesma ordem original quando fornecidos, ou extraídos da foto."
            ),
            "suggestedTags" to Schema.array(
                items = Schema.string(description = "Tag curta em PT-BR (1 a 3 palavras, ex: Mercado, Farmácia, Limpeza, Pet)."),
                description = "Até 4 tags recomendadas considerando tags e metas já usadas pelo casal."
            ),
            "consumptionSummary" to Schema.string(
                description = "Resumo curto (até 140 caracteres) em PT-BR destacando o perfil da compra.",
                nullable = true
            ),
            "matchedTransactionId" to Schema.string(
                description = "ID exato de uma das transações candidatas se corresponder claramente à compra, senão null.",
                nullable = true
            )
        ),
        optionalProperties = listOf(
            "merchantName",
            "merchantCnpj",
            "issueDate",
            "totalCents",
            "consumptionSummary",
            "matchedTransactionId"
        ),
        description = "Extração e enriquecimento estruturado de nota/cupom fiscal para casal brasileiro."
    )

    private val jsonConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = receiptEnrichmentSchema
        temperature = 0.1f
    }

    suspend fun enrichParsedReceipt(
        draft: ParsedReceiptDraft,
        existingTags: List<String>,
        goalTitles: List<String>,
        candidateTransactions: List<Transaction>
    ): Result<AiReceiptEnrichment> = withContext(Dispatchers.IO) {
        val prompt = buildTextEnrichmentPrompt(draft, existingTags, goalTitles, candidateTransactions)
        val customKey = aiSettingsStore.getCustomApiKey()
        if (!customKey.isNullOrBlank()) {
            runWithModelFallback(aiStudioModels) { modelName ->
                val text = callAiStudioRest(
                    apiKey = customKey,
                    modelName = modelName,
                    prompt = prompt,
                    jpegBase64 = null
                )
                ReceiptAiResponseParser.parseEnrichmentJson(text, modelUsed = modelName)
            }
        } else {
            runWithModelFallback(firebaseAiModels) { modelName ->
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel(modelName = modelName, generationConfig = jsonConfig)
                val response = withTimeout(25_000L) {
                    model.generateContent(prompt)
                }
                val text = response.text?.takeIf { it.isNotBlank() }
                    ?: error("Resposta vazia do Gemini ($modelName).")
                ReceiptAiResponseParser.parseEnrichmentJson(text, modelUsed = modelName)
            }
        }
    }

    suspend fun extractReceiptFromBitmap(
        bitmap: Bitmap,
        existingTags: List<String>,
        goalTitles: List<String>,
        candidateTransactions: List<Transaction>
    ): Result<AiReceiptEnrichment> = withContext(Dispatchers.IO) {
        val scaledBitmap = ensureMaxDimension(bitmap, maxDimensionPx = 1600)
        try {
            val prompt = buildPhotoExtractionPrompt(existingTags, goalTitles, candidateTransactions)
            val customKey = aiSettingsStore.getCustomApiKey()
            if (!customKey.isNullOrBlank()) {
                val jpegBase64 = encodeBitmapToJpegBase64(scaledBitmap)
                runWithModelFallback(aiStudioModels) { modelName ->
                    val text = callAiStudioRest(
                        apiKey = customKey,
                        modelName = modelName,
                        prompt = prompt,
                        jpegBase64 = jpegBase64
                    )
                    ReceiptAiResponseParser.parseEnrichmentJson(text, modelUsed = modelName)
                }
            } else {
                val multimodalInput = content {
                    image(scaledBitmap)
                    text(prompt)
                }
                runWithModelFallback(firebaseAiModels) { modelName ->
                    val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                        .generativeModel(modelName = modelName, generationConfig = jsonConfig)
                    val response = withTimeout(30_000L) {
                        model.generateContent(multimodalInput)
                    }
                    val text = response.text?.takeIf { it.isNotBlank() }
                        ?: error("Não foi possível ler dados desta foto ($modelName).")
                    ReceiptAiResponseParser.parseEnrichmentJson(text, modelUsed = modelName)
                }
            }
        } finally {
            if (scaledBitmap !== bitmap && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
        }
    }

    suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        val customKey = aiSettingsStore.getCustomApiKey()
        if (!customKey.isNullOrBlank()) {
            runWithModelFallback(aiStudioModels) { modelName ->
                val text = callAiStudioRest(
                    apiKey = customKey,
                    modelName = modelName,
                    prompt = """Responda apenas JSON válido: {"ok":true}""",
                    jpegBase64 = null
                )
                require(text.isNotBlank()) { "Resposta vazia." }
                "Conectado via AI Studio ($modelName)"
            }
        } else {
            runWithModelFallback(firebaseAiModels) { modelName ->
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel(modelName = modelName)
                val response = withTimeout(20_000L) {
                    model.generateContent("Responda apenas: OK")
                }
                val text = response.text?.trim().orEmpty()
                require(text.isNotEmpty()) { "Resposta vazia." }
                "Conectado via Firebase AI Logic ($modelName)"
            }
        }
    }

    suspend fun askConsumptionAssistant(
        question: String,
        receipts: List<FiscalReceipt>,
        transactions: List<Transaction>,
        categories: List<String>,
        suggestions: List<ShoppingListSuggestion>
    ): Result<String> = withContext(Dispatchers.IO) {
        val prompt = buildString {
            appendLine("Você é o assistente financeiro e de hábitos de consumo do LobsSplit para um casal no Brasil.")
            appendLine("Responda de forma clara, direta, útil e em PT-BR (máx. 12 linhas, use bullets curtos quando listar itens).")
            appendLine("Se pedirem lista de compras, organize por corredor/seção de mercado e inclua estimativa de preço quando disponível.")
            appendLine()
            appendLine("Pergunta do usuário: ${question.trim()}")
            appendLine()
            if (categories.isNotEmpty()) {
                appendLine("Categorias do casal: ${categories.joinToString(", ")}")
            }
            if (suggestions.isNotEmpty()) {
                appendLine("Itens próximos de reposição por frequência:")
                suggestions.take(15).forEach { s ->
                    appendLine("- ${s.itemName}: compra média a cada ${s.averageIntervalDays}d (última há ${s.daysSinceLastPurchase}d, ~R$ ${s.estimatedPriceCents / 100},${(s.estimatedPriceCents % 100).toString().padStart(2, '0')})")
                }
            }
            if (receipts.isNotEmpty()) {
                appendLine("Notas fiscais recentes (até 15):")
                receipts.take(15).forEach { r ->
                    val itemsPreview = r.items.take(8).joinToString(", ") { it.name }
                    appendLine("- ${r.issueDate} | ${r.merchantName} | R$ ${r.totalCents / 100},${(r.totalCents % 100).toString().padStart(2, '0')} | tags=${r.tags.joinToString(",")} | itens: $itemsPreview")
                }
            }
            val recentExpenses = transactions.filter { it.direction == MoneyDirection.EXPENSE }.take(20)
            if (recentExpenses.isNotEmpty()) {
                appendLine("Gastos recentes no extrato/cartão (até 20):")
                recentExpenses.forEach { tx ->
                    appendLine("- ${tx.date} | ${tx.title} | R$ ${tx.amountCents / 100},${(tx.amountCents % 100).toString().padStart(2, '0')} | tags=${tx.tags.joinToString(",")}")
                }
            }
        }

        val customKey = aiSettingsStore.getCustomApiKey()
        if (!customKey.isNullOrBlank()) {
            runWithModelFallback(aiStudioModels) { modelName ->
                callAiStudioRest(
                    apiKey = customKey,
                    modelName = modelName,
                    prompt = prompt,
                    jpegBase64 = null,
                    expectJson = false
                )
            }
        } else {
            runWithModelFallback(firebaseAiModels) { modelName ->
                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel(modelName = modelName)
                val response = withTimeout(25_000L) {
                    model.generateContent(prompt)
                }
                response.text?.trim()?.takeIf { it.isNotEmpty() }
                    ?: error("Resposta vazia do Gemini ($modelName).")
            }
        }
    }

    private suspend fun <T> runWithModelFallback(
        models: List<String>,
        block: suspend (modelName: String) -> T
    ): Result<T> {
        var lastError: Throwable? = null
        for (modelName in models) {
            val attempt = runCatching { block(modelName) }
            if (attempt.isSuccess) return attempt
            lastError = attempt.exceptionOrNull()
        }
        return Result.failure(lastError ?: IllegalStateException("Falha ao consultar Gemini."))
    }

    private suspend fun callAiStudioRest(
        apiKey: String,
        modelName: String,
        prompt: String,
        jpegBase64: String?,
        expectJson: Boolean = true
    ): String = withTimeout(30_000L) {
        val endpoint = URL("https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        try {
            val parts = JSONArray().apply {
                if (!jpegBase64.isNullOrBlank()) {
                    put(
                        JSONObject().put(
                            "inlineData",
                            JSONObject()
                                .put("mimeType", "image/jpeg")
                                .put("data", jpegBase64)
                        )
                    )
                }
                put(JSONObject().put("text", prompt))
            }
            val genConfig = JSONObject().put("temperature", if (expectJson) 0.1 else 0.3)
            if (expectJson) {
                genConfig.put("responseMimeType", "application/json")
            }
            val payload = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
                .put("generationConfig", genConfig)

            conn.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val apiMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrNull().orEmpty()
                val detail = apiMsg.ifBlank { "HTTP $code" }.take(180)
                error("AI Studio ($modelName): $detail")
            }

            val root = JSONObject(body)
            val candidateParts = root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            val textBuilder = StringBuilder()
            if (candidateParts != null) {
                for (i in 0 until candidateParts.length()) {
                    val partText = candidateParts.optJSONObject(i)?.optString("text").orEmpty()
                    if (partText.isNotEmpty()) textBuilder.append(partText)
                }
            }
            val combined = textBuilder.toString().trim()
            if (combined.isEmpty()) error("Resposta vazia do AI Studio ($modelName).")
            combined
        } finally {
            conn.disconnect()
        }
    }

    private fun buildTextEnrichmentPrompt(
        draft: ParsedReceiptDraft,
        existingTags: List<String>,
        goalTitles: List<String>,
        candidateTransactions: List<Transaction>
    ): String = buildString {
        appendLine("Você é um assistente de finanças de um casal no Brasil. Responda ESTRITAMENTE em JSON válido.")
        appendJsonContractInstructions()
        appendLine("Tarefas:")
        appendLine("1) Limpe o nome do estabelecimento para ficar curto e humano (ex: 'HIROTA SUPERMERCADO LTDA' -> 'Supermercado Hirota').")
        appendLine("2) Se houver itens, normalize os nomes abreviados na MESMA ordem e quantidade de itens da lista recebida, mantendo intacto cada totalCents original.")
        appendLine("3) Sugira de 1 a 4 tags curtas em PT-BR priorizando tags já existentes do casal ou metas compatíveis.")
        appendLine("4) Crie um resumo curto de consumo em PT-BR (máx 140 chars).")
        appendLine("5) Se alguma transação candidata do extrato corresponder claramente a esta compra, retorne o ID em matchedTransactionId, senão null.")
        appendLine()
        appendLine("Dados da nota:")
        appendLine("- Estabelecimento bruto: ${draft.merchantName ?: "(desconhecido)"}")
        appendLine("- Data: ${draft.issueDate ?: "(desconhecida)"}")
        appendLine("- Total em centavos: ${draft.totalCents ?: 0L}")
        if (draft.items.isNotEmpty()) {
            appendLine("- Itens brutos (${draft.items.size} no total; mostrando até 40):")
            draft.items.take(40).forEachIndexed { idx, item ->
                appendLine("  ${idx + 1}. ${item.name} | qtd=${item.quantityText} | totalCents=${item.totalCents}")
            }
        }
        appendSharedContext(existingTags, goalTitles, candidateTransactions)
    }

    private fun buildPhotoExtractionPrompt(
        existingTags: List<String>,
        goalTitles: List<String>,
        candidateTransactions: List<Transaction>
    ): String = buildString {
        appendLine("Extraia os dados deste cupom fiscal / comprovante de compra brasileiro. Responda ESTRITAMENTE em JSON válido.")
        appendJsonContractInstructions()
        appendLine("Regras:")
        appendLine("- Converta TODOS os valores para centavos inteiros (Long, ex: R$ 19,90 -> 1990).")
        appendLine("- Normalize nomes abreviados de produtos para português claro (ex: 'ARR T1 CAMIL' -> 'Arroz Camil 5kg').")
        appendLine("- Extraia data no formato YYYY-MM-DD, CNPJ se legível e até 80 itens.")
        appendLine("- Sugira 1 a 4 tags curtas em PT-BR priorizando as tags/metas do casal.")
        appendLine("- Se houver correspondência clara entre loja/data/valor com uma transação candidata, preencha matchedTransactionId.")
        appendSharedContext(existingTags, goalTitles, candidateTransactions)
    }

    private fun StringBuilder.appendJsonContractInstructions() {
        appendLine(
            "Formato JSON exato: " +
                """{"merchantName":string|null,"merchantCnpj":string|null,"issueDate":"YYYY-MM-DD"|null,"totalCents":int|null,"items":[{"name":string,"quantityText":string,"totalCents":int}],"suggestedTags":[string],"consumptionSummary":string|null,"matchedTransactionId":string|null}"""
        )
    }

    private fun StringBuilder.appendSharedContext(
        existingTags: List<String>,
        goalTitles: List<String>,
        candidateTransactions: List<Transaction>
    ) {
        if (existingTags.isNotEmpty()) {
            appendLine("- Tags existentes do casal: ${existingTags.take(25).joinToString(", ")}")
        }
        if (goalTitles.isNotEmpty()) {
            appendLine("- Metas/caixinhas do casal: ${goalTitles.take(15).joinToString(", ")}")
        }
        val expenses = candidateTransactions
            .filter { it.direction == MoneyDirection.EXPENSE }
            .take(15)
        if (expenses.isNotEmpty()) {
            appendLine("- Transações recentes candidatas (para possível vínculo semântico):")
            expenses.forEach { tx ->
                appendLine("  id=${tx.id} | titulo=${tx.title} | data=${tx.date} | amountCents=${tx.amountCents} | tags=${tx.tags.joinToString(",")}")
            }
        }
    }

    private fun ensureMaxDimension(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimensionPx || longest <= 0) return bitmap
        val scale = maxDimensionPx.toFloat() / longest.toFloat()
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private fun encodeBitmapToJpegBase64(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
