package com.lobslab.lobssplit.ui.components

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.core.util.BitmapLoader
import com.lobslab.lobssplit.core.util.CurrencyFormatter
import com.lobslab.lobssplit.domain.calculator.CardPurchaseEvaluation
import com.lobslab.lobssplit.domain.model.Account
import com.lobslab.lobssplit.domain.model.CreditCard
import com.lobslab.lobssplit.domain.model.Goal
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.domain.model.PaymentMethod
import com.lobslab.lobssplit.domain.model.ReceiptSourceType
import com.lobslab.lobssplit.domain.model.Transaction
import com.lobslab.lobssplit.domain.parser.FiscalReceiptParser
import com.lobslab.lobssplit.domain.parser.ParsedReceiptDraft
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val receiptDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))

private enum class ReceiptAccountingMode(val label: String) {
    ENRICH_MATCH("Vincular compra"),
    CREATE_TX("Criar gasto"),
    SAVE_ONLY("Só salvar nota")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReceiptReviewSheet(
    draft: ParsedReceiptDraft,
    isParsing: Boolean,
    isEnrichingWithAi: Boolean,
    transactions: List<Transaction>,
    accounts: List<Account>,
    rankedCards: List<CardPurchaseEvaluation>,
    goals: List<Goal>,
    availableTags: List<String>,
    masked: Boolean,
    isSubmitting: Boolean,
    onReParseQrOrUrl: (String) -> Unit,
    onAnalyzeReceiptPhoto: (Bitmap) -> Unit,
    onEnrichReceiptWithAi: (merchantName: String, totalCents: Long?) -> Unit,
    onDismiss: () -> Unit,
    onCreateDebtFromReceipt: (
        merchantName: String,
        totalCents: Long,
        tags: List<String>,
        linkedTransactionId: String?
    ) -> Unit,
    onSaveReceipt: (
        draft: ParsedReceiptDraft,
        merchantName: String,
        totalCents: Long,
        issueDate: LocalDate,
        tags: List<String>,
        linkedTransaction: Transaction?,
        createTransaction: Boolean,
        paymentMethod: PaymentMethod,
        accountId: String?,
        card: CreditCard?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                BitmapLoader.loadScaledBitmap(context, uri)?.let(onAnalyzeReceiptPhoto)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        pendingCameraUri = null
        if (success && capturedUri != null) {
            scope.launch {
                BitmapLoader.loadScaledBitmap(context, capturedUri)?.let(onAnalyzeReceiptPhoto)
            }
        }
    }

    val launchCamera: () -> Unit = {
        val dir = File(context.cacheDir, "receipt_photos").apply { mkdirs() }
        val photoFile = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    var qrInput by remember(draft) { mutableStateOf(draft.rawQrContent) }
    var showQrEditor by remember(draft) {
        mutableStateOf(draft.rawQrContent.isBlank() || draft.sourceType == ReceiptSourceType.MANUAL_LINK)
    }
    var merchantName by remember(draft) { mutableStateOf(draft.merchantName.orEmpty()) }
    var totalInput by remember(draft) {
        mutableStateOf(draft.totalCents?.let(::formatEditableCents).orEmpty())
    }
    var selectedDate by remember(draft) { mutableStateOf(draft.issueDate ?: today) }

    val parsedTotalCents = CurrencyFormatter.parseBrlInputToCents(totalInput)
    val matchDraft = remember(draft, selectedDate, parsedTotalCents) {
        draft.copy(issueDate = selectedDate, totalCents = parsedTotalCents ?: draft.totalCents)
    }
    val matchedTransactions = remember(matchDraft, transactions) {
        val baseMatches = FiscalReceiptParser.findMatchingTransactions(matchDraft, transactions)
        val aiTx = matchDraft.aiMatchedTransactionId?.let { aiId ->
            transactions.firstOrNull { it.id == aiId && it.direction == MoneyDirection.EXPENSE }
        }
        if (aiTx != null) {
            listOf(aiTx) + baseMatches.filter { it.id != aiTx.id }
        } else {
            baseMatches
        }
    }

    var selectedMatchTxId by remember(matchedTransactions) {
        mutableStateOf(matchedTransactions.firstOrNull()?.id)
    }
    val matchedTx = matchedTransactions.firstOrNull { it.id == selectedMatchTxId }

    var accountingMode by remember(draft.accessKey, matchedTransactions.isNotEmpty()) {
        mutableStateOf(
            when {
                matchedTransactions.isNotEmpty() -> ReceiptAccountingMode.ENRICH_MATCH
                rankedCards.isNotEmpty() || accounts.isNotEmpty() -> ReceiptAccountingMode.CREATE_TX
                else -> ReceiptAccountingMode.SAVE_ONLY
            }
        )
    }

    var selectedTags by remember(draft, matchedTransactions) {
        mutableStateOf(
            (draft.suggestedTags + matchedTransactions.firstOrNull()?.tags.orEmpty())
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
        )
    }
    var createMethod by remember {
        mutableStateOf(if (rankedCards.isNotEmpty()) PaymentMethod.CREDIT_CARD else PaymentMethod.DEBIT_PIX)
    }
    var selectedAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }
    var selectedCardId by remember(rankedCards) { mutableStateOf(rankedCards.firstOrNull()?.card?.id) }
    var showAllItems by remember(draft) { mutableStateOf(false) }

    val selectedCard = rankedCards.firstOrNull { it.card.id == selectedCardId }?.card
    val canSubmit = !isSubmitting &&
        !isParsing &&
        merchantName.isNotBlank() &&
        parsedTotalCents != null &&
        parsedTotalCents > 0L &&
        when (accountingMode) {
            ReceiptAccountingMode.ENRICH_MATCH -> matchedTx != null
            ReceiptAccountingMode.CREATE_TX -> {
                if (createMethod == PaymentMethod.CREDIT_CARD) selectedCard != null
                else selectedAccountId != null
            }
            ReceiptAccountingMode.SAVE_ONLY -> true
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = LobsTheme.colors.credit
                    )
                    Text(
                        text = "Nota Fiscal",
                        style = LobsTextStyles.HeadlineSection,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Box(
                    modifier = Modifier
                        .background(LobsTheme.colors.creditContainer, RoundedCornerShape(RdsShapes.RadiusSm))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = when (draft.sourceType) {
                            ReceiptSourceType.NFCE -> "NFC-e"
                            ReceiptSourceType.SAT -> "SAT"
                            ReceiptSourceType.MANUAL_LINK -> "Manual"
                        },
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.credit
                    )
                }
            }

            if (isParsing) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Consultando produtos e extraindo cupom...",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
            }

            if (!draft.enrichmentNote.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusMd),
                    color = LobsTheme.colors.warningContainer,
                    border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.warning.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = draft.enrichmentNote,
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.warning
                        )
                        val openableUrl = draft.consultationUrl?.takeIf {
                            it.startsWith("http://", ignoreCase = true) ||
                                it.startsWith("https://", ignoreCase = true)
                        }
                        if (openableUrl != null) {
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(openableUrl))
                                        )
                                    }
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInBrowser,
                                    contentDescription = null,
                                    tint = LobsTheme.colors.warning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = " Abrir nota no navegador",
                                    style = LobsTextStyles.CaptionMeta,
                                    color = LobsTheme.colors.warning
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusLg),
                color = LobsTheme.colors.aiSurface,
                border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.aiTextLow.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = launchCamera,
                            enabled = !isParsing && !isEnrichingWithAi && !isSubmitting,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(RdsShapes.RadiusLg)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = LobsTheme.colors.aiTextHigh,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(" Foto cupom", maxLines = 1, color = LobsTheme.colors.aiTextHigh)
                        }
                        OutlinedButton(
                            onClick = {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isParsing && !isEnrichingWithAi && !isSubmitting,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(RdsShapes.RadiusLg)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                tint = LobsTheme.colors.aiTextHigh,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(" Galeria", maxLines = 1, color = LobsTheme.colors.aiTextHigh)
                        }
                    }

                    if (!draft.aiEnriched && !isEnrichingWithAi && (merchantName.isNotBlank() || draft.items.isNotEmpty())) {
                        OutlinedButton(
                            onClick = { onEnrichReceiptWithAi(merchantName, parsedTotalCents) },
                            enabled = !isParsing && !isSubmitting,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(RdsShapes.RadiusLg)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = LobsTheme.colors.aiTextHigh,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = " Organizar itens e sugerir tags com IA",
                                maxLines = 1,
                                color = LobsTheme.colors.aiTextHigh
                            )
                        }
                    }

                    if (isEnrichingWithAi) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = LobsTheme.colors.aiTextHigh,
                                trackColor = LobsTheme.colors.muted
                            )
                            Text(
                                text = "Gemini analisando itens e sugerindo tags...",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.aiTextLow
                            )
                        }
                    } else if (draft.aiEnriched) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = LobsTheme.colors.aiTextHigh,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = draft.aiSummary?.takeIf { it.isNotBlank() }
                                    ?: "Dados organizados e tags sugeridas pelo Gemini.",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.aiTextHigh
                            )
                        }
                    }
                }
            }

            if (showQrEditor) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = qrInput,
                        onValueChange = { qrInput = it },
                        label = { Text("Link QR Code ou chave (44 dígitos)") },
                        placeholder = { Text("Cole a URL da NFC-e ou código SAT") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(RdsShapes.RadiusLg)
                    )
                    OutlinedButton(
                        onClick = { onReParseQrOrUrl(qrInput) },
                        enabled = qrInput.isNotBlank() && !isParsing,
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(RdsShapes.RadiusLg)
                    ) {
                        Text("Ler")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val keyPreview = buildString {
                        draft.merchantCnpj?.let { append("CNPJ $it") }
                        draft.accessKey?.let {
                            if (isNotEmpty()) append(" • ")
                            append("Chave ••••${it.takeLast(8)}")
                        }
                    }.ifEmpty { "QR Code processado" }

                    Text(
                        text = keyPreview,
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(onClick = { showQrEditor = true }) {
                        Text("Editar link")
                    }
                }
            }

            OutlinedTextField(
                value = merchantName,
                onValueChange = { merchantName = it },
                label = { Text("Estabelecimento") },
                placeholder = { Text("Ex: Supermercado, Farmácia") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )

            OutlinedTextField(
                value = totalInput,
                onValueChange = { totalInput = it },
                label = { Text("Valor total da nota (R$)") },
                placeholder = { Text("0,00") },
                textStyle = LobsTextStyles.HeadlineSection,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Data de emissão: ${selectedDate.format(receiptDateFormatter)}",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                val dateChoices = buildList {
                    draft.issueDate?.let { add("Da nota (${it.format(receiptDateFormatter)})" to it) }
                    add("Hoje" to today)
                    add("Ontem" to today.minusDays(1))
                }.distinctBy { it.second }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dateChoices) { (label, date) ->
                        FilterChip(
                            selected = selectedDate == date,
                            onClick = { selectedDate = date },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            if (draft.items.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusLg),
                    color = LobsTheme.colors.muted.copy(alpha = 0.45f),
                    border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Itens encontrados (${draft.items.size})",
                            style = LobsTextStyles.TitleCard,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val visibleItems = if (showAllItems) draft.items else draft.items.take(5)
                        visibleItems.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${item.name} (${item.quantityText})",
                                    style = LobsTextStyles.CaptionMeta,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = CurrencyFormatter.formatBrl(item.totalCents, masked = masked),
                                    style = LobsTextStyles.CaptionMeta.copy(fontFeatureSettings = "tnum"),
                                    color = LobsTheme.colors.mutedForeground
                                )
                            }
                        }
                        if (draft.items.size > 5) {
                            Text(
                                text = if (showAllItems) "Mostrar menos" else "Ver todos os ${draft.items.size} itens",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.credit,
                                modifier = Modifier.clickable { showAllItems = !showAllItems }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = RdsShapes.BorderWidth, color = LobsTheme.colors.border)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Como contabilizar",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                val availableModes = buildList {
                    if (matchedTransactions.isNotEmpty()) add(ReceiptAccountingMode.ENRICH_MATCH)
                    add(ReceiptAccountingMode.CREATE_TX)
                    add(ReceiptAccountingMode.SAVE_ONLY)
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    availableModes.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = accountingMode == mode,
                            onClick = { accountingMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = availableModes.size
                            )
                        ) {
                            Text(mode.label, maxLines = 1)
                        }
                    }
                }

                when (accountingMode) {
                    ReceiptAccountingMode.ENRICH_MATCH -> {
                        Text(
                            text = "Enriquecer lançamento já existente (sem duplicar valor):",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.success
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            matchedTransactions.take(4).forEach { tx ->
                                FilterChip(
                                    selected = selectedMatchTxId == tx.id,
                                    onClick = { selectedMatchTxId = tx.id },
                                    label = {
                                        Text(
                                            "${tx.title.take(22)} • ${CurrencyFormatter.formatBrl(tx.amountCents, masked = masked)}"
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }

                    ReceiptAccountingMode.CREATE_TX -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = createMethod == PaymentMethod.CREDIT_CARD,
                                onClick = { createMethod = PaymentMethod.CREDIT_CARD },
                                label = { Text("Cartão de Crédito") }
                            )
                            FilterChip(
                                selected = createMethod != PaymentMethod.CREDIT_CARD,
                                onClick = { createMethod = PaymentMethod.DEBIT_PIX },
                                label = { Text("Débito / Pix") }
                            )
                        }
                        if (createMethod == PaymentMethod.CREDIT_CARD) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(rankedCards, key = { it.card.id }) { eval ->
                                    FilterChip(
                                        selected = selectedCardId == eval.card.id,
                                        onClick = { selectedCardId = eval.card.id },
                                        label = { Text(eval.card.name) }
                                    )
                                }
                            }
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(accounts, key = { it.id }) { acc ->
                                    FilterChip(
                                        selected = selectedAccountId == acc.id,
                                        onClick = { selectedAccountId = acc.id },
                                        label = { Text(acc.name) }
                                    )
                                }
                            }
                        }
                    }

                    ReceiptAccountingMode.SAVE_ONLY -> {
                        Text(
                            text = "Salva os itens detalhados em Notas Fiscais & Consumo sem alterar contas ou faturas.",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                }
            }

            HorizontalDivider(thickness = RdsShapes.BorderWidth, color = LobsTheme.colors.border)

            TagPickerSection(
                selectedTags = selectedTags,
                goals = goals,
                availableTags = availableTags,
                onTagsChange = { selectedTags = it }
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val cents = parsedTotalCents ?: return@OutlinedButton
                        onCreateDebtFromReceipt(
                            merchantName.trim().ifEmpty { "Compra na nota" },
                            cents,
                            selectedTags,
                            if (accountingMode == ReceiptAccountingMode.ENRICH_MATCH) matchedTx?.id else null
                        )
                    },
                    enabled = parsedTotalCents != null && parsedTotalCents > 0L && !isSubmitting,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Acertos", maxLines = 1)
                }

                Button(
                    onClick = {
                        val cents = parsedTotalCents ?: return@Button
                        onSaveReceipt(
                            draft,
                            merchantName.trim(),
                            cents,
                            selectedDate,
                            selectedTags,
                            if (accountingMode == ReceiptAccountingMode.ENRICH_MATCH) matchedTx else null,
                            accountingMode == ReceiptAccountingMode.CREATE_TX,
                            createMethod,
                            selectedAccountId,
                            selectedCard
                        )
                    },
                    enabled = canSubmit,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp),
                    shape = RoundedCornerShape(RdsShapes.RadiusLg),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(if (isSubmitting) "Salvando..." else "Salvar Nota Enriquecida", maxLines = 1)
                }
            }
        }
    }
}

private fun formatEditableCents(cents: Long): String {
    val safe = cents.coerceAtLeast(0L)
    val whole = safe / 100L
    val frac = (safe % 100L).toString().padStart(2, '0')
    return "$whole,$frac"
}
