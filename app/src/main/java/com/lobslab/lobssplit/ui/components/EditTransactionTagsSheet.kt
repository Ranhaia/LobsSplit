package com.lobslab.lobssplit.ui.components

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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.core.util.CurrencyFormatter
import com.lobslab.lobssplit.domain.model.Goal
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.ui.TimelineEntry
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ptBrFullDate = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionTagsSheet(
    entry: TimelineEntry,
    goals: List<Goal>,
    availableTags: List<String>,
    masked: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSaveTags: (transactionId: String, tags: List<String>) -> Unit,
    onCreateDebtFromEntry: (TimelineEntry) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTags by remember(entry.id) {
        mutableStateOf(entry.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct())
    }

    val signedAmount = when (entry.direction) {
        MoneyDirection.INCOME -> entry.amountCents
        MoneyDirection.EXPENSE -> -entry.amountCents
        MoneyDirection.TRANSFER -> entry.amountCents
    }
    val amountColor = when {
        entry.isCreditInvoice -> LobsTheme.colors.credit
        entry.direction == MoneyDirection.INCOME -> LobsTheme.colors.success
        else -> MaterialTheme.colorScheme.onSurface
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Tags e Acerto",
                    style = LobsTextStyles.HeadlineSection,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = entry.title,
                            style = LobsTextStyles.TitleCard,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = entry.date.format(ptBrFullDate),
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                    Text(
                        text = CurrencyFormatter.formatBrl(
                            amountCents = signedAmount,
                            showPositiveSign = entry.direction == MoneyDirection.INCOME,
                            masked = masked
                        ),
                        style = LobsTextStyles.AmountRow,
                        color = amountColor
                    )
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
                    onClick = { onCreateDebtFromEntry(entry.copy(tags = selectedTags)) },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(" Lançar em Acertos", maxLines = 1)
                }

                Button(
                    onClick = {
                        val txId = entry.transactionId ?: return@Button
                        onSaveTags(txId, selectedTags)
                    },
                    enabled = !isSubmitting && entry.transactionId != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(RdsShapes.RadiusLg),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(if (isSubmitting) "Salvando..." else "Salvar tags", maxLines = 1)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagPickerSection(
    selectedTags: List<String>,
    goals: List<Goal>,
    availableTags: List<String>,
    onTagsChange: (List<String>) -> Unit
) {
    var customTagInput by remember { mutableStateOf("") }

    fun toggleTag(raw: String) {
        val clean = raw.trim().take(32)
        if (clean.isEmpty()) return
        val existingIndex = selectedTags.indexOfFirst { it.equals(clean, ignoreCase = true) }
        val updated = if (existingIndex >= 0) {
            selectedTags.filterIndexed { idx, _ -> idx != existingIndex }
        } else if (selectedTags.size < 15) {
            selectedTags + clean
        } else {
            selectedTags
        }
        onTagsChange(updated)
    }

    fun addCustomTag() {
        val clean = customTagInput.trim().take(32)
        if (clean.isEmpty()) return
        if (selectedTags.none { it.equals(clean, ignoreCase = true) } && selectedTags.size < 15) {
            onTagsChange(selectedTags + clean)
        }
        customTagInput = ""
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (selectedTags.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tags selecionadas (${selectedTags.size}/15)",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    selectedTags.forEach { tag ->
                        FilterChip(
                            selected = true,
                            onClick = { toggleTag(tag) },
                            label = { Text(tag) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remover $tag",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Metas como Tags",
                style = LobsTextStyles.CaptionMeta,
                color = LobsTheme.colors.mutedForeground
            )
            if (goals.isEmpty()) {
                Text(
                    text = "Cadastre metas na aba Análises para usá-las como tags rápidas.",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    goals.forEach { goal ->
                        val isSelected = selectedTags.any { it.equals(goal.title, ignoreCase = true) }
                        FilterChip(
                            selected = isSelected,
                            onClick = { toggleTag(goal.title) },
                            label = { Text(goal.title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LobsTheme.colors.creditContainer,
                                selectedLabelColor = LobsTheme.colors.credit
                            )
                        )
                    }
                }
            }
        }

        val otherTags = remember(availableTags, goals) {
            availableTags.filter { tag ->
                goals.none { it.title.equals(tag, ignoreCase = true) }
            }
        }
        if (otherTags.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tags do lançamento",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    otherTags.forEach { tag ->
                        val isSelected = selectedTags.any { it.equals(tag, ignoreCase = true) }
                        FilterChip(
                            selected = isSelected,
                            onClick = { toggleTag(tag) },
                            label = { Text(tag) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = customTagInput,
                onValueChange = { customTagInput = it },
                label = { Text("Criar nova tag") },
                placeholder = { Text("Ex: Mãe, Reembolso") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )
            OutlinedButton(
                onClick = ::addCustomTag,
                enabled = customTagInput.isNotBlank() && selectedTags.size < 15,
                shape = RoundedCornerShape(RdsShapes.RadiusLg),
                modifier = Modifier.height(52.dp)
            ) {
                Text("Adicionar")
            }
        }
    }
}
