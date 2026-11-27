package com.lobslab.lobssplit.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.lobslab.lobssplit.R
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.ui.components.AiAssistantSheet
import com.lobslab.lobssplit.ui.components.FloatingPillNavBar
import com.lobslab.lobssplit.ui.components.FloatingPillTabItem
import com.lobslab.lobssplit.ui.components.QuickAddSheet
import com.lobslab.lobssplit.ui.components.QuickEntryType
import com.lobslab.lobssplit.ui.components.ReceiptReviewSheet
import com.lobslab.lobssplit.ui.screens.AnalyticsAndAccountsScreen
import com.lobslab.lobssplit.ui.screens.AuthScreen
import com.lobslab.lobssplit.ui.screens.CardsScreen
import com.lobslab.lobssplit.ui.screens.DebtPrefill
import com.lobslab.lobssplit.ui.screens.DebtsScreen
import com.lobslab.lobssplit.ui.screens.HomeOverviewScreen
import com.lobslab.lobssplit.ui.screens.TimelineScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class LobsTab(
    val label: String,
    val icon: ImageVector
) {
    HOME("Início", Icons.Rounded.Home),
    CARDS("Cartões", Icons.Rounded.CreditCard),
    DEBTS("Acertos", Icons.Rounded.SwapHoriz),
    ANALYTICS("Análises", Icons.Rounded.BarChart)
}

private enum class CardsSubTab(val label: String) {
    CARDS("Cartões"),
    TIMELINE("Cronograma")
}

@Composable
fun LobsSplitRoot(
    viewModel: LobsSplitViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var minSplashFinished by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(LobsTab.HOME) }
    var showQuickAddSheet by remember { mutableStateOf(false) }
    var quickAddInitialType by remember { mutableStateOf(QuickEntryType.EXPENSE) }
    var pendingDebtPrefill by remember { mutableStateOf<DebtPrefill?>(null) }

    LaunchedEffect(Unit) {
        delay(2500L)
        minSplashFinished = true
    }

    LaunchedEffect(uiState.actionMessage) {
        val msg = uiState.actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearActionMessage()
    }

    val showLoading = uiState.isAuthChecking || !minSplashFinished
    Crossfade(
        targetState = showLoading,
        label = "app_loading_transition"
    ) { loading ->
        if (loading) {
            AppLoadingScreen()
        } else {
            val user = uiState.authUser
            if (user == null || !user.isEmailVerified) {
                AuthScreen(
                    authUser = user,
                    isLoading = uiState.isAuthLoading,
                    errorMessage = uiState.authError,
                    onSignIn = viewModel::signInWithEmail,
                    onRegister = viewModel::registerWithEmail,
                    onResendVerification = viewModel::resendVerificationEmail,
                    onReloadVerification = viewModel::reloadUserVerification,
                    onSignOut = viewModel::signOut
                )
            } else {
                AuthenticatedContent(
                    uiState = uiState,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    scope = scope,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    showQuickAddSheet = showQuickAddSheet,
                    onSetShowQuickAddSheet = { showQuickAddSheet = it },
                    quickAddInitialType = quickAddInitialType,
                    onSetQuickAddInitialType = { quickAddInitialType = it },
                    pendingDebtPrefill = pendingDebtPrefill,
                    onSetPendingDebtPrefill = { pendingDebtPrefill = it }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedContent(
    uiState: LobsUiState,
    viewModel: LobsSplitViewModel,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    selectedTab: LobsTab,
    onSelectTab: (LobsTab) -> Unit,
    showQuickAddSheet: Boolean,
    onSetShowQuickAddSheet: (Boolean) -> Unit,
    quickAddInitialType: QuickEntryType,
    onSetQuickAddInitialType: (QuickEntryType) -> Unit,
    pendingDebtPrefill: DebtPrefill?,
    onSetPendingDebtPrefill: (DebtPrefill?) -> Unit
) {
    val context = LocalContext.current
    var showAiAssistantSheet by remember { mutableStateOf(false) }
    var cardsSubTab by remember { mutableStateOf(CardsSubTab.CARDS) }
    var isScannerActive by remember { mutableStateOf(false) }

    val launchQrScanner: () -> Unit = {
        if (!isScannerActive) {
            isScannerActive = true
            // Não usar enableAutoZoom(): em aparelhos multi-lente (ex: Galaxy S23/S24),
            // o auto-zoom do ML Kit dispara alternância contínua entre lentes wide/tele/macro
            // e impede o foco no QR Code.
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            val scannerContext = context.findActivity() ?: context
            GmsBarcodeScanning.getClient(scannerContext, options)
                .startScan()
                .addOnSuccessListener { barcode ->
                    isScannerActive = false
                    val raw = barcode.rawValue?.takeIf { it.isNotBlank() }
                        ?: barcode.url?.url?.takeIf { it.isNotBlank() }
                        ?: barcode.displayValue?.takeIf { it.isNotBlank() }
                    if (!raw.isNullOrBlank()) {
                        viewModel.processScannedReceiptQr(raw.trim())
                    } else {
                        viewModel.openManualReceiptEntry()
                    }
                }
                .addOnCanceledListener {
                    isScannerActive = false
                }
                .addOnFailureListener {
                    isScannerActive = false
                    viewModel.openManualReceiptEntry()
                    scope.launch {
                        snackbarHostState.showSnackbar("Scanner indisponível; cole o link ou chave da nota.")
                    }
                }
        }
    }

    val pillTabs = remember {
        LobsTab.entries.map { FloatingPillTabItem(id = it.name, label = it.label, icon = it.icon) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 84.dp)
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "LobsSplit",
                        style = LobsTextStyles.HeadlineSection,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = selectedTab.label,
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = launchQrScanner) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = "Escanear QR Code de nota fiscal",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = {
                            onSetQuickAddInitialType(QuickEntryType.EXPENSE)
                            onSetShowQuickAddSheet(true)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Lançamento manual",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = viewModel::toggleHideBalances) {
                        Icon(
                            imageVector = if (uiState.hideBalances) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (uiState.hideBalances) "Exibir saldos" else "Ocultar saldos",
                            tint = LobsTheme.colors.mutedForeground
                        )
                    }
                }
            }

            if (!uiState.dataError.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusMd),
                    color = LobsTheme.colors.dangerContainer
                ) {
                    Text(
                        text = uiState.dataError.orEmpty(),
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.dangerText,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    LobsTab.HOME -> HomeOverviewScreen(
                        uiState = uiState,
                        onScanReceiptQr = launchQrScanner,
                        onOpenReceiptPhotoOrManual = viewModel::openManualReceiptEntry,
                        onAddCustomCategory = viewModel::addCustomCategory,
                        onOpenCardsTab = { onSelectTab(LobsTab.CARDS) },
                        onOpenDebtsTab = { onSelectTab(LobsTab.DEBTS) },
                        onAskAiForShoppingList = {
                            showAiAssistantSheet = true
                            viewModel.askAiAssistant("Monte uma lista de compras organizada por seção de mercado com base nos nossos hábitos e frequência.")
                        }
                    )

                    LobsTab.CARDS -> Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            CardsSubTab.entries.forEachIndexed { index, sub ->
                                SegmentedButton(
                                    selected = cardsSubTab == sub,
                                    onClick = { cardsSubTab = sub },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = CardsSubTab.entries.size
                                    )
                                ) {
                                    Text(sub.label)
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            when (cardsSubTab) {
                                CardsSubTab.CARDS -> CardsScreen(
                                    uiState = uiState,
                                    onAddCard = viewModel::addCreditCard
                                )
                                CardsSubTab.TIMELINE -> TimelineScreen(
                                    uiState = uiState,
                                    onScopeChange = viewModel::setTimelineScope,
                                    onPreviousMonth = viewModel::previousMonth,
                                    onNextMonth = viewModel::nextMonth,
                                    onSearchChange = viewModel::setTimelineSearchQuery,
                                    onFilterChange = viewModel::setTimelineFilter,
                                    onCreditGroupModeChange = viewModel::setCreditGroupMode,
                                    onToggleCreditCard = viewModel::toggleCreditCardSelection,
                                    onToggleInstitutionCards = viewModel::toggleInstitutionCardsSelection,
                                    onSelectAllCreditCards = viewModel::selectAllCreditCards,
                                    onUpdateTransactionTags = viewModel::updateTransactionTags,
                                    onCreateDebtFromEntry = { entry ->
                                        onSetPendingDebtPrefill(
                                            DebtPrefill(
                                                title = entry.title,
                                                amountCents = entry.amountCents,
                                                tags = entry.tags,
                                                linkedTransactionId = entry.transactionId
                                            )
                                        )
                                        onSelectTab(LobsTab.DEBTS)
                                    }
                                )
                            }
                        }
                    }

                    LobsTab.DEBTS -> DebtsScreen(
                        uiState = uiState,
                        prefillDebt = pendingDebtPrefill,
                        onConsumePrefill = { onSetPendingDebtPrefill(null) },
                        onSearchChange = viewModel::setDebtSearchQuery,
                        onFilterChange = viewModel::setDebtFilter,
                        onAddPerson = viewModel::addDebtPerson,
                        onDeletePerson = viewModel::deleteDebtPerson,
                        onAddDebt = viewModel::addPersonalDebt,
                        onSettleDebt = viewModel::settlePersonalDebt,
                        onDeleteDebt = viewModel::deletePersonalDebt,
                        onBillSearchChange = viewModel::setBillSearchQuery,
                        onBillFilterChange = viewModel::setBillFilter,
                        onMarkBillPaid = viewModel::markBillAsPaid,
                        onCopiedBarcode = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Código de barras copiado.")
                            }
                        },
                        onOpenAddBill = {
                            onSetQuickAddInitialType(QuickEntryType.BILL)
                            onSetShowQuickAddSheet(true)
                        }
                    )

                    LobsTab.ANALYTICS -> AnalyticsAndAccountsScreen(
                        uiState = uiState,
                        onAddAccount = viewModel::addAccount,
                        onAddGoal = viewModel::addGoal,
                        onOpenManualReceipt = viewModel::openManualReceiptEntry,
                        onSaveGeminiApiKey = viewModel::saveGeminiApiKey,
                        onClearGeminiApiKey = viewModel::clearGeminiApiKey,
                        onTestGeminiConnection = viewModel::testGeminiConnection,
                        onSignOut = viewModel::signOut
                    )
                }
            }
        }
        }

        FloatingPillNavBar(
            tabs = pillTabs,
            selectedTabId = selectedTab.name,
            onSelectTab = { id ->
                LobsTab.entries.firstOrNull { it.name == id }?.let(onSelectTab)
            },
            onOpenAiSearch = { showAiAssistantSheet = true },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showQuickAddSheet) {
        QuickAddSheet(
            accounts = uiState.accounts,
            rankedCards = uiState.rankedCards,
            isSubmitting = uiState.isSubmitting,
            initialEntryType = quickAddInitialType,
            onDismiss = { onSetShowQuickAddSheet(false) },
            onSaveTransaction = { title, direction, method, cents, date, accId, card, tags ->
                viewModel.saveQuickExpenseOrIncome(
                    title = title,
                    direction = direction,
                    paymentMethod = method,
                    amountCents = cents,
                    date = date,
                    accountId = accId,
                    card = card,
                    tags = tags,
                    onSuccess = { onSetShowQuickAddSheet(false) }
                )
            },
            onSaveBill = { title, direction, cents, dueDate, accId, barcode, rule, installments, tags ->
                viewModel.saveQuickBill(
                    title = title,
                    direction = direction,
                    amountCents = cents,
                    dueDate = dueDate,
                    accountId = accId,
                    barcode = barcode,
                    recurrenceRule = rule,
                    installmentTotal = installments,
                    tags = tags,
                    onSuccess = { onSetShowQuickAddSheet(false) }
                )
            }
        )
    }

    val activeReceiptDraft = uiState.receiptDraft
    if (activeReceiptDraft != null) {
        ReceiptReviewSheet(
            draft = activeReceiptDraft,
            isParsing = uiState.isParsingReceipt,
            isEnrichingWithAi = uiState.isEnrichingWithAi,
            transactions = uiState.transactions,
            accounts = uiState.accounts,
            rankedCards = uiState.rankedCards,
            goals = uiState.goals,
            availableTags = uiState.availableTags,
            masked = uiState.hideBalances,
            isSubmitting = uiState.isSubmitting,
            onReParseQrOrUrl = viewModel::processScannedReceiptQr,
            onAnalyzeReceiptPhoto = viewModel::analyzeReceiptPhoto,
            onEnrichReceiptWithAi = viewModel::enrichCurrentReceiptWithAi,
            onDismiss = viewModel::clearReceiptDraft,
            onCreateDebtFromReceipt = { merchantName, totalCents, tags, linkedTransactionId ->
                onSetPendingDebtPrefill(
                    DebtPrefill(
                        title = merchantName,
                        amountCents = totalCents,
                        tags = tags,
                        linkedTransactionId = linkedTransactionId
                    )
                )
                onSelectTab(LobsTab.DEBTS)
                viewModel.clearReceiptDraft()
            },
            onSaveReceipt = { draft, merchantName, totalCents, issueDate, tags, linkedTx, createTx, method, accId, card ->
                viewModel.saveFiscalReceipt(
                    draft = draft,
                    merchantName = merchantName,
                    totalCents = totalCents,
                    issueDate = issueDate,
                    tags = tags,
                    linkedTransaction = linkedTx,
                    createTransaction = createTx,
                    paymentMethod = method,
                    accountId = accId,
                    card = card,
                    onSuccess = { viewModel.clearReceiptDraft() }
                )
            }
        )
    }

    if (showAiAssistantSheet) {
        AiAssistantSheet(
            receipts = uiState.fiscalReceipts,
            transactions = uiState.transactions,
            aiAnswer = uiState.aiAssistantAnswer,
            isAskingAi = uiState.isAskingAiAssistant,
            masked = uiState.hideBalances,
            onAskAi = viewModel::askAiAssistant,
            onDismiss = {
                showAiAssistantSheet = false
                viewModel.clearAiAssistantAnswer()
            }
        )
    }
}

@Composable
private fun AppLoadingScreen() {
    val transition = rememberInfiniteTransition(label = "lobs_loading")
    val sRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "s_rotation"
    )
    val daisyScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "daisy_pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(120.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.loading_s),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = sRotation }
                )
                Image(
                    painter = painterResource(R.drawable.loading_m),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            scaleX = daisyScale
                            scaleY = daisyScale
                        }
                )
            }
            Text(
                text = "LobsSplit",
                style = LobsTextStyles.HeadlineSection,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Carregando suas contas...",
                style = LobsTextStyles.CaptionMeta,
                color = LobsTheme.colors.mutedForeground
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
