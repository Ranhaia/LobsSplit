package com.lobslab.lobssplit.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lobslab.lobssplit.data.ai.AiSettingsStore
import com.lobslab.lobssplit.data.ai.FirebaseReceiptAiService
import com.lobslab.lobssplit.data.auth.AuthRepository
import com.lobslab.lobssplit.data.auth.AuthUser
import com.lobslab.lobssplit.data.firestore.FirestoreHouseholdRepository
import com.lobslab.lobssplit.data.receipt.FiscalReceiptFetcher
import com.lobslab.lobssplit.domain.ai.ReceiptAiResponseParser
import com.lobslab.lobssplit.domain.calculator.BalanceCalculator
import com.lobslab.lobssplit.domain.calculator.BestCardCalculator
import com.lobslab.lobssplit.domain.calculator.CardPurchaseEvaluation
import com.lobslab.lobssplit.domain.calculator.CategoryConsumptionSummary
import com.lobslab.lobssplit.domain.calculator.ConsumptionInsightsCalculator
import com.lobslab.lobssplit.domain.calculator.DailyProjectedBalance
import com.lobslab.lobssplit.domain.calculator.InvoiceProjectionCalculator
import com.lobslab.lobssplit.domain.calculator.MonthlyInvoiceProjection
import com.lobslab.lobssplit.domain.calculator.RankedItemInsight
import com.lobslab.lobssplit.domain.calculator.ShoppingListSuggestion
import com.lobslab.lobssplit.domain.model.Account
import com.lobslab.lobssplit.domain.model.AccountType
import com.lobslab.lobssplit.domain.model.BillStatus
import com.lobslab.lobssplit.domain.model.CreditCard
import com.lobslab.lobssplit.domain.model.DebtDirection
import com.lobslab.lobssplit.domain.model.DebtPerson
import com.lobslab.lobssplit.domain.model.FiscalReceipt
import com.lobslab.lobssplit.domain.model.Goal
import com.lobslab.lobssplit.domain.model.Invoice
import com.lobslab.lobssplit.domain.model.InvoiceStatus
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.domain.model.PaymentMethod
import com.lobslab.lobssplit.domain.model.PersonalDebt
import com.lobslab.lobssplit.domain.model.ReceiptLineItem
import com.lobslab.lobssplit.domain.model.ReceiptSourceType
import com.lobslab.lobssplit.domain.model.RecurrenceRule
import com.lobslab.lobssplit.domain.model.ScheduledBill
import com.lobslab.lobssplit.domain.model.Transaction
import com.lobslab.lobssplit.domain.parser.FiscalReceiptParser
import com.lobslab.lobssplit.domain.parser.ParsedReceiptDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.math.abs

enum class TimelineScope(val label: String) {
    CHECKING("Conta Corrente"),
    CREDIT("Cartão de Crédito")
}

enum class CreditGroupMode(val label: String) {
    BY_DUE_DATE("Por Vencimento"),
    BY_CARD("Por Cartão")
}

enum class TimelineFilter(val label: String) {
    ALL("Tudo"),
    PENDING("Pendentes"),
    INCOME("Entradas")
}

enum class BillFilter(val label: String) {
    PENDING("Pendentes"),
    DUE_OR_OVERDUE("Vencendo"),
    PAID("Pagos")
}

enum class DebtFilter(val label: String) {
    OPEN("Pendentes"),
    RECEIVABLE("A Receber"),
    PAYABLE("A Pagar"),
    SETTLED("Quitados")
}

data class TimelineEntry(
    val id: String,
    val date: LocalDate,
    val title: String,
    val subtitle: String,
    val amountCents: Long,
    val direction: MoneyDirection,
    val isPlanned: Boolean,
    val isCreditInvoice: Boolean,
    val statusLabel: String,
    val transactionId: String? = null,
    val tags: List<String> = emptyList(),
    val cardId: String? = null,
    val cardLabel: String? = null,
    val institutionName: String? = null,
    val category: String = "Outros",
    val dueDate: LocalDate? = null
)

data class CreditFilterOption(
    val key: String,
    val cardId: String,
    val institutionName: String,
    val label: String,
    val subtitle: String,
    val digitsSet: Set<String>? = null
)

data class TagExpenseSummary(
    val tag: String,
    val currentMonthCents: Long,
    val previousMonthCents: Long
)

data class LobsUiState(
    val authUser: AuthUser? = null,
    val isAuthChecking: Boolean = true,
    val isAuthLoading: Boolean = false,
    val authError: String? = null,
    val dataError: String? = null,
    val hideBalances: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val cards: List<CreditCard> = emptyList(),
    val rankedCards: List<CardPurchaseEvaluation> = emptyList(),
    val invoices: List<Invoice> = emptyList(),
    val invoiceProjections: List<MonthlyInvoiceProjection> = emptyList(),
    val bills: List<ScheduledBill> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val personalDebts: List<PersonalDebt> = emptyList(),
    val debtPeople: List<DebtPerson> = emptyList(),
    val fiscalReceipts: List<FiscalReceipt> = emptyList(),
    val availableTags: List<String> = emptyList(),
    val customCategories: List<String> = emptyList(),
    val categorySummaries: List<CategoryConsumptionSummary> = emptyList(),
    val monthlyItemRanking: List<RankedItemInsight> = emptyList(),
    val yearlyItemRanking: List<RankedItemInsight> = emptyList(),
    val shoppingSuggestions: List<ShoppingListSuggestion> = emptyList(),
    val receiptDraft: ParsedReceiptDraft? = null,
    val isParsingReceipt: Boolean = false,
    val isEnrichingWithAi: Boolean = false,
    val hasCustomGeminiApiKey: Boolean = false,
    val aiAssistantAnswer: String? = null,
    val isAskingAiAssistant: Boolean = false,
    val receiptError: String? = null,
    val realBalanceGrossCents: Long = 0L,
    val realBalanceFreeCents: Long = 0L,
    val projectedMonthEndCents: Long = 0L,
    val nextMonthPlannedOutflowCents: Long = 0L,
    val nextMonthPlannedIncomeCents: Long = 0L,
    val creditMonthTotalCents: Long = 0L,
    val selectedMonth: YearMonth = YearMonth.now(),
    val timelineScope: TimelineScope = TimelineScope.CHECKING,
    val creditFilterOptions: List<CreditFilterOption> = emptyList(),
    val selectedCreditCardIds: Set<String>? = null,
    val creditGroupMode: CreditGroupMode = CreditGroupMode.BY_DUE_DATE,
    val balanceCurve: List<DailyProjectedBalance> = emptyList(),
    val timelineEntries: List<TimelineEntry> = emptyList(),
    val tagSummaries: List<TagExpenseSummary> = emptyList(),
    val timelineSearchQuery: String = "",
    val timelineFilter: TimelineFilter = TimelineFilter.ALL,
    val billSearchQuery: String = "",
    val billFilter: BillFilter = BillFilter.PENDING,
    val debtSearchQuery: String = "",
    val debtFilter: DebtFilter = DebtFilter.OPEN,
    val isSubmitting: Boolean = false,
    val actionMessage: String? = null
)

private data class HouseholdSnapshot(
    val accounts: List<Account> = emptyList(),
    val cards: List<CreditCard> = emptyList(),
    val invoices: List<Invoice> = emptyList(),
    val bills: List<ScheduledBill> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val personalDebts: List<PersonalDebt> = emptyList(),
    val debtPeople: List<DebtPerson> = emptyList(),
    val fiscalReceipts: List<FiscalReceipt> = emptyList()
)

private data class UiControlState(
    val isAuthLoading: Boolean = false,
    val authError: String? = null,
    val hideBalances: Boolean = false,
    val selectedMonth: YearMonth = YearMonth.now(),
    val timelineScope: TimelineScope = TimelineScope.CHECKING,
    val creditFilterOptions: List<CreditFilterOption> = emptyList(),
    val selectedCreditCardIds: Set<String>? = null,
    val creditGroupMode: CreditGroupMode = CreditGroupMode.BY_DUE_DATE,
    val timelineSearchQuery: String = "",
    val timelineFilter: TimelineFilter = TimelineFilter.ALL,
    val billSearchQuery: String = "",
    val billFilter: BillFilter = BillFilter.PENDING,
    val debtSearchQuery: String = "",
    val debtFilter: DebtFilter = DebtFilter.OPEN,
    val receiptDraft: ParsedReceiptDraft? = null,
    val isParsingReceipt: Boolean = false,
    val isEnrichingWithAi: Boolean = false,
    val aiAssistantAnswer: String? = null,
    val isAskingAiAssistant: Boolean = false,
    val receiptError: String? = null,
    val isSubmitting: Boolean = false,
    val actionMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LobsSplitViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val householdRepository: FirestoreHouseholdRepository,
    private val receiptFetcher: FiscalReceiptFetcher,
    private val receiptAiService: FirebaseReceiptAiService,
    private val aiSettingsStore: AiSettingsStore
) : ViewModel() {

    private val controlState = MutableStateFlow(UiControlState())

    private val householdFlow: Flow<HouseholdSnapshot> = authRepository.currentUser.flatMapLatest { user ->
        if (user == null || !user.isEmailVerified) {
            flowOf(HouseholdSnapshot())
        } else {
            viewModelScope.launch {
                householdRepository.ensureHouseholdMember(
                    uid = user.uid,
                    email = user.email,
                    displayName = user.displayName
                )
            }
            combine(
                householdRepository.observeAccounts(),
                householdRepository.observeCreditCards(),
                householdRepository.observeInvoices(),
                householdRepository.observeScheduledBills(),
                householdRepository.observeTransactions(),
                householdRepository.observeGoals(),
                householdRepository.observePersonalDebts(),
                householdRepository.observeDebtPeople(),
                householdRepository.observeFiscalReceipts()
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                HouseholdSnapshot(
                    accounts = values[0] as List<Account>,
                    cards = values[1] as List<CreditCard>,
                    invoices = values[2] as List<Invoice>,
                    bills = values[3] as List<ScheduledBill>,
                    transactions = values[4] as List<Transaction>,
                    goals = values[5] as List<Goal>,
                    personalDebts = values[6] as List<PersonalDebt>,
                    debtPeople = values[7] as List<DebtPerson>,
                    fiscalReceipts = values[8] as List<FiscalReceipt>
                )
            }
        }
    }

    private val aiPrefsFlow: Flow<Pair<Boolean, List<String>>> = combine(
        aiSettingsStore.hasCustomApiKeyFlow,
        aiSettingsStore.customCategoriesFlow
    ) { hasKey, categories -> hasKey to categories }

    val uiState: StateFlow<LobsUiState> = combine(
        authRepository.currentUser,
        householdFlow,
        householdRepository.firestoreError,
        controlState,
        aiPrefsFlow
    ) { user, snapshot, firestoreError, ctrl, (hasCustomApiKey, customCategories) ->
        val today = LocalDate.now()
        val selectedMonth = ctrl.selectedMonth
        val nextMonth = selectedMonth.plusMonths(1)
        val endOfMonth = selectedMonth.atEndOfMonth()

        val realGross = BalanceCalculator.calculateRealBalanceGross(snapshot.accounts)
        val realFree = BalanceCalculator.calculateRealBalanceFree(snapshot.accounts, snapshot.goals)
        val projectedEnd = BalanceCalculator.calculateProjectedBalance(
            accounts = snapshot.accounts,
            goals = snapshot.goals,
            bills = snapshot.bills,
            invoices = snapshot.invoices,
            untilDate = endOfMonth
        )
        val nextMonthInvoicesOut = snapshot.invoices
            .filter { it.status != InvoiceStatus.PAID && YearMonth.from(it.dueDate) == nextMonth }
            .sumOf { it.totalCents }
        val nextMonthBillsOut = snapshot.bills
            .filter {
                it.status == BillStatus.PLANNED &&
                    it.direction == MoneyDirection.EXPENSE &&
                    YearMonth.from(it.dueDate) == nextMonth
            }
            .sumOf { it.amountCents }
        val nextMonthBillsIn = snapshot.bills
            .filter {
                it.status == BillStatus.PLANNED &&
                    it.direction == MoneyDirection.INCOME &&
                    YearMonth.from(it.dueDate) == nextMonth
            }
            .sumOf { it.amountCents }

        val curve = BalanceCalculator.buildMonthlyBalanceCurve(
            accounts = snapshot.accounts,
            goals = snapshot.goals,
            bills = snapshot.bills,
            invoices = snapshot.invoices,
            yearMonth = selectedMonth
        )
        val rankedCards = BestCardCalculator.rankCardsForToday(snapshot.cards, today)
        val invoiceProjections = InvoiceProjectionCalculator.projectNextMonths(
            invoices = snapshot.invoices,
            startMonth = YearMonth.from(today),
            monthsCount = 6
        )

        val creditFilterOptions = buildCreditFilterOptions(snapshot.cards.filter { it.isActive })
        val optionsByCardId = creditFilterOptions.groupBy { it.cardId }
        val allOptionKeys = creditFilterOptions.map { it.key }.toSet()
        val effectiveSelectedKeys = ctrl.selectedCreditCardIds ?: allOptionKeys

        val entries = buildTimelineEntries(
            snapshot = snapshot,
            currentMonth = selectedMonth,
            scope = ctrl.timelineScope,
            optionsByCardId = optionsByCardId,
            selectedOptionKeys = effectiveSelectedKeys,
            searchQuery = ctrl.timelineSearchQuery,
            filter = ctrl.timelineFilter
        )
        val creditMonthTotalCents = snapshot.transactions
            .filter {
                if (YearMonth.from(it.date) != selectedMonth ||
                    it.paymentMethod != PaymentMethod.CREDIT_CARD ||
                    it.direction != MoneyDirection.EXPENSE
                ) {
                    false
                } else {
                    val option = resolveCreditOption(it, optionsByCardId)
                    option == null || option.key in effectiveSelectedKeys
                }
            }
            .sumOf { it.amountCents }
        val tagSummaries = buildTagSummaries(snapshot.transactions, selectedMonth)
        val availableTags = buildSet {
            customCategories.forEach { add(it.trim()) }
            snapshot.goals.forEach { add(it.title.trim()) }
            snapshot.transactions.forEach { tx -> tx.tags.forEach { add(it.trim()) } }
            snapshot.bills.forEach { bill -> bill.tags.forEach { add(it.trim()) } }
            snapshot.personalDebts.forEach { debt -> debt.tags.forEach { add(it.trim()) } }
            snapshot.fiscalReceipts.forEach { receipt -> receipt.tags.forEach { add(it.trim()) } }
        }
            .filter { it.isNotEmpty() }
            .sortedBy { it.lowercase() }

        val currentMonth = YearMonth.from(today)
        val categorySummaries = ConsumptionInsightsCalculator.summarizeByCategory(
            receipts = snapshot.fiscalReceipts,
            customCategories = customCategories,
            month = currentMonth
        )
        val monthlyItemRanking = ConsumptionInsightsCalculator.buildMonthlyItemRanking(
            receipts = snapshot.fiscalReceipts,
            month = currentMonth
        )
        val yearlyItemRanking = ConsumptionInsightsCalculator.buildYearlyItemRanking(
            receipts = snapshot.fiscalReceipts,
            year = today.year
        )
        val shoppingSuggestions = ConsumptionInsightsCalculator.buildShoppingSuggestions(
            receipts = snapshot.fiscalReceipts,
            today = today
        )

        LobsUiState(
            authUser = user,
            isAuthChecking = false,
            isAuthLoading = ctrl.isAuthLoading,
            authError = ctrl.authError,
            dataError = firestoreError,
            hideBalances = ctrl.hideBalances,
            accounts = snapshot.accounts,
            cards = snapshot.cards,
            rankedCards = rankedCards,
            invoices = snapshot.invoices,
            invoiceProjections = invoiceProjections,
            bills = snapshot.bills,
            transactions = snapshot.transactions,
            goals = snapshot.goals,
            personalDebts = snapshot.personalDebts,
            debtPeople = snapshot.debtPeople,
            fiscalReceipts = snapshot.fiscalReceipts,
            availableTags = availableTags,
            customCategories = customCategories,
            categorySummaries = categorySummaries,
            monthlyItemRanking = monthlyItemRanking,
            yearlyItemRanking = yearlyItemRanking,
            shoppingSuggestions = shoppingSuggestions,
            receiptDraft = ctrl.receiptDraft,
            isParsingReceipt = ctrl.isParsingReceipt,
            isEnrichingWithAi = ctrl.isEnrichingWithAi,
            hasCustomGeminiApiKey = hasCustomApiKey,
            aiAssistantAnswer = ctrl.aiAssistantAnswer,
            isAskingAiAssistant = ctrl.isAskingAiAssistant,
            receiptError = ctrl.receiptError,
            realBalanceGrossCents = realGross,
            realBalanceFreeCents = realFree,
            projectedMonthEndCents = projectedEnd,
            nextMonthPlannedOutflowCents = nextMonthBillsOut + nextMonthInvoicesOut,
            nextMonthPlannedIncomeCents = nextMonthBillsIn,
            creditMonthTotalCents = creditMonthTotalCents,
            selectedMonth = selectedMonth,
            timelineScope = ctrl.timelineScope,
            creditFilterOptions = creditFilterOptions,
            selectedCreditCardIds = ctrl.selectedCreditCardIds,
            creditGroupMode = ctrl.creditGroupMode,
            balanceCurve = curve,
            timelineEntries = entries,
            tagSummaries = tagSummaries,
            timelineSearchQuery = ctrl.timelineSearchQuery,
            timelineFilter = ctrl.timelineFilter,
            billSearchQuery = ctrl.billSearchQuery,
            billFilter = ctrl.billFilter,
            debtSearchQuery = ctrl.debtSearchQuery,
            debtFilter = ctrl.debtFilter,
            isSubmitting = ctrl.isSubmitting,
            actionMessage = ctrl.actionMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LobsUiState()
    )

    fun signInWithEmail(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            controlState.value = controlState.value.copy(authError = "Preencha e-mail e senha.")
            return
        }
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isAuthLoading = true, authError = null)
            val result = authRepository.signInWithEmail(email, password)
            controlState.value = controlState.value.copy(
                isAuthLoading = false,
                authError = result.exceptionOrNull()?.localizedMessage
            )
        }
    }

    fun registerWithEmail(email: String, password: String) {
        if (email.isBlank() || password.length < 6) {
            controlState.value = controlState.value.copy(
                authError = "Informe um e-mail válido e senha com ao menos 6 caracteres."
            )
            return
        }
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isAuthLoading = true, authError = null)
            val result = authRepository.registerWithEmail(email, password)
            controlState.value = controlState.value.copy(
                isAuthLoading = false,
                authError = result.exceptionOrNull()?.localizedMessage,
                actionMessage = if (result.isSuccess) {
                    "Conta criada! Confirme seu e-mail para liberar o acesso."
                } else null
            )
        }
    }

    fun resendVerificationEmail() {
        viewModelScope.launch {
            val res = authRepository.sendVerificationEmail()
            controlState.value = controlState.value.copy(
                actionMessage = if (res.isSuccess) {
                    "E-mail de verificação reenviado."
                } else {
                    res.exceptionOrNull()?.localizedMessage
                }
            )
        }
    }

    fun reloadUserVerification() {
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isAuthLoading = true, authError = null)
            val res = authRepository.reloadCurrentUser()
            controlState.value = controlState.value.copy(
                isAuthLoading = false,
                authError = res.exceptionOrNull()?.localizedMessage
            )
        }
    }

    fun signOut() {
        authRepository.signOut()
    }

    fun toggleHideBalances() {
        controlState.value = controlState.value.copy(hideBalances = !controlState.value.hideBalances)
    }

    fun previousMonth() {
        controlState.value = controlState.value.copy(
            selectedMonth = controlState.value.selectedMonth.minusMonths(1)
        )
    }

    fun nextMonth() {
        controlState.value = controlState.value.copy(
            selectedMonth = controlState.value.selectedMonth.plusMonths(1)
        )
    }

    fun setTimelineScope(scope: TimelineScope) {
        controlState.value = controlState.value.copy(timelineScope = scope)
    }

    fun setCreditGroupMode(mode: CreditGroupMode) {
        controlState.value = controlState.value.copy(creditGroupMode = mode)
    }

    fun toggleCreditCardSelection(optionKey: String) {
        val allActiveKeys = uiState.value.creditFilterOptions.map { it.key }.toSet()
        val current = controlState.value.selectedCreditCardIds ?: allActiveKeys
        val updated = if (optionKey in current) current - optionKey else current + optionKey
        controlState.value = controlState.value.copy(
            selectedCreditCardIds = if (updated == allActiveKeys) null else updated
        )
    }

    fun toggleInstitutionCardsSelection(institutionName: String) {
        val allActiveKeys = uiState.value.creditFilterOptions.map { it.key }.toSet()
        val instKeys = uiState.value.creditFilterOptions
            .filter { it.institutionName == institutionName }
            .map { it.key }
            .toSet()
        if (instKeys.isEmpty()) return

        val current = controlState.value.selectedCreditCardIds ?: allActiveKeys
        val allInstSelected = instKeys.all { it in current }
        val updated = if (allInstSelected) current - instKeys else current + instKeys
        controlState.value = controlState.value.copy(
            selectedCreditCardIds = if (updated == allActiveKeys) null else updated
        )
    }

    fun selectAllCreditCards() {
        controlState.value = controlState.value.copy(selectedCreditCardIds = null)
    }

    fun setTimelineSearchQuery(query: String) {
        controlState.value = controlState.value.copy(timelineSearchQuery = query)
    }

    fun setTimelineFilter(filter: TimelineFilter) {
        controlState.value = controlState.value.copy(timelineFilter = filter)
    }

    fun setBillSearchQuery(query: String) {
        controlState.value = controlState.value.copy(billSearchQuery = query)
    }

    fun setBillFilter(filter: BillFilter) {
        controlState.value = controlState.value.copy(billFilter = filter)
    }

    fun setDebtSearchQuery(query: String) {
        controlState.value = controlState.value.copy(debtSearchQuery = query)
    }

    fun setDebtFilter(filter: DebtFilter) {
        controlState.value = controlState.value.copy(debtFilter = filter)
    }

    fun clearActionMessage() {
        controlState.value = controlState.value.copy(actionMessage = null)
    }

    fun addAccount(
        name: String,
        institutionName: String,
        type: AccountType,
        balanceCents: Long,
        includeInRealBalance: Boolean
    ) {
        val uid = authRepository.getCurrentUserSnapshot()?.uid ?: return
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.addAccount(
                name = name,
                institutionName = institutionName,
                type = type,
                ownerUid = uid,
                balanceCents = balanceCents,
                includeInRealBalance = includeInRealBalance
            )
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Conta salva." else res.exceptionOrNull()?.localizedMessage
            )
        }
    }

    fun addCreditCard(
        name: String,
        institutionName: String,
        lastFourDigits: String?,
        closingDay: Int,
        dueDay: Int,
        limitCents: Long
    ) {
        val uid = authRepository.getCurrentUserSnapshot()?.uid ?: return
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.addCreditCard(
                name = name,
                institutionName = institutionName,
                lastFourDigits = lastFourDigits,
                ownerUid = uid,
                closingDay = closingDay,
                dueDay = dueDay,
                limitCents = limitCents
            )
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Cartão salvo." else res.exceptionOrNull()?.localizedMessage
            )
        }
    }

    fun addGoal(
        title: String,
        targetCents: Long,
        currentCents: Long,
        deductFromFreeBalance: Boolean
    ) {
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.addGoal(
                title = title,
                targetCents = targetCents,
                currentCents = currentCents,
                deductFromFreeBalance = deductFromFreeBalance
            )
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Meta/Reserva criada." else res.exceptionOrNull()?.localizedMessage
            )
        }
    }

    fun saveQuickExpenseOrIncome(
        title: String,
        direction: MoneyDirection,
        paymentMethod: PaymentMethod,
        amountCents: Long,
        date: LocalDate,
        accountId: String?,
        card: CreditCard?,
        tags: List<String>,
        onSuccess: () -> Unit
    ) {
        val uid = authRepository.getCurrentUserSnapshot()?.uid ?: return
        val currentInvoices = uiState.value.invoices
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.addQuickTransaction(
                title = title,
                direction = direction,
                paymentMethod = paymentMethod,
                amountCents = amountCents,
                date = date,
                accountId = accountId,
                card = card,
                existingInvoices = currentInvoices,
                tags = tags,
                createdByUid = uid
            )
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Lançamento salvo." else res.exceptionOrNull()?.localizedMessage
            )
            if (res.isSuccess) onSuccess()
        }
    }

    fun saveQuickBill(
        title: String,
        direction: MoneyDirection,
        amountCents: Long,
        dueDate: LocalDate,
        accountId: String?,
        barcode: String?,
        recurrenceRule: RecurrenceRule,
        installmentTotal: Int?,
        tags: List<String>,
        onSuccess: () -> Unit
    ) {
        val uid = authRepository.getCurrentUserSnapshot()?.uid ?: return
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.addScheduledBill(
                title = title,
                direction = direction,
                amountCents = amountCents,
                dueDate = dueDate,
                accountId = accountId,
                barcode = barcode,
                recurrenceRule = recurrenceRule,
                installmentTotal = installmentTotal,
                tags = tags,
                createdByUid = uid
            )
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Boleto/previsão salvo." else res.exceptionOrNull()?.localizedMessage
            )
            if (res.isSuccess) onSuccess()
        }
    }

    fun markBillAsPaid(bill: ScheduledBill, accountId: String) {
        val uid = authRepository.getCurrentUserSnapshot()?.uid ?: return
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.markBillAsPaid(
                bill = bill,
                accountId = accountId,
                paidByUid = uid
            )
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Boleto marcado como pago." else res.exceptionOrNull()?.localizedMessage
            )
        }
    }

    fun updateTransactionTags(transactionId: String, tags: List<String>) {
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.updateTransactionTags(
                transactionId = transactionId,
                tags = tags
            )
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Tags atualizadas." else res.exceptionOrNull()?.localizedMessage
            )
        }
    }

    fun addPersonalDebt(
        personName: String,
        title: String,
        direction: DebtDirection,
        amountCents: Long,
        expectedDate: LocalDate?,
        tags: List<String>,
        notes: String?,
        linkedTransactionId: String?,
        onSuccess: () -> Unit = {}
    ) {
        val uid = authRepository.getCurrentUserSnapshot()?.uid ?: return
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.addPersonalDebt(
                personName = personName,
                title = title,
                direction = direction,
                amountCents = amountCents,
                expectedDate = expectedDate,
                tags = tags,
                notes = notes,
                linkedTransactionId = linkedTransactionId,
                createdByUid = uid
            )
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Acerto registrado." else res.exceptionOrNull()?.localizedMessage
            )
            if (res.isSuccess) onSuccess()
        }
    }

    fun settlePersonalDebt(
        debt: PersonalDebt,
        settleAmountCents: Long,
        accountId: String?,
        recordInAccount: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        val uid = authRepository.getCurrentUserSnapshot()?.uid ?: return
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.settlePersonalDebt(
                debt = debt,
                settleAmountCents = settleAmountCents,
                accountId = accountId,
                recordInAccount = recordInAccount,
                settledByUid = uid
            )
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Acerto abatido." else res.exceptionOrNull()?.localizedMessage
            )
            if (res.isSuccess) onSuccess()
        }
    }

    fun deletePersonalDebt(debtId: String) {
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.deletePersonalDebt(debtId)
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Acerto removido." else res.exceptionOrNull()?.localizedMessage
            )
        }
    }

    fun addDebtPerson(
        name: String,
        notes: String?,
        onSuccess: () -> Unit = {}
    ) {
        val uid = authRepository.getCurrentUserSnapshot()?.uid ?: return
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.addDebtPerson(
                name = name,
                notes = notes,
                createdByUid = uid
            )
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Pessoa cadastrada." else res.exceptionOrNull()?.localizedMessage
            )
            if (res.isSuccess) onSuccess()
        }
    }

    fun deleteDebtPerson(personId: String) {
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.deleteDebtPerson(personId)
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                actionMessage = if (res.isSuccess) "Pessoa removida." else res.exceptionOrNull()?.localizedMessage
            )
        }
    }

    fun processScannedReceiptQr(rawQr: String) {
        viewModelScope.launch {
            controlState.value = controlState.value.copy(
                isParsingReceipt = true,
                isEnrichingWithAi = false,
                receiptError = null,
                receiptDraft = ParsedReceiptDraft(rawQrContent = rawQr)
            )
            val parsed = receiptFetcher.fetchAndParse(rawQr)
            controlState.value = controlState.value.copy(
                isParsingReceipt = false,
                receiptDraft = parsed
            )
            if (parsed.items.isNotEmpty() || !parsed.merchantName.isNullOrBlank()) {
                enrichDraftWithAiInternal(parsed, showFailureFeedback = false)
            }
        }
    }

    fun openManualReceiptEntry() {
        controlState.value = controlState.value.copy(
            isParsingReceipt = false,
            isEnrichingWithAi = false,
            receiptError = null,
            receiptDraft = ParsedReceiptDraft(
                sourceType = ReceiptSourceType.MANUAL_LINK,
                rawQrContent = ""
            )
        )
    }

    fun clearReceiptDraft() {
        controlState.value = controlState.value.copy(
            isParsingReceipt = false,
            isEnrichingWithAi = false,
            receiptError = null,
            receiptDraft = null
        )
    }

    fun enrichCurrentReceiptWithAi(merchantName: String, totalCents: Long?) {
        val current = controlState.value.receiptDraft ?: return
        val seeded = current.copy(
            merchantName = merchantName.trim().ifEmpty { current.merchantName },
            totalCents = totalCents?.takeIf { it > 0L } ?: current.totalCents
        )
        viewModelScope.launch {
            enrichDraftWithAiInternal(seeded, showFailureFeedback = true)
        }
    }

    fun analyzeReceiptPhoto(bitmap: Bitmap) {
        viewModelScope.launch {
            val baseDraft = controlState.value.receiptDraft
            val workingDraft = if (baseDraft != null && baseDraft.rawQrContent.isNotBlank()) {
                baseDraft.copy(enrichmentNote = null)
            } else {
                ParsedReceiptDraft(
                    sourceType = ReceiptSourceType.MANUAL_LINK,
                    rawQrContent = "Foto de cupom (Gemini AI)"
                )
            }
            controlState.value = controlState.value.copy(
                isParsingReceipt = true,
                isEnrichingWithAi = true,
                receiptError = null,
                receiptDraft = workingDraft
            )
            val snapState = uiState.value
            val candidates = buildCandidateTransactions(
                referenceDate = workingDraft.issueDate ?: LocalDate.now(),
                transactions = snapState.transactions
            )
            val res = receiptAiService.extractReceiptFromBitmap(
                bitmap = bitmap,
                existingTags = snapState.availableTags,
                goalTitles = snapState.goals.map { it.title },
                candidateTransactions = candidates
            )
            val active = controlState.value.receiptDraft
            if (active != null && active.rawQrContent == workingDraft.rawQrContent) {
                res.onSuccess { ai ->
                    val merged = ReceiptAiResponseParser.mergeEnrichmentIntoDraft(workingDraft, ai)
                    controlState.value = controlState.value.copy(
                        isParsingReceipt = false,
                        isEnrichingWithAi = false,
                        receiptDraft = merged,
                        actionMessage = "Cupom lido via ${ai.modelUsed.ifBlank { "Gemini" }}."
                    )
                }.onFailure { err ->
                    controlState.value = controlState.value.copy(
                        isParsingReceipt = false,
                        isEnrichingWithAi = false,
                        receiptDraft = workingDraft.copy(
                            enrichmentNote = "IA não conseguiu ler a foto (${err.localizedMessage ?: "verifique sua chave/conexão em Análises"}). Você pode preencher os campos manualmente."
                        )
                    )
                }
            } else {
                controlState.value = controlState.value.copy(
                    isParsingReceipt = false,
                    isEnrichingWithAi = false
                )
            }
        }
    }

    fun saveGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            val clean = apiKey.trim()
            aiSettingsStore.saveCustomApiKey(clean)
            controlState.value = controlState.value.copy(
                actionMessage = if (clean.isEmpty()) {
                    "Chave do AI Studio removida."
                } else {
                    "Chave do AI Studio salva apenas neste aparelho."
                }
            )
        }
    }

    fun clearGeminiApiKey() {
        viewModelScope.launch {
            aiSettingsStore.clearCustomApiKey()
            controlState.value = controlState.value.copy(
                actionMessage = "Chave removida. Usando Firebase AI Logic padrão."
            )
        }
    }

    fun testGeminiConnection() {
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isEnrichingWithAi = true)
            val res = receiptAiService.testConnection()
            controlState.value = controlState.value.copy(
                isEnrichingWithAi = false,
                actionMessage = res.getOrElse { err ->
                    "Falha na IA: ${err.localizedMessage ?: "verifique a chave ou o Firebase Console."}"
                }
            )
        }
    }

    fun addCustomCategory(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            aiSettingsStore.addCustomCategory(clean)
            controlState.value = controlState.value.copy(
                actionMessage = "Categoria '$clean' adicionada."
            )
        }
    }

    fun removeCustomCategory(name: String) {
        viewModelScope.launch {
            aiSettingsStore.removeCustomCategory(name)
        }
    }

    fun askAiAssistant(question: String) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            controlState.value = controlState.value.copy(
                isAskingAiAssistant = true,
                aiAssistantAnswer = null
            )
            val state = uiState.value
            val res = receiptAiService.askConsumptionAssistant(
                question = clean,
                receipts = state.fiscalReceipts,
                transactions = state.transactions,
                categories = state.customCategories,
                suggestions = state.shoppingSuggestions
            )
            controlState.value = controlState.value.copy(
                isAskingAiAssistant = false,
                aiAssistantAnswer = res.getOrElse { err ->
                    "Não consegui consultar o Gemini agora: ${err.localizedMessage ?: "verifique sua conexão ou chave em Análises."}"
                }
            )
        }
    }

    fun clearAiAssistantAnswer() {
        controlState.value = controlState.value.copy(
            isAskingAiAssistant = false,
            aiAssistantAnswer = null
        )
    }

    private suspend fun enrichDraftWithAiInternal(
        targetDraft: ParsedReceiptDraft,
        showFailureFeedback: Boolean
    ) {
        controlState.value = controlState.value.copy(isEnrichingWithAi = true)
        val snapState = uiState.value
        val candidates = buildCandidateTransactions(targetDraft.issueDate, snapState.transactions)
        val result = receiptAiService.enrichParsedReceipt(
            draft = targetDraft,
            existingTags = snapState.availableTags,
            goalTitles = snapState.goals.map { it.title },
            candidateTransactions = candidates
        )
        val currentDraft = controlState.value.receiptDraft
        if (currentDraft != null && currentDraft.rawQrContent == targetDraft.rawQrContent) {
            result.onSuccess { ai ->
                val merged = ReceiptAiResponseParser.mergeEnrichmentIntoDraft(currentDraft, ai)
                controlState.value = controlState.value.copy(
                    isEnrichingWithAi = false,
                    receiptDraft = merged
                )
            }.onFailure { err ->
                controlState.value = controlState.value.copy(
                    isEnrichingWithAi = false,
                    actionMessage = if (showFailureFeedback) {
                        err.localizedMessage ?: "Não foi possível consultar o Gemini agora."
                    } else {
                        controlState.value.actionMessage
                    }
                )
            }
        } else {
            controlState.value = controlState.value.copy(isEnrichingWithAi = false)
        }
    }

    private fun buildCandidateTransactions(
        referenceDate: LocalDate?,
        transactions: List<Transaction>
    ): List<Transaction> {
        val ref = referenceDate ?: LocalDate.now()
        val expenses = transactions.filter { it.direction == MoneyDirection.EXPENSE }
        val nearby = expenses
            .filter { abs(ChronoUnit.DAYS.between(it.date, ref)) <= 7L }
            .sortedBy { abs(ChronoUnit.DAYS.between(it.date, ref)) }
        return if (nearby.isNotEmpty()) nearby.take(15) else expenses.take(15)
    }

    fun saveFiscalReceipt(
        draft: ParsedReceiptDraft,
        merchantName: String,
        totalCents: Long,
        issueDate: LocalDate,
        tags: List<String>,
        linkedTransaction: Transaction?,
        createTransaction: Boolean,
        paymentMethod: PaymentMethod,
        accountId: String?,
        card: CreditCard?,
        onSuccess: () -> Unit = {}
    ) {
        val uid = authRepository.getCurrentUserSnapshot()?.uid ?: return
        val currentInvoices = uiState.value.invoices
        viewModelScope.launch {
            controlState.value = controlState.value.copy(isSubmitting = true)
            val res = householdRepository.saveFiscalReceipt(
                accessKey = draft.accessKey,
                sourceType = draft.sourceType,
                rawQrContent = draft.rawQrContent,
                merchantName = merchantName,
                merchantCnpj = draft.merchantCnpj,
                issueDate = issueDate,
                totalCents = totalCents,
                items = draft.items,
                tags = tags,
                linkedTransaction = linkedTransaction,
                createTransaction = createTransaction,
                paymentMethod = paymentMethod,
                accountId = accountId,
                card = card,
                existingInvoices = currentInvoices,
                createdByUid = uid
            )
            controlState.value = controlState.value.copy(
                isSubmitting = false,
                receiptDraft = if (res.isSuccess) null else controlState.value.receiptDraft,
                actionMessage = if (res.isSuccess) "Nota fiscal salva e enriquecida." else res.exceptionOrNull()?.localizedMessage
            )
            if (res.isSuccess) onSuccess()
        }
    }

    private fun buildCreditFilterOptions(activeCards: List<CreditCard>): List<CreditFilterOption> {
        val result = mutableListOf<CreditFilterOption>()
        for (card in activeCards) {
            val inst = card.institutionName.ifBlank { "Outros" }
            if (card.subCards.isEmpty()) {
                val digits = card.lastFourDigits?.let { " ••$it" }.orEmpty()
                result.add(
                    CreditFilterOption(
                        key = card.id,
                        cardId = card.id,
                        institutionName = inst,
                        label = "${card.name}$digits",
                        subtitle = "Fecha dia ${card.closingDay} • Vence dia ${card.dueDay}",
                        digitsSet = null
                    )
                )
            } else {
                val groupedSubs = linkedMapOf<String, MutableList<String>>()
                for (sub in card.subCards) {
                    groupedSubs.getOrPut(sub.label) { mutableListOf() }.add(sub.lastFourDigits)
                }
                groupedSubs.forEach { (subLabel, digitsList) ->
                    val digitsText = digitsList.joinToString(" / ") { "••$it" }
                    result.add(
                        CreditFilterOption(
                            key = "${card.id}::$subLabel",
                            cardId = card.id,
                            institutionName = inst,
                            label = "${card.name} $subLabel",
                            subtitle = "$digitsText • Vence dia ${card.dueDay}",
                            digitsSet = digitsList.toSet()
                        )
                    )
                }
            }
        }
        return result
    }

    private fun resolveCreditOption(
        tx: Transaction,
        optionsByCardId: Map<String, List<CreditFilterOption>>
    ): CreditFilterOption? {
        val options = optionsByCardId[tx.cardId] ?: return null
        if (options.size == 1 && options[0].digitsSet == null) {
            return options[0]
        }
        val subDigits = tx.subCardLastFour
        return options.firstOrNull { opt ->
            subDigits != null && opt.digitsSet?.contains(subDigits) == true
        } ?: options.firstOrNull()
    }

    private fun buildTimelineEntries(
        snapshot: HouseholdSnapshot,
        currentMonth: YearMonth,
        scope: TimelineScope,
        optionsByCardId: Map<String, List<CreditFilterOption>>,
        selectedOptionKeys: Set<String>,
        searchQuery: String,
        filter: TimelineFilter
    ): List<TimelineEntry> {
        val accountMap = snapshot.accounts.associateBy { it.id }
        val cardMap = snapshot.cards.associateBy { it.id }
        val q = searchQuery.trim().lowercase()

        if (scope == TimelineScope.CREDIT) {
            return snapshot.transactions
                .filter {
                    if (YearMonth.from(it.date) != currentMonth || it.paymentMethod != PaymentMethod.CREDIT_CARD) {
                        false
                    } else {
                        val option = resolveCreditOption(it, optionsByCardId)
                        option == null || option.key in selectedOptionKeys
                    }
                }
                .map { tx ->
                    val card = cardMap[tx.cardId]
                    val option = resolveCreditOption(tx, optionsByCardId)
                    val cardLabel = option?.label
                        ?: card?.let { c -> "${c.name}${c.lastFourDigits?.let { " ••$it" }.orEmpty()}" }
                        ?: "Crédito"
                    val subDigits = tx.subCardLastFour?.let { "••$it" }
                    val dueDate = card?.let {
                        BestCardCalculator.evaluateCard(it, tx.date).targetDueDate
                    } ?: tx.date
                    val tagText = tx.tags.joinToString(" • ")
                    val institutionName = option?.institutionName
                        ?: card?.institutionName?.ifBlank { "Outros" }
                        ?: "Cartão"
                    val category = tx.tags.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: "Outros"
                    TimelineEntry(
                        id = "tx_${tx.id}",
                        date = tx.date,
                        title = tx.title,
                        subtitle = listOfNotNull(cardLabel, subDigits, tagText.takeIf { it.isNotBlank() }).joinToString(" • "),
                        amountCents = tx.amountCents,
                        direction = tx.direction,
                        isPlanned = false,
                        isCreditInvoice = true,
                        statusLabel = if (tx.direction == MoneyDirection.TRANSFER) "Pagamento/Estorno" else "Crédito",
                        transactionId = tx.id,
                        tags = tx.tags,
                        cardId = tx.cardId,
                        cardLabel = cardLabel,
                        institutionName = institutionName,
                        category = category,
                        dueDate = dueDate
                    )
                }
                .filter { entry ->
                    if (q.isEmpty()) true
                    else entry.title.lowercase().contains(q) || entry.subtitle.lowercase().contains(q)
                }
                .sortedByDescending { it.date }
        }

        val billEntries = snapshot.bills
            .filter { YearMonth.from(it.dueDate) == currentMonth && it.status == BillStatus.PLANNED }
            .map { bill ->
                val accName = bill.accountId?.let { accountMap[it]?.name } ?: "Conta a definir"
                val tagText = bill.tags.joinToString(" • ")
                TimelineEntry(
                    id = "bill_${bill.id}",
                    date = bill.dueDate,
                    title = bill.title,
                    subtitle = listOf(accName, tagText).filter { it.isNotBlank() }.joinToString(" • "),
                    amountCents = bill.amountCents,
                    direction = bill.direction,
                    isPlanned = true,
                    isCreditInvoice = false,
                    statusLabel = "Previsto"
                )
            }

        val invoiceEntries = snapshot.invoices
            .filter { YearMonth.from(it.dueDate) == currentMonth && it.status != InvoiceStatus.PAID && it.totalCents > 0L }
            .map { invoice ->
                val cardName = cardMap[invoice.cardId]?.name ?: "Cartão"
                TimelineEntry(
                    id = "inv_${invoice.id}",
                    date = invoice.dueDate,
                    title = "Fatura $cardName",
                    subtitle = "Vencimento da fatura",
                    amountCents = invoice.totalCents,
                    direction = MoneyDirection.EXPENSE,
                    isPlanned = true,
                    isCreditInvoice = true,
                    statusLabel = if (invoice.status == InvoiceStatus.CLOSED) "Fatura fechada" else "Fatura aberta"
                )
            }

        val txEntries = snapshot.transactions
            .filter { YearMonth.from(it.date) == currentMonth && it.paymentMethod != PaymentMethod.CREDIT_CARD }
            .map { tx ->
                val origin = accountMap[tx.accountId]?.name ?: "Caixa"
                val tagText = tx.tags.joinToString(" • ")
                TimelineEntry(
                    id = "tx_${tx.id}",
                    date = tx.date,
                    title = tx.title,
                    subtitle = listOf(origin, tagText).filter { it.isNotBlank() }.joinToString(" • "),
                    amountCents = tx.amountCents,
                    direction = tx.direction,
                    isPlanned = false,
                    isCreditInvoice = false,
                    statusLabel = if (tx.direction == MoneyDirection.TRANSFER) "Transferência" else "Realizado",
                    transactionId = tx.id,
                    tags = tx.tags
                )
            }

        return (billEntries + invoiceEntries + txEntries)
            .filter { entry ->
                when (filter) {
                    TimelineFilter.ALL -> true
                    TimelineFilter.PENDING -> entry.isPlanned
                    TimelineFilter.INCOME -> entry.direction == MoneyDirection.INCOME
                }
            }
            .filter { entry ->
                if (q.isEmpty()) true
                else entry.title.lowercase().contains(q) || entry.subtitle.lowercase().contains(q)
            }
            .sortedWith(compareBy<TimelineEntry> { it.date }.thenByDescending { it.isPlanned })
    }

    private fun buildTagSummaries(
        transactions: List<Transaction>,
        currentMonth: YearMonth
    ): List<TagExpenseSummary> {
        val previousMonth = currentMonth.minusMonths(1)
        val expenses = transactions.filter { it.direction == MoneyDirection.EXPENSE }

        val currentByTag = mutableMapOf<String, Long>()
        val prevByTag = mutableMapOf<String, Long>()

        for (tx in expenses) {
            val ym = YearMonth.from(tx.date)
            if (ym != currentMonth && ym != previousMonth) continue
            val effectiveTags = tx.tags.ifEmpty { listOf("Sem tag") }
            for (tag in effectiveTags) {
                if (ym == currentMonth) {
                    currentByTag[tag] = (currentByTag[tag] ?: 0L) + tx.amountCents
                } else {
                    prevByTag[tag] = (prevByTag[tag] ?: 0L) + tx.amountCents
                }
            }
        }

        val allTags = (currentByTag.keys + prevByTag.keys).distinct()
        return allTags.map { tag ->
            TagExpenseSummary(
                tag = tag,
                currentMonthCents = currentByTag[tag] ?: 0L,
                previousMonthCents = prevByTag[tag] ?: 0L
            )
        }.sortedByDescending { it.currentMonthCents }
    }
}
