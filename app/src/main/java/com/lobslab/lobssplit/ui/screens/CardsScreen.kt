package com.lobslab.lobssplit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.core.util.CurrencyFormatter
import com.lobslab.lobssplit.domain.calculator.CardPurchaseEvaluation
import com.lobslab.lobssplit.domain.calculator.CardPurchaseWindowStatus
import com.lobslab.lobssplit.domain.calculator.MonthlyInvoiceProjection
import com.lobslab.lobssplit.domain.model.Invoice
import com.lobslab.lobssplit.domain.model.InvoiceStatus
import com.lobslab.lobssplit.ui.LobsUiState
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthYearFormatter = DateTimeFormatter.ofPattern("MMM/yy", Locale.forLanguageTag("pt-BR"))

@Composable
fun CardsScreen(
    uiState: LobsUiState,
    onAddCard: (
        name: String,
        institutionName: String,
        lastFourDigits: String?,
        closingDay: Int,
        dueDay: Int,
        limitCents: Long
    ) -> Unit
) {
    var showAddCardDialog by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val bestCard = uiState.rankedCards.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
            InvoiceProjectionCard(
                projections = uiState.invoiceProjections,
                masked = uiState.hideBalances
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cartões do Casal",
                    style = LobsTextStyles.TitleCard,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedButton(
                    onClick = { showAddCardDialog = true },
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(" Novo cartão")
                }
            }
        }

        if (uiState.rankedCards.isEmpty()) {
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
                            text = "Nenhum cartão cadastrado",
                            style = LobsTextStyles.TitleCard
                        )
                        Text(
                            text = "Adicione seus cartões com dia de fechamento e vencimento para ver o Melhor Cartão Hoje.",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                }
            }
        } else {
            items(uiState.rankedCards, key = { it.card.id }) { evaluation ->
                val upcomingInvoices = uiState.invoices
                    .filter {
                        it.cardId == evaluation.card.id &&
                            it.status != InvoiceStatus.PAID &&
                            !it.dueDate.isBefore(today)
                    }
                    .sortedBy { it.dueDate }
                CreditCardItem(
                    evaluation = evaluation,
                    nextInvoice = upcomingInvoices.firstOrNull(),
                    followingInvoice = upcomingInvoices.getOrNull(1),
                    masked = uiState.hideBalances
                )
            }
        }
    }

    if (showAddCardDialog) {
        AddCardDialog(
            onDismiss = { showAddCardDialog = false },
            onSave = { name, bank, digits, closing, due, limitCents ->
                onAddCard(name, bank, digits, closing, due, limitCents)
                showAddCardDialog = false
            }
        )
    }
}

@Composable
private fun InvoiceProjectionCard(
    projections: List<MonthlyInvoiceProjection>,
    masked: Boolean
) {
    val maxTotal = (projections.maxOfOrNull { it.totalCents } ?: 0L).coerceAtLeast(1L)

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
            Text(
                text = "Projeção de Faturas (6 meses)",
                style = LobsTextStyles.TitleCard,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                projections.forEach { monthProj ->
                    val ratio = (monthProj.totalCents.toFloat() / maxTotal.toFloat()).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = if (monthProj.totalCents == 0L) "-" else CurrencyFormatter.formatBrl(monthProj.totalCents, masked = masked),
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((60.dp * ratio).coerceAtLeast(6.dp))
                                .background(
                                    color = if (monthProj.totalCents > 0L) LobsTheme.colors.credit else LobsTheme.colors.muted,
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                                )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = monthProj.yearMonth.format(monthYearFormatter),
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditCardItem(
    evaluation: CardPurchaseEvaluation,
    nextInvoice: Invoice?,
    followingInvoice: Invoice?,
    masked: Boolean
) {
    val card = evaluation.card
    val (statusLabel, badgeBg, badgeFg) = when (evaluation.status) {
        CardPurchaseWindowStatus.BEST_DAY -> Triple(
            "Melhor Data",
            LobsTheme.colors.successContainer,
            LobsTheme.colors.success
        )
        CardPurchaseWindowStatus.CLOSING_SOON -> Triple(
            "Fecha em ${evaluation.daysUntilClosing}d",
            LobsTheme.colors.warningContainer,
            LobsTheme.colors.warning
        )
        CardPurchaseWindowStatus.OPEN -> Triple(
            "Aberto (${evaluation.daysUntilPayment}d p/ pagar)",
            LobsTheme.colors.creditContainer,
            LobsTheme.colors.credit
        )
    }

    val nextAmountCents = nextInvoice?.totalCents ?: 0L
    val nextLabel = nextInvoice?.let {
        val ym = YearMonth.parse(it.monthKey).format(monthYearFormatter)
        "Próxima fatura ($ym)"
    } ?: "Fatura atual"

    val limitProgress = if (card.limitCents > 0L) {
        (nextAmountCents.toFloat() / card.limitCents.toFloat()).coerceIn(0f, 1f)
    } else 0f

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
                Column {
                    val digits = if (card.lastFourDigits != null) " ••${card.lastFourDigits}" else ""
                    Text(
                        text = "${card.name}$digits",
                        style = LobsTextStyles.TitleCard,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${card.institutionName} • Fecha dia ${card.closingDay} • Vence dia ${card.dueDay}",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
                Surface(
                    shape = RoundedCornerShape(RdsShapes.RadiusSm),
                    color = badgeBg
                ) {
                    Text(
                        text = statusLabel,
                        style = LobsTextStyles.CaptionMeta,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$nextLabel: ${CurrencyFormatter.formatBrl(nextAmountCents, masked = masked)}",
                    style = LobsTextStyles.AmountRow,
                    color = LobsTheme.colors.credit
                )
                Text(
                    text = "Limite ${CurrencyFormatter.formatBrl(card.limitCents, masked = masked)}",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
            }

            if (followingInvoice != null) {
                val followYm = YearMonth.parse(followingInvoice.monthKey).format(monthYearFormatter)
                Text(
                    text = "Mês seguinte ($followYm): ${CurrencyFormatter.formatBrl(followingInvoice.totalCents, masked = masked)}",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
            }

            LinearProgressIndicator(
                progress = { limitProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = LobsTheme.colors.credit,
                trackColor = LobsTheme.colors.muted
            )
        }
    }
}

@Composable
private fun AddCardDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String?, Int, Int, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var bank by remember { mutableStateOf("") }
    var lastFour by remember { mutableStateOf("") }
    var closingDay by remember { mutableStateOf("20") }
    var dueDay by remember { mutableStateOf("5") }
    var limitInput by remember { mutableStateOf("5000,00") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo Cartão de Crédito") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do cartão (ex: C6 Black)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = bank,
                    onValueChange = { bank = it },
                    label = { Text("Banco (ex: C6 Bank)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = lastFour,
                    onValueChange = { lastFour = it.filter(Char::isDigit).take(4) },
                    label = { Text("4 últimos dígitos (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = closingDay,
                        onValueChange = { closingDay = it.filter(Char::isDigit).take(2) },
                        label = { Text("Fecha dia") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dueDay,
                        onValueChange = { dueDay = it.filter(Char::isDigit).take(2) },
                        label = { Text("Vence dia") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { limitInput = it },
                    label = { Text("Limite total (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val closing = closingDay.toIntOrNull()?.coerceIn(1, 31) ?: 20
                    val due = dueDay.toIntOrNull()?.coerceIn(1, 31) ?: 5
                    val limitCents = CurrencyFormatter.parseBrlInputToCents(limitInput) ?: 0L
                    onSave(name, bank, lastFour.takeIf { it.length == 4 }, closing, due, limitCents)
                },
                enabled = name.isNotBlank() && bank.isNotBlank()
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
