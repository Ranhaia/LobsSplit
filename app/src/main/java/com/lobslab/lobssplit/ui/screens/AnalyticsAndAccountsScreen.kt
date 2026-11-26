package com.lobslab.lobssplit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lobslab.lobssplit.core.ui.theme.LobsColors
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.core.util.CurrencyFormatter
import com.lobslab.lobssplit.domain.model.AccountType
import com.lobslab.lobssplit.domain.model.FiscalReceipt
import com.lobslab.lobssplit.ui.LobsUiState
import com.lobslab.lobssplit.ui.TagExpenseSummary
import java.time.format.DateTimeFormatter
import java.util.Locale

private val analyticsReceiptDate = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))

@Composable
fun AnalyticsAndAccountsScreen(
    uiState: LobsUiState,
    onAddAccount: (
        name: String,
        institutionName: String,
        type: AccountType,
        balanceCents: Long,
        includeInRealBalance: Boolean
    ) -> Unit,
    onAddGoal: (
        title: String,
        targetCents: Long,
        currentCents: Long,
        deductFromFreeBalance: Boolean
    ) -> Unit,
    onOpenManualReceipt: () -> Unit = {},
    onSaveGeminiApiKey: (String) -> Unit = {},
    onClearGeminiApiKey: () -> Unit = {},
    onTestGeminiConnection: () -> Unit = {},
    onSignOut: () -> Unit
) {
    var showAddAccountDialog by remember { mutableStateOf(false) }
    var showAddGoalDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TagExpensesCard(
                summaries = uiState.tagSummaries,
                masked = uiState.hideBalances
            )
        }

        item {
            FiscalReceiptsConsumptionCard(
                receipts = uiState.fiscalReceipts,
                masked = uiState.hideBalances,
                onOpenManualReceipt = onOpenManualReceipt
            )
        }

        item {
            AiConfigurationCard(
                hasCustomApiKey = uiState.hasCustomGeminiApiKey,
                isTestingOrBusy = uiState.isEnrichingWithAi,
                onSaveApiKey = onSaveGeminiApiKey,
                onClearApiKey = onClearGeminiApiKey,
                onTestConnection = onTestGeminiConnection
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Metas & Reservas",
                    style = LobsTextStyles.TitleCard,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedButton(
                    onClick = { showAddGoalDialog = true },
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(" Nova meta")
                }
            }
        }

        if (uiState.goals.isEmpty()) {
            item {
                EmptySectionCard("Nenhuma reserva cadastrada ainda. Use 'Nova meta' para separar reservas do Saldo Real Livre.")
            }
        } else {
            items(uiState.goals.size) { index ->
                val goal = uiState.goals[index]
                val progress = (goal.currentCents.toFloat() / goal.targetCents.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusLg),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(goal.title, style = LobsTextStyles.BodyItem)
                            Text(
                                text = "${CurrencyFormatter.formatBrl(goal.currentCents, masked = uiState.hideBalances)} / ${CurrencyFormatter.formatBrl(goal.targetCents, masked = uiState.hideBalances)}",
                                style = LobsTextStyles.AmountRow
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = LobsTheme.colors.success,
                            trackColor = LobsTheme.colors.muted
                        )
                        if (goal.deductFromFreeBalance) {
                            Text(
                                text = "Abatida do Saldo Real Livre",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.mutedForeground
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
                    text = "Contas Bancárias",
                    style = LobsTextStyles.TitleCard,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedButton(
                    onClick = { showAddAccountDialog = true },
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(" Nova conta")
                }
            }
        }

        if (uiState.accounts.isEmpty()) {
            item {
                EmptySectionCard("Adicione as contas correntes e poupanças do casal para calcular o Saldo Real.")
            }
        } else {
            items(uiState.accounts.size) { index ->
                val account = uiState.accounts[index]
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
                        Column {
                            Text(account.name, style = LobsTextStyles.BodyItem)
                            Text(
                                text = "${account.institutionName} • ${account.source.name}",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.mutedForeground
                            )
                        }
                        Text(
                            text = CurrencyFormatter.formatBrl(account.balanceCents, masked = uiState.hideBalances),
                            style = LobsTextStyles.AmountRow,
                            color = if (account.balanceCents >= 0L) LobsTheme.colors.success else LobsTheme.colors.dangerText
                        )
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusXl),
                color = LobsTheme.colors.aiSurface,
                border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Open Finance (Meu Pluggy — Fase 2)",
                        style = LobsTextStyles.TitleCard,
                        color = LobsTheme.colors.aiTextHigh
                    )
                    Text(
                        text = "Estrutura pronta para conectar até 5 instituições por CPF (10 no casal) via Firebase Cloud Functions, sem chaves no app.",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.aiTextLow
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Text(" Sair da conta (${uiState.authUser?.email.orEmpty()})")
            }
        }
    }

    if (showAddAccountDialog) {
        AddAccountDialog(
            onDismiss = { showAddAccountDialog = false },
            onSave = { name, bank, type, balanceCents, include ->
                onAddAccount(name, bank, type, balanceCents, include)
                showAddAccountDialog = false
            }
        )
    }

    if (showAddGoalDialog) {
        AddGoalDialog(
            onDismiss = { showAddGoalDialog = false },
            onSave = { title, targetCents, currentCents, deduct ->
                onAddGoal(title, targetCents, currentCents, deduct)
                showAddGoalDialog = false
            }
        )
    }
}

@Composable
private fun TagExpensesCard(
    summaries: List<TagExpenseSummary>,
    masked: Boolean
) {
    val maxVal = (summaries.maxOfOrNull { maxOf(it.currentMonthCents, it.previousMonthCents) } ?: 0L)
        .coerceAtLeast(1L)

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
                text = "Gastos por Tag (Mês Atual vs. Anterior)",
                style = LobsTextStyles.TitleCard,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (summaries.isEmpty()) {
                Text(
                    text = "Lance despesas com tags para visualizar a comparação mensal aqui.",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
            } else {
                summaries.take(8).forEachIndexed { index, item ->
                    val barColor = LobsColors.CategoricalCharts[index % LobsColors.CategoricalCharts.size]
                    val currentFraction = (item.currentMonthCents.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(item.tag, style = LobsTextStyles.BodyItem)
                            Text(
                                text = "${CurrencyFormatter.formatBrl(item.currentMonthCents, masked = masked)} (ant: ${CurrencyFormatter.formatBrl(item.previousMonthCents, masked = masked)})",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.mutedForeground
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(LobsTheme.colors.muted, RoundedCornerShape(4.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction = currentFraction.coerceAtLeast(0.03f))
                                    .height(8.dp)
                                    .background(barColor, RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FiscalReceiptsConsumptionCard(
    receipts: List<FiscalReceipt>,
    masked: Boolean,
    onOpenManualReceipt: () -> Unit
) {
    var expandedReceiptId by remember { mutableStateOf<String?>(null) }
    val totalItemsCount = receipts.sumOf { it.items.size }
    val totalReceiptsCents = receipts.sumOf { it.totalCents }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notas Fiscais & Consumo",
                        style = LobsTextStyles.TitleCard,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (receipts.isNotEmpty()) {
                        Text(
                            text = "${receipts.size} nota(s) • $totalItemsCount itens",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                }
                TextButton(onClick = onOpenManualReceipt) {
                    Text("+ Foto / Nota", color = LobsTheme.colors.credit)
                }
            }

            if (receipts.isEmpty()) {
                Text(
                    text = "Use o botão de QR Code no canto inferior para escanear NFC-e ou SAT e enriquecer seus dados de consumo.",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
            } else {
                Text(
                    text = "Total mapeado em notas: ${CurrencyFormatter.formatBrl(totalReceiptsCents, masked = masked)}",
                    style = LobsTextStyles.CaptionMeta.copy(fontFeatureSettings = "tnum"),
                    color = LobsTheme.colors.credit
                )
                receipts.take(5).forEachIndexed { idx, receipt ->
                    val isExpanded = expandedReceiptId == receipt.id
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedReceiptId = if (isExpanded) null else receipt.id
                            }
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = receipt.merchantName,
                                    style = LobsTextStyles.BodyItem,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildList {
                                    add(receipt.issueDate.format(analyticsReceiptDate))
                                    if (receipt.items.isNotEmpty()) add("${receipt.items.size} itens")
                                    if (receipt.tags.isNotEmpty()) add(receipt.tags.joinToString(", "))
                                }.joinToString(" • ")
                                Text(
                                    text = meta,
                                    style = LobsTextStyles.CaptionMeta,
                                    color = LobsTheme.colors.mutedForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = CurrencyFormatter.formatBrl(receipt.totalCents, masked = masked),
                                style = LobsTextStyles.AmountRow,
                                color = LobsTheme.colors.credit
                            )
                        }
                        if (isExpanded && receipt.items.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        LobsTheme.colors.muted.copy(alpha = 0.5f),
                                        RoundedCornerShape(RdsShapes.RadiusMd)
                                    )
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                receipt.items.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${item.name} (${item.quantityText})",
                                            style = LobsTextStyles.CaptionMeta,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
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
                            }
                        }
                    }
                    if (idx < receipts.take(5).lastIndex) {
                        HorizontalDivider(thickness = RdsShapes.BorderWidth, color = LobsTheme.colors.border)
                    }
                }
            }
        }
    }
}

@Composable
private fun AiConfigurationCard(
    hasCustomApiKey: Boolean,
    isTestingOrBusy: Boolean,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onTestConnection: () -> Unit
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = LobsTheme.colors.aiSurface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.aiTextLow.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = LobsTheme.colors.aiTextHigh,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Inteligência Artificial (Gemini)",
                    style = LobsTextStyles.TitleCard,
                    color = LobsTheme.colors.aiTextHigh
                )
            }

            Text(
                text = if (hasCustomApiKey) {
                    "Modo ativo: Chave Google AI Studio salva somente neste aparelho (não vai para o Firestore nem para o código)."
                } else {
                    "Modo ativo: Firebase AI Logic (Spark gratuito). Opcionalmente cole abaixo a sua chave do Google AI Studio para usar cota própria."
                },
                style = LobsTextStyles.CaptionMeta,
                color = LobsTheme.colors.aiTextLow
            )

            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = { apiKeyInput = it },
                label = { Text("Chave API Google AI Studio (opcional)") },
                placeholder = {
                    Text(
                        if (hasCustomApiKey) "•••••••••••• (chave salva neste aparelho)"
                        else "Cole sua chave AIza..."
                    )
                },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showKey) "Ocultar chave" else "Mostrar chave"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        onSaveApiKey(apiKeyInput)
                        apiKeyInput = ""
                    },
                    enabled = apiKeyInput.isNotBlank() && !isTestingOrBusy,
                    shape = RoundedCornerShape(RdsShapes.RadiusLg),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LobsTheme.colors.aiTextHigh,
                        contentColor = LobsTheme.colors.aiSurface
                    )
                ) {
                    Text("Salvar chave", maxLines = 1)
                }

                OutlinedButton(
                    onClick = onTestConnection,
                    enabled = !isTestingOrBusy,
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                ) {
                    Text(if (isTestingOrBusy) "Testando..." else "Testar IA", maxLines = 1)
                }

                if (hasCustomApiKey) {
                    TextButton(
                        onClick = onClearApiKey,
                        enabled = !isTestingOrBusy
                    ) {
                        Text("Remover", color = LobsTheme.colors.dangerText, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySectionCard(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusLg),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Text(
            text = text,
            style = LobsTextStyles.CaptionMeta,
            color = LobsTheme.colors.mutedForeground,
            modifier = Modifier.padding(14.dp)
        )
    }
}

@Composable
private fun AddAccountDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, AccountType, Long, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var bank by remember { mutableStateOf("") }
    var balanceInput by remember { mutableStateOf("0,00") }
    var includeInReal by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova Conta Bancária") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Apelido da conta") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = bank,
                    onValueChange = { bank = it },
                    label = { Text("Instituição (ex: C6 Bank)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = balanceInput,
                    onValueChange = { balanceInput = it },
                    label = { Text("Saldo atual (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = includeInReal,
                        onCheckedChange = { includeInReal = it }
                    )
                    Text("Incluir no Saldo Real", style = LobsTextStyles.CaptionMeta)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val balanceCents = CurrencyFormatter.parseBrlInputToCents(balanceInput) ?: 0L
                    onSave(name, bank, AccountType.CHECKING, balanceCents, includeInReal)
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

@Composable
private fun AddGoalDialog(
    onDismiss: () -> Unit,
    onSave: (String, Long, Long, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var targetInput by remember { mutableStateOf("5000,00") }
    var currentInput by remember { mutableStateOf("0,00") }
    var deductFromFree by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova Meta / Reserva") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nome (ex: Reserva Emergência)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = targetInput,
                    onValueChange = { targetInput = it },
                    label = { Text("Valor alvo (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = currentInput,
                    onValueChange = { currentInput = it },
                    label = { Text("Valor já reservado (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = deductFromFree,
                        onCheckedChange = { deductFromFree = it }
                    )
                    Text("Abater do Saldo Real Livre", style = LobsTextStyles.CaptionMeta)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetCents = (CurrencyFormatter.parseBrlInputToCents(targetInput) ?: 100L).coerceAtLeast(1L)
                    val currentCents = CurrencyFormatter.parseBrlInputToCents(currentInput) ?: 0L
                    onSave(title, targetCents, currentCents, deductFromFree)
                },
                enabled = title.isNotBlank()
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
