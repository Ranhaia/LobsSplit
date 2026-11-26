package com.lobslab.lobssplit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.core.util.CurrencyFormatter
import com.lobslab.lobssplit.domain.model.FiscalReceipt
import com.lobslab.lobssplit.domain.model.Transaction
import java.time.format.DateTimeFormatter
import java.util.Locale

private val assistantDateFmt = DateTimeFormatter.ofPattern("dd/MM", Locale.forLanguageTag("pt-BR"))

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantSheet(
    receipts: List<FiscalReceipt>,
    transactions: List<Transaction>,
    aiAnswer: String?,
    isAskingAi: Boolean,
    masked: Boolean,
    onAskAi: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val cleanQuery = query.trim().lowercase()
    val matchingReceipts = remember(cleanQuery, receipts) {
        if (cleanQuery.length < 2) emptyList()
        else receipts.filter { r ->
            r.merchantName.lowercase().contains(cleanQuery) ||
                r.tags.any { it.lowercase().contains(cleanQuery) } ||
                r.items.any { it.name.lowercase().contains(cleanQuery) }
        }.take(4)
    }
    val matchingTransactions = remember(cleanQuery, transactions) {
        if (cleanQuery.length < 2) emptyList()
        else transactions.filter { tx ->
            tx.title.lowercase().contains(cleanQuery) ||
                tx.tags.any { it.lowercase().contains(cleanQuery) }
        }.take(4)
    }

    val quickPrompts = listOf(
        "Montar lista de compras com base na frequência",
        "Onde gastamos mais neste mês?",
        "Quais itens compramos com mais frequência?",
        "Dê insights para economizar no próximo mês"
    )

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = LobsTheme.colors.aiTextHigh
                )
                Text(
                    text = "Busca & Conversa com IA",
                    style = LobsTextStyles.HeadlineSection,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Busque um item/loja ou pergunte ao Gemini...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )

            Button(
                onClick = { onAskAi(query.trim()) },
                enabled = query.isNotBlank() && !isAskingAi,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(RdsShapes.RadiusLg),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LobsTheme.colors.aiTextHigh,
                    contentColor = LobsTheme.colors.aiSurface
                )
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(if (isAskingAi) " Consultando Gemini..." else " Perguntar ao Gemini")
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickPrompts.forEach { prompt ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            query = prompt
                            onAskAi(prompt)
                        },
                        label = { Text(prompt, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }

            if (isAskingAi) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = LobsTheme.colors.aiTextHigh,
                    trackColor = LobsTheme.colors.muted
                )
            }

            if (!aiAnswer.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RdsShapes.RadiusLg),
                    color = LobsTheme.colors.aiSurface,
                    border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.aiTextLow.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Resposta do Gemini",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.aiTextLow
                        )
                        Text(
                            text = aiAnswer,
                            style = LobsTextStyles.BodyItem,
                            color = LobsTheme.colors.aiTextHigh
                        )
                    }
                }
            }

            if (matchingReceipts.isNotEmpty() || matchingTransactions.isNotEmpty()) {
                HorizontalDivider(thickness = RdsShapes.BorderWidth, color = LobsTheme.colors.border)
                Text(
                    text = "Resultados rápidos locais",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                matchingReceipts.forEach { receipt ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Nota: ${receipt.merchantName}",
                                style = LobsTextStyles.BodyItem,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${receipt.issueDate.format(assistantDateFmt)} • ${receipt.items.size} itens",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.mutedForeground
                            )
                        }
                        Text(
                            text = CurrencyFormatter.formatBrl(receipt.totalCents, masked = masked),
                            style = LobsTextStyles.AmountRow,
                            color = LobsTheme.colors.credit
                        )
                    }
                }
                matchingTransactions.forEach { tx ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = tx.title,
                                style = LobsTextStyles.BodyItem,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tx.date.format(assistantDateFmt),
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.mutedForeground
                            )
                        }
                        Text(
                            text = CurrencyFormatter.formatBrl(tx.amountCents, masked = masked),
                            style = LobsTextStyles.AmountRow
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
