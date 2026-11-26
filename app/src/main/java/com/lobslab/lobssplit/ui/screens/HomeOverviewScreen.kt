package com.lobslab.lobssplit.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lobslab.lobssplit.core.ui.theme.LobsColors
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.core.util.CurrencyFormatter
import com.lobslab.lobssplit.domain.calculator.CategoryConsumptionSummary
import com.lobslab.lobssplit.domain.calculator.ConsumptionInsightsCalculator
import com.lobslab.lobssplit.domain.calculator.RankTrend
import com.lobslab.lobssplit.domain.calculator.RankedItemInsight
import com.lobslab.lobssplit.domain.calculator.ShoppingListSuggestion
import com.lobslab.lobssplit.domain.model.BillStatus
import com.lobslab.lobssplit.domain.model.DebtStatus
import com.lobslab.lobssplit.ui.LobsUiState
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class HomeSubView {
    OVERVIEW,
    RANKING,
    SHOPPING_LIST
}

private enum class RankingPeriod(val label: String) {
    MONTH("Este mês"),
    YEAR("Ano inteiro")
}

private val homeMonthFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("pt-BR"))

@Composable
fun HomeOverviewScreen(
    uiState: LobsUiState,
    onScanReceiptQr: () -> Unit,
    onOpenReceiptPhotoOrManual: () -> Unit,
    onAddCustomCategory: (String) -> Unit,
    onOpenCardsTab: () -> Unit,
    onOpenDebtsTab: () -> Unit,
    onAskAiForShoppingList: () -> Unit
) {
    var subView by remember { mutableStateOf(HomeSubView.OVERVIEW) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = subView != HomeSubView.OVERVIEW) {
        subView = HomeSubView.OVERVIEW
    }

    when (subView) {
        HomeSubView.OVERVIEW -> {
            HomeOverviewContent(
                uiState = uiState,
                onScanReceiptQr = onScanReceiptQr,
                onOpenReceiptPhotoOrManual = onOpenReceiptPhotoOrManual,
                onOpenAddCategory = { showAddCategoryDialog = true },
                onOpenRanking = { subView = HomeSubView.RANKING },
                onOpenShoppingList = { subView = HomeSubView.SHOPPING_LIST },
                onOpenCardsTab = onOpenCardsTab,
                onOpenDebtsTab = onOpenDebtsTab
            )
        }

        HomeSubView.RANKING -> {
            ItemRankingSecondaryScreen(
                uiState = uiState,
                onBack = { subView = HomeSubView.OVERVIEW }
            )
        }

        HomeSubView.SHOPPING_LIST -> {
            ShoppingListSecondaryScreen(
                suggestions = uiState.shoppingSuggestions,
                masked = uiState.hideBalances,
                onBack = { subView = HomeSubView.OVERVIEW },
                onAskAiForShoppingList = onAskAiForShoppingList
            )
        }
    }

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            onDismiss = { showAddCategoryDialog = false },
            onSave = { name ->
                onAddCustomCategory(name)
                showAddCategoryDialog = false
            }
        )
    }
}

@Composable
private fun HomeOverviewContent(
    uiState: LobsUiState,
    onScanReceiptQr: () -> Unit,
    onOpenReceiptPhotoOrManual: () -> Unit,
    onOpenAddCategory: () -> Unit,
    onOpenRanking: () -> Unit,
    onOpenShoppingList: () -> Unit,
    onOpenCardsTab: () -> Unit,
    onOpenDebtsTab: () -> Unit
) {
    val currentMonth = YearMonth.now()
    val monthLabel = currentMonth.format(homeMonthFormatter).replaceFirstChar { it.uppercase() }
    val monthReceipts = remember(uiState.fiscalReceipts, currentMonth) {
        uiState.fiscalReceipts.filter { YearMonth.from(it.issueDate) == currentMonth }
    }
    val monthReceiptsTotalCents = monthReceipts.sumOf { it.totalCents }
    val bestCard = uiState.rankedCards.firstOrNull()
    val openDebtsCount = uiState.personalDebts.count { it.status == DebtStatus.OPEN }
    val pendingBillsCount = uiState.bills.count { it.status == BillStatus.PLANNED }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusXl),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Saldo Real Livre",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.mutedForeground
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = CurrencyFormatter.formatBrl(
                                    uiState.realBalanceFreeCents,
                                    masked = uiState.hideBalances
                                ),
                                style = LobsTextStyles.DisplayBalance,
                                color = if (uiState.realBalanceFreeCents >= 0L) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    LobsTheme.colors.dangerText
                                }
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = RdsShapes.BorderWidth,
                        color = LobsTheme.colors.border
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Cartão • $monthLabel",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.mutedForeground
                            )
                            Text(
                                text = CurrencyFormatter.formatBrl(
                                    uiState.creditMonthTotalCents,
                                    masked = uiState.hideBalances
                                ),
                                style = LobsTextStyles.HeadlineSection,
                                color = LobsTheme.colors.credit
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Notas no mês",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.mutedForeground
                            )
                            Text(
                                text = if (monthReceipts.isEmpty()) {
                                    "0 notas"
                                } else {
                                    "${monthReceipts.size} • ${
                                        CurrencyFormatter.formatBrl(
                                            monthReceiptsTotalCents,
                                            masked = uiState.hideBalances
                                        )
                                    }"
                                },
                                style = LobsTextStyles.AmountRow,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Categorias de Consumo",
                    style = LobsTextStyles.TitleCard,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(onClick = onOpenAddCategory) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Nova")
                }
            }
        }

        item {
            CategoriesFlashPreviewCard(
                summaries = uiState.categorySummaries,
                masked = uiState.hideBalances
            )
        }

        item {
            RankingPreviewCard(
                topItems = uiState.monthlyItemRanking.take(3),
                masked = uiState.hideBalances,
                onClick = onOpenRanking
            )
        }

        item {
            ShoppingListPreviewCard(
                suggestions = uiState.shoppingSuggestions,
                masked = uiState.hideBalances,
                onClick = onOpenShoppingList
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(RdsShapes.RadiusXl))
                        .clickable(onClick = onOpenCardsTab),
                    shape = RoundedCornerShape(RdsShapes.RadiusXl),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Melhor Cartão Hoje",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                        Text(
                            text = bestCard?.card?.name ?: "Cadastre um cartão",
                            style = LobsTextStyles.TitleCard,
                            color = LobsTheme.colors.success,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = bestCard?.let { "${it.daysUntilPayment}d para pagar" } ?: "Ver cartões e caixa",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(RdsShapes.RadiusXl))
                        .clickable(onClick = onOpenDebtsTab),
                    shape = RoundedCornerShape(RdsShapes.RadiusXl),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Acertos & Boletos",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                        Text(
                            text = "${openDebtsCount + pendingBillsCount} pendente(s)",
                            style = LobsTextStyles.TitleCard,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$openDebtsCount acertos • $pendingBillsCount boletos",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoriesFlashPreviewCard(
    summaries: List<CategoryConsumptionSummary>,
    masked: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (summaries.isEmpty()) {
                Text(
                    text = "Crie categorias como Mercado, Delivery ou Restaurante para acompanhar seus hábitos.",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
            } else {
                summaries.take(6).forEachIndexed { idx, summary ->
                    val accent = LobsColors.CategoricalCharts[idx % LobsColors.CategoricalCharts.size]
                    val fraction = (summary.sharePercent / 100f).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(accent, CircleShape)
                                )
                                Text(
                                    text = summary.category,
                                    style = LobsTextStyles.BodyItem,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (summary.receiptCount > 0) {
                                    Text(
                                        text = "${summary.receiptCount} nota(s)",
                                        style = LobsTextStyles.CaptionMeta,
                                        color = LobsTheme.colors.mutedForeground
                                    )
                                }
                            }
                            Text(
                                text = CurrencyFormatter.formatBrl(summary.totalCents, masked = masked),
                                style = LobsTextStyles.AmountRow,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .background(LobsTheme.colors.muted, RoundedCornerShape(3.dp))
                        ) {
                            if (fraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction = fraction.coerceAtLeast(0.04f))
                                        .height(6.dp)
                                        .background(accent, RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankingPreviewCard(
    topItems: List<RankedItemInsight>,
    masked: Boolean,
    onClick: () -> Unit
) {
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
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = LobsTheme.colors.warning,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Ranking de Itens do Mês",
                        style = LobsTextStyles.TitleCard,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Abrir ranking completo",
                    tint = LobsTheme.colors.mutedForeground
                )
            }

            if (topItems.isEmpty()) {
                Text(
                    text = "Escaneie notas fiscais para ver os itens mais comprados e como sobem ou descem no ranking ao longo do ano.",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
            } else {
                topItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "#${item.rank}",
                                style = LobsTextStyles.AmountRow,
                                color = LobsTheme.colors.warning
                            )
                            Text(
                                text = item.displayName,
                                style = LobsTextStyles.BodyItem,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            RankTrendBadge(item)
                        }
                        Text(
                            text = "${item.purchaseCount}x • ${CurrencyFormatter.formatBrl(item.totalCents, masked = masked)}",
                            style = LobsTextStyles.CaptionMeta.copy(fontFeatureSettings = "tnum"),
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShoppingListPreviewCard(
    suggestions: List<ShoppingListSuggestion>,
    masked: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RdsShapes.RadiusXl))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = LobsTheme.colors.aiSurface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.aiTextLow.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(LobsTheme.colors.aiTextHigh.copy(alpha = 0.1f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingCart,
                        contentDescription = null,
                        tint = LobsTheme.colors.aiTextHigh,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Lista de Compras & Frequência",
                        style = LobsTextStyles.TitleCard,
                        color = LobsTheme.colors.aiTextHigh
                    )
                    Text(
                        text = if (suggestions.isEmpty()) {
                            "Toque para ver sugestões ou pedir uma lista à IA"
                        } else {
                            val totalEst = suggestions.sumOf { it.estimatedPriceCents }
                            "${suggestions.size} item(ns) para repor • ~${CurrencyFormatter.formatBrl(totalEst, masked = masked)}"
                        },
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.aiTextLow
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Abrir lista de compras",
                tint = LobsTheme.colors.aiTextHigh
            )
        }
    }
}

@Composable
private fun ItemRankingSecondaryScreen(
    uiState: LobsUiState,
    onBack: () -> Unit
) {
    var period by remember { mutableStateOf(RankingPeriod.MONTH) }
    var byValue by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }

    val items = remember(uiState.fiscalReceipts, period, byValue) {
        when (period) {
            RankingPeriod.MONTH -> ConsumptionInsightsCalculator.buildMonthlyItemRanking(
                receipts = uiState.fiscalReceipts,
                month = YearMonth.from(today),
                byValue = byValue
            )
            RankingPeriod.YEAR -> ConsumptionInsightsCalculator.buildYearlyItemRanking(
                receipts = uiState.fiscalReceipts,
                year = today.year,
                byValue = byValue
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar ao Início")
                }
                Column {
                    Text(
                        text = "Ranking de Itens",
                        style = LobsTextStyles.HeadlineSection,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Posição comparada com o período anterior",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    RankingPeriod.entries.forEachIndexed { index, p ->
                        SegmentedButton(
                            selected = period == p,
                            onClick = { period = p },
                            shape = SegmentedButtonDefaults.itemShape(index, RankingPeriod.entries.size)
                        ) {
                            Text(p.label)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !byValue,
                        onClick = { byValue = false },
                        label = { Text("Por Frequência") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                    FilterChip(
                        selected = byValue,
                        onClick = { byValue = true },
                        label = { Text("Por Valor (R$)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }

        if (items.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusXl),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                ) {
                    Text(
                        text = "Nenhum item de nota fiscal registrado neste período ainda.",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            itemsIndexed(items, key = { _, item -> item.canonicalName }) { _, item ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusLg),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "#${item.rank}",
                                style = LobsTextStyles.TitleCard.copy(fontFeatureSettings = "tnum"),
                                color = if (item.rank <= 3) LobsTheme.colors.warning else LobsTheme.colors.mutedForeground
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.displayName,
                                        style = LobsTextStyles.BodyItem,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    RankTrendBadge(item)
                                }
                                val cadence = item.averageIntervalDays?.let { " • a cada ~${it}d" }.orEmpty()
                                Text(
                                    text = "${item.purchaseCount} compra(s)$cadence",
                                    style = LobsTextStyles.CaptionMeta,
                                    color = LobsTheme.colors.mutedForeground
                                )
                            }
                        }
                        Text(
                            text = CurrencyFormatter.formatBrl(item.totalCents, masked = uiState.hideBalances),
                            style = LobsTextStyles.AmountRow,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShoppingListSecondaryScreen(
    suggestions: List<ShoppingListSuggestion>,
    masked: Boolean,
    onBack: () -> Unit,
    onAskAiForShoppingList: () -> Unit
) {
    var checkedItems by remember { mutableStateOf(setOf<String>()) }
    val estimatedRemainingCents = suggestions
        .filter { it.itemName !in checkedItems }
        .sumOf { it.estimatedPriceCents }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar ao Início")
                }
                Column {
                    Text(
                        text = "Lista de Compras",
                        style = LobsTextStyles.HeadlineSection,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Baseada na frequência das suas notas fiscais",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
            }
        }

        item {
            Button(
                onClick = onAskAiForShoppingList,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(RdsShapes.RadiusLg),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LobsTheme.colors.aiTextHigh,
                    contentColor = LobsTheme.colors.aiSurface
                )
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" Pedir lista organizada ao Gemini")
            }
        }

        if (suggestions.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusXl),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                ) {
                    Text(
                        text = "Assim que um mesmo item aparecer em 2 ou mais notas fiscais, o app calcula o ciclo de reposição e monta sua lista automaticamente.",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            item {
                Text(
                    text = "Estimativa restante: ${CurrencyFormatter.formatBrl(estimatedRemainingCents, masked = masked)}",
                    style = LobsTextStyles.AmountRow,
                    color = LobsTheme.colors.credit
                )
            }
            items(suggestions, key = { it.itemName }) { item ->
                val isChecked = item.itemName in checkedItems
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(RdsShapes.RadiusLg))
                        .clickable {
                            checkedItems = if (isChecked) checkedItems - item.itemName else checkedItems + item.itemName
                        },
                    shape = RoundedCornerShape(RdsShapes.RadiusLg),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    checkedItems = if (checked) checkedItems + item.itemName else checkedItems - item.itemName
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.itemName,
                                    style = LobsTextStyles.BodyItem,
                                    textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (isChecked) LobsTheme.colors.mutedForeground else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${item.urgencyLabel} • a cada ~${item.averageIntervalDays}d (última há ${item.daysSinceLastPurchase}d)",
                                    style = LobsTextStyles.CaptionMeta,
                                    color = LobsTheme.colors.mutedForeground
                                )
                            }
                        }
                        Text(
                            text = CurrencyFormatter.formatBrl(item.estimatedPriceCents, masked = masked),
                            style = LobsTextStyles.AmountRow,
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankTrendBadge(item: RankedItemInsight) {
    val (label, bg, fg) = when (item.trend) {
        RankTrend.UP -> Triple("↑${item.rankDelta}", LobsTheme.colors.successContainer, LobsTheme.colors.success)
        RankTrend.DOWN -> Triple("↓${-item.rankDelta}", LobsTheme.colors.dangerContainer, LobsTheme.colors.dangerText)
        RankTrend.SAME -> Triple("=", LobsTheme.colors.muted, LobsTheme.colors.mutedForeground)
        RankTrend.NEW -> Triple("Novo", LobsTheme.colors.creditContainer, LobsTheme.colors.credit)
    }
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(RdsShapes.RadiusSm))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = LobsTextStyles.CaptionMeta,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova Categoria de Consumo") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Ex: Mercado, Delivery, Restaurante") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim()) },
                enabled = name.isNotBlank()
            ) {
                Text("Criar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
