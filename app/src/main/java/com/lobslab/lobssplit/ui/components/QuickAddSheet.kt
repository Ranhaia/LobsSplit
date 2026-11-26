package com.lobslab.lobssplit.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.core.util.CurrencyFormatter
import com.lobslab.lobssplit.domain.calculator.CardPurchaseEvaluation
import com.lobslab.lobssplit.domain.model.Account
import com.lobslab.lobssplit.domain.model.CreditCard
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.domain.model.PaymentMethod
import com.lobslab.lobssplit.domain.model.RecurrenceRule
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class QuickEntryType(val label: String) {
    EXPENSE("Despesa"),
    CREDIT("Crédito"),
    BILL("Boleto"),
    INCOME("Receita")
}

private val quickDateFormatter = DateTimeFormatter.ofPattern("dd/MM", Locale.forLanguageTag("pt-BR"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    accounts: List<Account>,
    rankedCards: List<CardPurchaseEvaluation>,
    isSubmitting: Boolean,
    initialEntryType: QuickEntryType = QuickEntryType.EXPENSE,
    onDismiss: () -> Unit,
    onSaveTransaction: (
        title: String,
        direction: MoneyDirection,
        paymentMethod: PaymentMethod,
        amountCents: Long,
        date: LocalDate,
        accountId: String?,
        card: CreditCard?,
        tags: List<String>
    ) -> Unit,
    onSaveBill: (
        title: String,
        direction: MoneyDirection,
        amountCents: Long,
        dueDate: LocalDate,
        accountId: String?,
        barcode: String?,
        recurrenceRule: RecurrenceRule,
        installmentTotal: Int?,
        tags: List<String>
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val amountFocusRequester = remember { FocusRequester() }
    val today = remember { LocalDate.now() }

    var entryType by remember(initialEntryType) { mutableStateOf(initialEntryType) }
    var amountInput by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(today) }
    var selectedAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }
    var selectedCardId by remember(rankedCards) { mutableStateOf(rankedCards.firstOrNull()?.card?.id) }
    var tagsInput by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var recurrenceRule by remember { mutableStateOf(RecurrenceRule.NONE) }
    var installmentTotalInput by remember { mutableStateOf("2") }
    var isPlannedIncome by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        amountFocusRequester.requestFocus()
    }

    val amountCents = CurrencyFormatter.parseBrlInputToCents(amountInput)
    val selectedCard = rankedCards.firstOrNull { it.card.id == selectedCardId }?.card
    val canSubmit = !isSubmitting &&
        amountCents != null &&
        amountCents > 0L &&
        title.isNotBlank() &&
        when (entryType) {
            QuickEntryType.EXPENSE -> selectedAccountId != null
            QuickEntryType.CREDIT -> selectedCard != null
            QuickEntryType.BILL -> true
            QuickEntryType.INCOME -> isPlannedIncome || selectedAccountId != null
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
            Text(
                text = "Lançamento Rápido",
                style = LobsTextStyles.HeadlineSection,
                color = MaterialTheme.colorScheme.onSurface
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                QuickEntryType.entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = entryType == type,
                        onClick = { entryType = type },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = QuickEntryType.entries.size
                        )
                    ) {
                        Text(type.label, maxLines = 1)
                    }
                }
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Valor (R$)") },
                placeholder = { Text("0,00") },
                textStyle = LobsTextStyles.HeadlineSection,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(amountFocusRequester),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Descrição") },
                placeholder = { Text("Ex: Mercado, Energia, Salário") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (entryType == QuickEntryType.BILL) "Vencimento" else "Data",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                val dateOptions = listOf(
                    "Hoje (${today.format(quickDateFormatter)})" to today,
                    "Amanhã (${today.plusDays(1).format(quickDateFormatter)})" to today.plusDays(1),
                    "+7d (${today.plusDays(7).format(quickDateFormatter)})" to today.plusDays(7),
                    "+30d (${today.plusMonths(1).format(quickDateFormatter)})" to today.plusMonths(1)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dateOptions) { (label, date) ->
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

            if (entryType == QuickEntryType.INCOME) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Receita prevista futura (Cronograma)",
                        style = LobsTextStyles.BodyItem
                    )
                    Switch(
                        checked = isPlannedIncome,
                        onCheckedChange = { isPlannedIncome = it }
                    )
                }
            }

            if (entryType == QuickEntryType.CREDIT) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Cartão (Melhor Cartão Hoje primeiro)",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                    if (rankedCards.isEmpty()) {
                        Text(
                            text = "Cadastre um cartão na aba Cartões para lançar no crédito.",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.dangerText
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(rankedCards, key = { it.card.id }) { eval ->
                                val tag = if (eval.isBestChoiceToday) " ★ Melhor" else ""
                                FilterChip(
                                    selected = selectedCardId == eval.card.id,
                                    onClick = { selectedCardId = eval.card.id },
                                    label = { Text("${eval.card.name}$tag") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (entryType == QuickEntryType.BILL) "Conta prevista (opcional)" else "Conta",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                    if (accounts.isEmpty() && entryType != QuickEntryType.BILL && !(entryType == QuickEntryType.INCOME && isPlannedIncome)) {
                        Text(
                            text = "Cadastre uma conta bancária na aba Análises primeiro.",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.dangerText
                        )
                    } else if (accounts.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(accounts, key = { it.id }) { acc ->
                                FilterChip(
                                    selected = selectedAccountId == acc.id,
                                    onClick = { selectedAccountId = acc.id },
                                    label = { Text(acc.name) },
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

            if (entryType == QuickEntryType.BILL) {
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text("Código de barras / Linha digitável (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Repetição",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                    val rules = listOf(
                        "Único" to RecurrenceRule.NONE,
                        "Mensal (6m)" to RecurrenceRule.MONTHLY,
                        "Parcelado" to RecurrenceRule.INSTALLMENT
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rules.forEach { (label, rule) ->
                            FilterChip(
                                selected = recurrenceRule == rule,
                                onClick = { recurrenceRule = rule },
                                label = { Text(label) }
                            )
                        }
                    }
                    if (recurrenceRule == RecurrenceRule.INSTALLMENT) {
                        OutlinedTextField(
                            value = installmentTotalInput,
                            onValueChange = { installmentTotalInput = it.filter(Char::isDigit).take(2) },
                            label = { Text("Quantidade de parcelas") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(RdsShapes.RadiusLg)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = tagsInput,
                onValueChange = { tagsInput = it },
                label = { Text("Tags separadas por vírgula (opcional)") },
                placeholder = { Text("Ex: Casa, Mercado") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val cents = amountCents ?: return@Button
                    val tags = tagsInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    when (entryType) {
                        QuickEntryType.EXPENSE -> onSaveTransaction(
                            title,
                            MoneyDirection.EXPENSE,
                            PaymentMethod.DEBIT_PIX,
                            cents,
                            selectedDate,
                            selectedAccountId,
                            null,
                            tags
                        )
                        QuickEntryType.CREDIT -> onSaveTransaction(
                            title,
                            MoneyDirection.EXPENSE,
                            PaymentMethod.CREDIT_CARD,
                            cents,
                            selectedDate,
                            null,
                            selectedCard,
                            tags
                        )
                        QuickEntryType.BILL -> onSaveBill(
                            title,
                            MoneyDirection.EXPENSE,
                            cents,
                            selectedDate,
                            selectedAccountId,
                            barcode,
                            recurrenceRule,
                            installmentTotalInput.toIntOrNull(),
                            tags
                        )
                        QuickEntryType.INCOME -> {
                            if (isPlannedIncome) {
                                onSaveBill(
                                    title,
                                    MoneyDirection.INCOME,
                                    cents,
                                    selectedDate,
                                    selectedAccountId,
                                    null,
                                    RecurrenceRule.NONE,
                                    null,
                                    tags
                                )
                            } else {
                                onSaveTransaction(
                                    title,
                                    MoneyDirection.INCOME,
                                    PaymentMethod.DEBIT_PIX,
                                    cents,
                                    selectedDate,
                                    selectedAccountId,
                                    null,
                                    tags
                                )
                            }
                        }
                    }
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(RdsShapes.RadiusLg),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(if (isSubmitting) "Salvando..." else "Salvar Lançamento")
            }
        }
    }
}
