package com.lobslab.lobssplit.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.core.util.CurrencyFormatter
import com.lobslab.lobssplit.domain.calculator.DailyProjectedBalance
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.ui.CreditGroupMode
import com.lobslab.lobssplit.ui.LobsUiState
import com.lobslab.lobssplit.ui.TimelineEntry
import com.lobslab.lobssplit.ui.TimelineFilter
import com.lobslab.lobssplit.ui.TimelineScope
import com.lobslab.lobssplit.ui.components.BankBrandStyle
import com.lobslab.lobssplit.ui.components.BankLogoBadge
import com.lobslab.lobssplit.ui.components.CardTreeSelectField
import com.lobslab.lobssplit.ui.components.CardTreeSelectSheet
import com.lobslab.lobssplit.ui.components.EditTransactionTagsSheet
import com.lobslab.lobssplit.ui.components.rememberBankBrand
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val ALL_CATEGORIES_KEY = "__ALL_CATEGORIES__"
private val ptBrShortDate = DateTimeFormatter.ofPattern("dd MMM", Locale.forLanguageTag("pt-BR"))
private val ptBrMonthYear = DateTimeFormatter.ofPattern("MMM yyyy", Locale.forLanguageTag("pt-BR"))

@Composable
fun TimelineScreen(
    uiState: LobsUiState,
    onScopeChange: (TimelineScope) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (TimelineFilter) -> Unit,
    onCreditGroupModeChange: (CreditGroupMode) -> Unit,
    onToggleCreditCard: (String) -> Unit,
    onToggleInstitutionCards: (String) -> Unit,
    onSelectAllCreditCards: () -> Unit,
    onUpdateTransactionTags: (String, List<String>) -> Unit,
    onCreateDebtFromEntry: (TimelineEntry) -> Unit
) {
    var showCardTreeSheet by remember { mutableStateOf(false) }
    var editingTagsEntry by remember { mutableStateOf<TimelineEntry?>(null) }
    var focusedCardLabel by remember { mutableStateOf<String?>(null) }
    var focusedCategory by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(
        uiState.selectedMonth,
        uiState.timelineScope,
        uiState.creditGroupMode,
        uiState.selectedCreditCardIds
    ) {
        focusedCardLabel = null
        focusedCategory = null
    }

    val curveByDate = uiState.balanceCurve.associateBy { it.date }
    val groupedByDate = uiState.timelineEntries.groupBy { it.date }
    val bestCard = uiState.rankedCards.firstOrNull()
    val isCheckingScope = uiState.timelineScope == TimelineScope.CHECKING
    val isByCardFocused = !isCheckingScope &&
        uiState.creditGroupMode == CreditGroupMode.BY_CARD &&
        focusedCardLabel != null

    BackHandler(enabled = isByCardFocused) {
        if (focusedCategory != null) {
            focusedCategory = null
        } else {
            focusedCardLabel = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TimelineScope.entries.forEachIndexed { index, scope ->
                    SegmentedButton(
                        selected = uiState.timelineScope == scope,
                        onClick = { onScopeChange(scope) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = TimelineScope.entries.size
                        )
                    ) {
                        Text(scope.label, maxLines = 1)
                    }
                }
            }
        }

        item {
            MonthSelectorBar(
                selectedMonth = uiState.selectedMonth,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth
            )
        }

        if (isCheckingScope) {
            item {
                BalanceHeaderCard(
                    realFreeCents = uiState.realBalanceFreeCents,
                    realGrossCents = uiState.realBalanceGrossCents,
                    projectedMonthEndCents = uiState.projectedMonthEndCents,
                    nextMonthOutflowCents = uiState.nextMonthPlannedOutflowCents,
                    nextMonthIncomeCents = uiState.nextMonthPlannedIncomeCents,
                    selectedMonth = uiState.selectedMonth,
                    masked = uiState.hideBalances
                )
            }

            item {
                ProjectedBalanceCurveCard(
                    curve = uiState.balanceCurve,
                    masked = uiState.hideBalances
                )
            }
        } else if (!isByCardFocused) {
            item {
                CreditMonthSummaryCard(
                    creditTotalCents = uiState.creditMonthTotalCents,
                    entriesCount = uiState.timelineEntries.size,
                    selectedMonth = uiState.selectedMonth,
                    masked = uiState.hideBalances
                )
            }

            if (bestCard != null) {
                item {
                    BestCardBanner(
                        cardName = bestCard.card.name,
                        lastFour = bestCard.card.lastFourDigits,
                        daysUntilPayment = bestCard.daysUntilPayment
                    )
                }
            }

            item {
                CardTreeSelectField(
                    options = uiState.creditFilterOptions,
                    selectedOptionKeys = uiState.selectedCreditCardIds,
                    onClick = { showCardTreeSheet = true }
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = uiState.timelineSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            when {
                                isCheckingScope -> "Buscar na conta corrente..."
                                isByCardFocused -> "Buscar em ${focusedCardLabel}..."
                                else -> "Buscar compras no crédito..."
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                )
                if (isCheckingScope) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TimelineFilter.entries) { filter ->
                            FilterChip(
                                selected = uiState.timelineFilter == filter,
                                onClick = { onFilterChange(filter) },
                                label = { Text(filter.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CreditGroupMode.entries) { mode ->
                            FilterChip(
                                selected = uiState.creditGroupMode == mode,
                                onClick = { onCreditGroupModeChange(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            }
        }

        if (uiState.timelineEntries.isEmpty() && !isByCardFocused) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusXl),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isCheckingScope) {
                                "Nenhuma movimentação de conta corrente neste mês"
                            } else {
                                "Nenhuma compra no cartão de crédito neste filtro"
                            },
                            style = LobsTextStyles.TitleCard,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Use o botão + para registrar novos lançamentos ou ajuste os filtros acima.",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                }
            }
        } else if (isCheckingScope) {
            groupedByDate.forEach { (date, itemsForDate) ->
                item(key = "header_$date") {
                    val dayBalance = curveByDate[date]?.projectedBalanceCents
                    DayHeaderRow(
                        date = date,
                        projectedDayBalanceCents = dayBalance,
                        masked = uiState.hideBalances
                    )
                }
                item(key = "group_$date") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(RdsShapes.RadiusLg),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                    ) {
                        Column {
                            itemsForDate.forEachIndexed { idx, entry ->
                                TimelineItemRow(
                                    entry = entry,
                                    masked = uiState.hideBalances,
                                    onClick = entry.transactionId?.let { { editingTagsEntry = entry } }
                                )
                                if (idx < itemsForDate.lastIndex) {
                                    HorizontalDivider(
                                        thickness = RdsShapes.BorderWidth,
                                        color = LobsTheme.colors.border
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (uiState.creditGroupMode == CreditGroupMode.BY_DUE_DATE) {
            val creditGroups = uiState.timelineEntries
                .groupBy { it.dueDate ?: it.date }
                .toSortedMap()
                .entries
                .map { (due, items) ->
                    Triple(
                        "due_$due",
                        "Vencimento ${due.format(ptBrShortDate)}",
                        items
                    )
                }

            creditGroups.forEach { (key, headerTitle, groupItems) ->
                val groupSubtotalCents = groupItems.expenseTotalCents()

                item(key = "credit_header_$key") {
                    CreditGroupHeaderRow(
                        title = headerTitle,
                        subtotalCents = groupSubtotalCents,
                        count = groupItems.size,
                        masked = uiState.hideBalances
                    )
                }
                item(key = "credit_group_$key") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(RdsShapes.RadiusLg),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                    ) {
                        Column {
                            groupItems.forEachIndexed { idx, entry ->
                                TimelineItemRow(
                                    entry = entry,
                                    masked = uiState.hideBalances,
                                    onClick = entry.transactionId?.let { { editingTagsEntry = entry } }
                                )
                                if (idx < groupItems.lastIndex) {
                                    HorizontalDivider(
                                        thickness = RdsShapes.BorderWidth,
                                        color = LobsTheme.colors.border
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val activeCardLabel = focusedCardLabel
            val activeCategory = focusedCategory

            if (activeCardLabel == null) {
                val totalCreditExpensesCents = uiState.timelineEntries.expenseTotalCents()
                val cardSummaries = uiState.timelineEntries
                    .groupBy { it.cardLabel ?: "Cartão" }
                    .entries
                    .sortedWith(
                        compareBy<Map.Entry<String, List<TimelineEntry>>> { (_, items) ->
                            items.mapNotNull { it.dueDate }.minOrNull() ?: LocalDate.MAX
                        }.thenByDescending { (_, items) ->
                            items.expenseTotalCents()
                        }
                    )

                items(
                    items = cardSummaries,
                    key = { (label, _) -> "card_summary_$label" }
                ) { (label, cardItems) ->
                    val subtotalCents = cardItems.expenseTotalCents()
                    val share = if (totalCreditExpensesCents > 0L) {
                        (subtotalCents.toFloat() / totalCreditExpensesCents.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val institution = cardItems
                        .firstOrNull { !it.institutionName.isNullOrBlank() }
                        ?.institutionName
                        ?: "Cartão"
                    val brand = rememberBankBrand(institution)
                    val earliestDue = cardItems.mapNotNull { it.dueDate }.minOrNull()
                    val categoryGroups = cardItems
                        .groupBy { it.category }
                        .entries
                        .sortedByDescending { it.value.expenseTotalCents() }

                    CreditCardSummaryCard(
                        cardLabel = label,
                        institutionName = institution,
                        brand = brand,
                        dueDate = earliestDue,
                        subtotalCents = subtotalCents,
                        share = share,
                        entriesCount = cardItems.size,
                        topCategories = categoryGroups.take(3).map { (cat, items) ->
                            cat to items.expenseTotalCents()
                        },
                        extraCategoriesCount = (categoryGroups.size - 3).coerceAtLeast(0),
                        masked = uiState.hideBalances,
                        onClick = {
                            focusedCardLabel = label
                            focusedCategory = null
                        }
                    )
                }
            } else if (activeCategory == null) {
                val cardEntries = uiState.timelineEntries
                    .filter { (it.cardLabel ?: "Cartão") == activeCardLabel }
                val cardSubtotalCents = cardEntries.expenseTotalCents()
                val institution = cardEntries
                    .firstOrNull { !it.institutionName.isNullOrBlank() }
                    ?.institutionName
                    ?: "Cartão"
                val earliestDue = cardEntries.mapNotNull { it.dueDate }.minOrNull()
                val subtitle = buildString {
                    append(institution)
                    append(" • ")
                    append("${cardEntries.size} lançamento(s)")
                    if (earliestDue != null) {
                        append(" • Vence ${earliestDue.format(ptBrShortDate)}")
                    }
                }

                item(key = "focused_card_header") {
                    val brand = rememberBankBrand(institution)
                    FocusedDrillDownHeader(
                        breadcrumb = "Cartões",
                        title = activeCardLabel,
                        subtitle = subtitle,
                        brand = brand,
                        subtotalCents = cardSubtotalCents,
                        masked = uiState.hideBalances,
                        actionLabel = if (cardEntries.isNotEmpty()) "Ver tudo cronológico" else null,
                        onActionClick = { focusedCategory = ALL_CATEGORIES_KEY },
                        onBack = { focusedCardLabel = null }
                    )
                }

                if (cardEntries.isEmpty()) {
                    item(key = "focused_card_empty") {
                        FocusedEmptyCard("Nenhuma compra encontrada neste filtro para $activeCardLabel.")
                    }
                } else {
                    val categoryGroups = cardEntries
                        .groupBy { it.category }
                        .entries
                        .sortedByDescending { it.value.expenseTotalCents() }

                    item(key = "focused_categories_title") {
                        Text(
                            text = "Categorias (${categoryGroups.size})",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    item(key = "focused_categories_list") {
                        val brand = rememberBankBrand(institution)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(RdsShapes.RadiusLg),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                        ) {
                            Column {
                                categoryGroups.forEachIndexed { idx, (categoryName, catItems) ->
                                    val catSubtotalCents = catItems.expenseTotalCents()
                                    val share = if (cardSubtotalCents > 0L) {
                                        (catSubtotalCents.toFloat() / cardSubtotalCents.toFloat()).coerceIn(0f, 1f)
                                    } else 0f

                                    CategoryBreakdownRow(
                                        categoryName = categoryName,
                                        count = catItems.size,
                                        subtotalCents = catSubtotalCents,
                                        share = share,
                                        accentColor = brand.accent,
                                        masked = uiState.hideBalances,
                                        onClick = { focusedCategory = categoryName }
                                    )
                                    if (idx < categoryGroups.lastIndex) {
                                        HorizontalDivider(
                                            thickness = RdsShapes.BorderWidth,
                                            color = LobsTheme.colors.border
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val cardEntries = uiState.timelineEntries
                    .filter { (it.cardLabel ?: "Cartão") == activeCardLabel }
                val institution = cardEntries
                    .firstOrNull { !it.institutionName.isNullOrBlank() }
                    ?.institutionName
                    ?: "Cartão"
                val chronologicalEntries = if (activeCategory == ALL_CATEGORIES_KEY) {
                    cardEntries
                } else {
                    cardEntries.filter { it.category == activeCategory }
                }
                val focusedSubtotalCents = chronologicalEntries.expenseTotalCents()
                val headerTitle = if (activeCategory == ALL_CATEGORIES_KEY) {
                    "Extrato cronológico"
                } else {
                    activeCategory
                }

                item(key = "focused_category_header") {
                    val brand = rememberBankBrand(institution)
                    FocusedDrillDownHeader(
                        breadcrumb = activeCardLabel,
                        title = headerTitle,
                        subtitle = "${chronologicalEntries.size} lançamento(s)",
                        brand = brand,
                        subtotalCents = focusedSubtotalCents,
                        masked = uiState.hideBalances,
                        actionLabel = null,
                        onActionClick = null,
                        onBack = { focusedCategory = null }
                    )
                }

                if (chronologicalEntries.isEmpty()) {
                    item(key = "focused_category_empty") {
                        FocusedEmptyCard("Nenhum lançamento encontrado nesta categoria.")
                    }
                } else {
                    val entriesByDate = chronologicalEntries
                        .groupBy { it.date }
                        .toSortedMap(compareByDescending { it })

                    entriesByDate.forEach { (date, dayItems) ->
                        val daySubtotalCents = dayItems.expenseTotalCents()

                        item(key = "credit_chrono_header_$date") {
                            CreditGroupHeaderRow(
                                title = formatRelativeShortDate(date),
                                subtotalCents = daySubtotalCents,
                                count = dayItems.size,
                                masked = uiState.hideBalances
                            )
                        }
                        item(key = "credit_chrono_group_$date") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(RdsShapes.RadiusLg),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                            ) {
                                Column {
                                    dayItems.forEachIndexed { idx, entry ->
                                        TimelineItemRow(
                                            entry = entry,
                                            masked = uiState.hideBalances,
                                            onClick = entry.transactionId?.let { { editingTagsEntry = entry } }
                                        )
                                        if (idx < dayItems.lastIndex) {
                                            HorizontalDivider(
                                                thickness = RdsShapes.BorderWidth,
                                                color = LobsTheme.colors.border
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCardTreeSheet) {
        CardTreeSelectSheet(
            options = uiState.creditFilterOptions,
            selectedOptionKeys = uiState.selectedCreditCardIds,
            onToggleOption = onToggleCreditCard,
            onToggleInstitution = onToggleInstitutionCards,
            onSelectAll = onSelectAllCreditCards,
            onDismiss = { showCardTreeSheet = false }
        )
    }

    val activeTagEntry = editingTagsEntry
    if (activeTagEntry != null) {
        EditTransactionTagsSheet(
            entry = activeTagEntry,
            goals = uiState.goals,
            availableTags = uiState.availableTags,
            masked = uiState.hideBalances,
            isSubmitting = uiState.isSubmitting,
            onDismiss = { editingTagsEntry = null },
            onSaveTags = { txId, tags ->
                onUpdateTransactionTags(txId, tags)
                editingTagsEntry = null
            },
            onCreateDebtFromEntry = { clickedEntry ->
                editingTagsEntry = null
                onCreateDebtFromEntry(clickedEntry)
            }
        )
    }
}

@Composable
private fun MonthSelectorBar(
    selectedMonth: YearMonth,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusLg),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPreviousMonth) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Mês anterior"
                )
            }
            Text(
                text = selectedMonth.format(ptBrMonthYear).replaceFirstChar { it.uppercase() },
                style = LobsTextStyles.TitleCard,
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(onClick = onNextMonth) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Próximo mês"
                )
            }
        }
    }
}

@Composable
private fun BalanceHeaderCard(
    realFreeCents: Long,
    realGrossCents: Long,
    projectedMonthEndCents: Long,
    nextMonthOutflowCents: Long,
    nextMonthIncomeCents: Long,
    selectedMonth: YearMonth,
    masked: Boolean
) {
    val projectedColor = if (projectedMonthEndCents >= 0L) {
        LobsTheme.colors.success
    } else {
        LobsTheme.colors.dangerText
    }
    val reservedCents = (realGrossCents - realFreeCents).coerceAtLeast(0L)
    val nextMonthLabel = selectedMonth.plusMonths(1).format(ptBrMonthYear)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Saldo Real Livre",
                style = LobsTextStyles.CaptionMeta,
                color = LobsTheme.colors.mutedForeground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = CurrencyFormatter.formatBrl(realFreeCents, masked = masked),
                style = LobsTextStyles.DisplayBalance,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (reservedCents > 0L) {
                Text(
                    text = "Bruto ${CurrencyFormatter.formatBrl(realGrossCents, masked = masked)} • Reservas ${CurrencyFormatter.formatBrl(reservedCents, masked = masked)}",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = RdsShapes.BorderWidth, color = LobsTheme.colors.border)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saldo Projetado (${selectedMonth.format(ptBrMonthYear)})",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                Text(
                    text = CurrencyFormatter.formatBrl(projectedMonthEndCents, masked = masked),
                    style = LobsTextStyles.HeadlineSection,
                    color = projectedColor
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Previsto $nextMonthLabel (boletos + faturas)",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                val summaryText = buildString {
                    append(CurrencyFormatter.formatBrl(-nextMonthOutflowCents, masked = masked))
                    if (nextMonthIncomeCents > 0L) {
                        append(" / ")
                        append(CurrencyFormatter.formatBrl(nextMonthIncomeCents, showPositiveSign = true, masked = masked))
                    }
                }
                Text(
                    text = summaryText,
                    style = LobsTextStyles.AmountRow,
                    color = LobsTheme.colors.credit
                )
            }
        }
    }
}

@Composable
private fun CreditMonthSummaryCard(
    creditTotalCents: Long,
    entriesCount: Int,
    selectedMonth: YearMonth,
    masked: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = LobsTheme.colors.creditContainer,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.credit.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Gastos no crédito (${selectedMonth.format(ptBrMonthYear)})",
                style = LobsTextStyles.CaptionMeta,
                color = LobsTheme.colors.credit
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = CurrencyFormatter.formatBrl(creditTotalCents, masked = masked),
                style = LobsTextStyles.DisplayBalance,
                color = LobsTheme.colors.credit
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$entriesCount lançamento(s) nos cartões • Não desconta do Saldo Real na hora",
                style = LobsTextStyles.CaptionMeta,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun BestCardBanner(
    cardName: String,
    lastFour: String?,
    daysUntilPayment: Int
) {
    val suffix = if (lastFour != null) " (••$lastFour)" else ""
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusLg),
        color = LobsTheme.colors.successContainer,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.success.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CreditCard,
                contentDescription = null,
                tint = LobsTheme.colors.success,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "Melhor Cartão Hoje: $cardName$suffix",
                    style = LobsTextStyles.BodyItem,
                    color = LobsTheme.colors.success
                )
                Text(
                    text = "Comprando hoje você paga só em $daysUntilPayment dias",
                    style = LobsTextStyles.CaptionMeta,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ProjectedBalanceCurveCard(
    curve: List<DailyProjectedBalance>,
    masked: Boolean
) {
    val lineColor = LobsTheme.colors.success
    val dangerColor = LobsTheme.colors.danger
    val gridColor = LobsTheme.colors.border
    val hasNegativeDay = curve.any { it.isNegative }
    val minCents = curve.minOfOrNull { it.projectedBalanceCents } ?: 0L

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Curva de Saldo Projetado",
                    style = LobsTextStyles.TitleCard,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (hasNegativeDay) {
                        "Mín: ${CurrencyFormatter.formatBrl(minCents, masked = masked)}"
                    } else {
                        "Mês no azul"
                    },
                    style = LobsTextStyles.CaptionMeta,
                    color = if (hasNegativeDay) LobsTheme.colors.dangerText else LobsTheme.colors.success
                )
            }

            if (curve.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val values = curve.map { it.projectedBalanceCents.toFloat() }
                    val minVal = minOf(values.min(), 0f)
                    val maxVal = maxOf(values.max(), 0f)
                    val span = (maxVal - minVal).takeIf { it > 0f } ?: 1f

                    fun yFor(value: Float): Float {
                        val normalized = (value - minVal) / span
                        return size.height - (normalized * (size.height - 16f) + 8f)
                    }

                    val zeroY = yFor(0f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, zeroY),
                        end = Offset(size.width, zeroY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    val stepX = size.width / (curve.size - 1).coerceAtLeast(1)
                    val path = Path()
                    curve.forEachIndexed { index, point ->
                        val x = index * stepX
                        val y = yFor(point.projectedBalanceCents.toFloat())
                        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }

                    drawPath(
                        path = path,
                        color = if (hasNegativeDay) dangerColor else lineColor,
                        style = Stroke(width = 5f, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditGroupHeaderRow(
    title: String,
    subtotalCents: Long,
    count: Int,
    masked: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$title ($count)",
            style = LobsTextStyles.CaptionMeta,
            color = LobsTheme.colors.mutedForeground
        )
        Text(
            text = CurrencyFormatter.formatBrl(subtotalCents, masked = masked),
            style = LobsTextStyles.AmountRow,
            color = LobsTheme.colors.credit
        )
    }
}

@Composable
private fun DayHeaderRow(
    date: LocalDate,
    projectedDayBalanceCents: Long?,
    masked: Boolean
) {
    val dateLabel = formatRelativeShortDate(date)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = dateLabel,
            style = LobsTextStyles.CaptionMeta,
            color = LobsTheme.colors.mutedForeground
        )
        if (projectedDayBalanceCents != null) {
            Text(
                text = "Saldo dia: ${CurrencyFormatter.formatBrl(projectedDayBalanceCents, masked = masked)}",
                style = LobsTextStyles.CaptionMeta,
                color = if (projectedDayBalanceCents < 0L) {
                    LobsTheme.colors.dangerText
                } else {
                    LobsTheme.colors.mutedForeground
                }
            )
        }
    }
}

@Composable
private fun CreditCardSummaryCard(
    cardLabel: String,
    institutionName: String,
    brand: BankBrandStyle,
    dueDate: LocalDate?,
    subtotalCents: Long,
    share: Float,
    entriesCount: Int,
    topCategories: List<Pair<String, Long>>,
    extraCategoriesCount: Int,
    masked: Boolean,
    onClick: () -> Unit
) {
    val sharePercent = (share * 100f).roundToInt()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RdsShapes.RadiusXl))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    BankLogoBadge(brand = brand)
                    Box(
                        modifier = Modifier
                            .background(
                                color = brand.container,
                                shape = RoundedCornerShape(RdsShapes.RadiusSm)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = institutionName,
                            style = LobsTextStyles.CaptionMeta,
                            color = brand.accent
                        )
                    }
                    if (dueDate != null) {
                        Text(
                            text = "Vence ${dueDate.format(ptBrShortDate)}",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Ver categorias de $cardLabel",
                    tint = LobsTheme.colors.mutedForeground,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = cardLabel,
                        style = LobsTextStyles.TitleCard,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$entriesCount lançamento(s)",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.formatBrl(subtotalCents, masked = masked),
                        style = LobsTextStyles.HeadlineSection,
                        color = brand.accent
                    )
                    Text(
                        text = "$sharePercent% do total",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
            }

            ProportionalShareBar(
                share = share,
                hasValue = subtotalCents > 0L,
                height = 6.dp,
                accentColor = brand.accent
            )

            if (topCategories.isNotEmpty()) {
                HorizontalDivider(
                    thickness = RdsShapes.BorderWidth,
                    color = LobsTheme.colors.border
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    topCategories.forEach { (categoryName, categoryTotalCents) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(brand.accent, CircleShape)
                                )
                                Text(
                                    text = categoryName,
                                    style = LobsTextStyles.CaptionMeta,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = CurrencyFormatter.formatBrl(categoryTotalCents, masked = masked),
                                style = LobsTextStyles.CaptionMeta.copy(fontFeatureSettings = "tnum"),
                                color = LobsTheme.colors.mutedForeground
                            )
                        }
                    }
                    if (extraCategoriesCount > 0) {
                        Text(
                            text = "+$extraCategoriesCount categoria(s) • Toque para explorar",
                            style = LobsTextStyles.CaptionMeta,
                            color = brand.accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusedDrillDownHeader(
    breadcrumb: String,
    title: String,
    subtitle: String,
    brand: BankBrandStyle,
    subtotalCents: Long,
    masked: Boolean,
    actionLabel: String?,
    onActionClick: (() -> Unit)?,
    onBack: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(RdsShapes.RadiusSm))
                        .clickable(onClick = onBack)
                        .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Voltar para $breadcrumb",
                        tint = brand.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = breadcrumb,
                        style = LobsTextStyles.CaptionMeta,
                        color = brand.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (actionLabel != null && onActionClick != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(RdsShapes.RadiusSm))
                            .background(brand.container)
                            .clickable(onClick = onActionClick)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = actionLabel,
                            style = LobsTextStyles.CaptionMeta,
                            color = brand.accent
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BankLogoBadge(brand = brand, size = 26.dp)
                Text(
                    text = title,
                    style = LobsTextStyles.TitleCard,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = subtitle,
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = CurrencyFormatter.formatBrl(subtotalCents, masked = masked),
                    style = LobsTextStyles.HeadlineSection,
                    color = brand.accent
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdownRow(
    categoryName: String,
    count: Int,
    subtotalCents: Long,
    share: Float,
    accentColor: Color,
    masked: Boolean,
    onClick: () -> Unit
) {
    val sharePercent = (share * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = categoryName,
                    style = LobsTextStyles.BodyItem,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$count lançamento(s) • $sharePercent%",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = CurrencyFormatter.formatBrl(subtotalCents, masked = masked),
                    style = LobsTextStyles.AmountRow,
                    color = accentColor
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Ver lançamentos de $categoryName",
                    tint = LobsTheme.colors.mutedForeground,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        ProportionalShareBar(
            share = share,
            hasValue = subtotalCents > 0L,
            height = 5.dp,
            accentColor = accentColor
        )
    }
}

@Composable
private fun FocusedEmptyCard(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusLg),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Text(
            text = message,
            style = LobsTextStyles.CaptionMeta,
            color = LobsTheme.colors.mutedForeground,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun ProportionalShareBar(
    share: Float,
    hasValue: Boolean,
    height: Dp,
    accentColor: Color = LobsTheme.colors.credit
) {
    val fillFraction = if (hasValue) share.coerceIn(0.03f, 1f) else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(LobsTheme.colors.muted)
    ) {
        if (fillFraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = fillFraction)
                    .height(height)
                    .clip(RoundedCornerShape(height / 2))
                    .background(accentColor)
            )
        }
    }
}

private fun List<TimelineEntry>.expenseTotalCents(): Long =
    filter { it.direction == MoneyDirection.EXPENSE }.sumOf { it.amountCents }

private fun formatRelativeShortDate(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Hoje • ${date.format(ptBrShortDate)}"
        today.plusDays(1) -> "Amanhã • ${date.format(ptBrShortDate)}"
        else -> date.format(ptBrShortDate)
    }
}

@Composable
private fun TimelineItemRow(
    entry: TimelineEntry,
    masked: Boolean,
    onClick: (() -> Unit)? = null
) {
    val dotColor = when {
        entry.isCreditInvoice -> LobsTheme.colors.credit
        entry.direction == MoneyDirection.INCOME -> LobsTheme.colors.success
        entry.direction == MoneyDirection.TRANSFER -> LobsTheme.colors.mutedForeground
        entry.isPlanned -> LobsTheme.colors.warning
        else -> LobsTheme.colors.danger
    }
    val amountColor = when {
        entry.isCreditInvoice -> LobsTheme.colors.credit
        entry.direction == MoneyDirection.INCOME -> LobsTheme.colors.success
        entry.direction == MoneyDirection.TRANSFER -> LobsTheme.colors.mutedForeground
        else -> MaterialTheme.colorScheme.onSurface
    }
    val signedAmount = when (entry.direction) {
        MoneyDirection.INCOME -> entry.amountCents
        MoneyDirection.EXPENSE -> -entry.amountCents
        MoneyDirection.TRANSFER -> entry.amountCents
    }
    val rowModifier = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color = dotColor, shape = CircleShape)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = LobsTextStyles.BodyItem,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (entry.subtitle.isNotBlank()) {
                Text(
                    text = entry.subtitle,
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = CurrencyFormatter.formatBrl(
                    amountCents = signedAmount,
                    showPositiveSign = entry.direction == MoneyDirection.INCOME,
                    masked = masked
                ),
                style = LobsTextStyles.AmountRow,
                color = amountColor
            )
            Text(
                text = entry.statusLabel,
                style = LobsTextStyles.CaptionMeta,
                color = LobsTheme.colors.mutedForeground
            )
        }
    }
}
