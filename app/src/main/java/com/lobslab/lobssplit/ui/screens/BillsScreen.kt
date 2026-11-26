package com.lobslab.lobssplit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.core.util.CurrencyFormatter
import com.lobslab.lobssplit.domain.model.Account
import com.lobslab.lobssplit.domain.model.BillStatus
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.domain.model.ScheduledBill
import com.lobslab.lobssplit.ui.BillFilter
import com.lobslab.lobssplit.ui.LobsUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val billDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))

@Composable
fun BillsScreen(
    uiState: LobsUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (BillFilter) -> Unit,
    onMarkBillPaid: (ScheduledBill, String) -> Unit,
    onCopiedBarcode: () -> Unit,
    onBackToAcertos: (() -> Unit)? = null,
    onOpenAddBill: (() -> Unit)? = null,
    onChargePersonFromBill: ((ScheduledBill) -> Unit)? = null
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val today = remember { LocalDate.now() }
    var billToPay by remember { mutableStateOf<ScheduledBill?>(null) }

    val query = uiState.billSearchQuery.trim().lowercase()
    val filteredBills = remember(uiState.bills, uiState.billFilter, query, today) {
        uiState.bills
            .filter { bill ->
                when (uiState.billFilter) {
                    BillFilter.PENDING -> bill.status == BillStatus.PLANNED
                    BillFilter.DUE_OR_OVERDUE -> bill.status == BillStatus.PLANNED && !bill.dueDate.isAfter(today.plusDays(3))
                    BillFilter.PAID -> bill.status == BillStatus.PAID || bill.status == BillStatus.RECONCILED
                }
            }
            .filter { bill ->
                if (query.isEmpty()) true
                else bill.title.lowercase().contains(query) || bill.tags.any { it.lowercase().contains(query) }
            }
    }

    val pendingExpensesCount = uiState.bills.count {
        it.status == BillStatus.PLANNED && it.direction == MoneyDirection.EXPENSE
    }
    val pendingExpensesCents = uiState.bills
        .filter { it.status == BillStatus.PLANNED && it.direction == MoneyDirection.EXPENSE }
        .sumOf { it.amountCents }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (onBackToAcertos != null) {
            item {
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
                                    .clickable(onClick = onBackToAcertos)
                                    .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Voltar para Acertos",
                                    tint = LobsTheme.colors.credit,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Acertos",
                                    style = LobsTextStyles.CaptionMeta,
                                    color = LobsTheme.colors.credit
                                )
                            }

                            if (onOpenAddBill != null) {
                                OutlinedButton(
                                    onClick = onOpenAddBill,
                                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                                ) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(" Novo boleto")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Boletos & Contas",
                                    style = LobsTextStyles.TitleCard,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$pendingExpensesCount lembrete(s) em aberto",
                                    style = LobsTextStyles.CaptionMeta,
                                    color = LobsTheme.colors.mutedForeground
                                )
                            }
                            Text(
                                text = CurrencyFormatter.formatBrl(pendingExpensesCents, masked = uiState.hideBalances),
                                style = LobsTextStyles.HeadlineSection,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = uiState.billSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Buscar boleto, conta ou tag...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BillFilter.entries) { filter ->
                        FilterChip(
                            selected = uiState.billFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        if (filteredBills.isEmpty()) {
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
                            text = "Nenhum boleto neste filtro",
                            style = LobsTextStyles.TitleCard,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Use '+ Novo boleto' acima (ou '+' no topo) para cadastrar Aluguel, Luz, Gás e outros lembretes recorrentes.",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                }
            }
        } else {
            items(filteredBills, key = { it.id }) { bill ->
                BillCardItem(
                    bill = bill,
                    today = today,
                    masked = uiState.hideBalances,
                    onCopyBarcode = { code ->
                        clipboard.setText(AnnotatedString(code))
                        onCopiedBarcode()
                    },
                    onClickMarkPaid = { billToPay = bill },
                    onChargePersonClick = if (
                        onChargePersonFromBill != null && bill.direction == MoneyDirection.EXPENSE
                    ) {
                        { onChargePersonFromBill(bill) }
                    } else {
                        null
                    }
                )
            }
        }
    }

    val pendingBill = billToPay
    if (pendingBill != null) {
        SelectAccountForBillDialog(
            bill = pendingBill,
            accounts = uiState.accounts,
            onDismiss = { billToPay = null },
            onConfirm = { accountId ->
                onMarkBillPaid(pendingBill, accountId)
                billToPay = null
            }
        )
    }
}

@Composable
private fun BillCardItem(
    bill: ScheduledBill,
    today: LocalDate,
    masked: Boolean,
    onCopyBarcode: (String) -> Unit,
    onClickMarkPaid: () -> Unit,
    onChargePersonClick: (() -> Unit)? = null
) {
    val isPaid = bill.status == BillStatus.PAID || bill.status == BillStatus.RECONCILED
    val isOverdue = !isPaid && bill.dueDate.isBefore(today)
    val isDueSoon = !isPaid && !isOverdue && !bill.dueDate.isAfter(today.plusDays(2))

    val badgeText = when {
        bill.status == BillStatus.RECONCILED -> "Conciliado"
        bill.status == BillStatus.PAID -> "Pago"
        isOverdue -> "Atrasado"
        bill.dueDate == today -> "Vence hoje"
        isDueSoon -> "Vence em breve"
        else -> "Previsto"
    }
    val badgeBg = when {
        isPaid -> LobsTheme.colors.successContainer
        isOverdue -> LobsTheme.colors.dangerContainer
        isDueSoon -> LobsTheme.colors.warningContainer
        else -> LobsTheme.colors.muted
    }
    val badgeFg = when {
        isPaid -> LobsTheme.colors.success
        isOverdue -> LobsTheme.colors.dangerText
        isDueSoon -> LobsTheme.colors.warning
        else -> LobsTheme.colors.mutedForeground
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bill.title,
                        style = LobsTextStyles.TitleCard,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Vencimento: ${bill.dueDate.format(billDateFormatter)}",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.formatBrl(
                            amountCents = if (bill.direction == MoneyDirection.INCOME) bill.amountCents else -bill.amountCents,
                            showPositiveSign = bill.direction == MoneyDirection.INCOME,
                            masked = masked
                        ),
                        style = LobsTextStyles.AmountRow,
                        color = if (bill.direction == MoneyDirection.INCOME) LobsTheme.colors.success else MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(RdsShapes.RadiusSm),
                        color = badgeBg
                    ) {
                        Text(
                            text = badgeText,
                            style = LobsTextStyles.CaptionMeta,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (!isPaid || !bill.barcode.isNullOrBlank() || onChargePersonClick != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!bill.barcode.isNullOrBlank() || onChargePersonClick != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!bill.barcode.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = { onCopyBarcode(bill.barcode) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp),
                                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Copiar código", maxLines = 1)
                                }
                            }
                            if (onChargePersonClick != null) {
                                OutlinedButton(
                                    onClick = onChargePersonClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp),
                                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Cobrar pessoa", maxLines = 1)
                                }
                            }
                        }
                    }
                    if (!isPaid) {
                        Button(
                            onClick = onClickMarkPaid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(RdsShapes.RadiusLg),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(if (bill.direction == MoneyDirection.INCOME) " Recebido" else " Marcar Pago")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectAccountForBillDialog(
    bill: ScheduledBill,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var selectedAccountId by remember(bill, accounts) {
        mutableStateOf(bill.accountId ?: accounts.firstOrNull()?.id.orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirmar baixa: ${bill.title}") },
        text = {
            if (accounts.isEmpty()) {
                Text("Cadastre ao menos uma conta na aba Análises para debitar/receber este item.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Escolha a conta que realizou a movimentação:",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                    accounts.forEach { account ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedAccountId == account.id,
                                onClick = { selectedAccountId = account.id }
                            )
                            Text(
                                text = "${account.name} (${account.institutionName})",
                                style = LobsTextStyles.BodyItem
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedAccountId) },
                enabled = selectedAccountId.isNotBlank()
            ) {
                Text("Confirmar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
