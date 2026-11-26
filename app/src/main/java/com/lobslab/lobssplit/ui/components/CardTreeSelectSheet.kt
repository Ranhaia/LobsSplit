package com.lobslab.lobssplit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.ui.CreditFilterOption

@Composable
fun CardTreeSelectField(
    options: List<CreditFilterOption>,
    selectedOptionKeys: Set<String>?,
    onClick: () -> Unit
) {
    val effectiveSelected = selectedOptionKeys ?: options.map { it.key }.toSet()
    val selectedOptions = options.filter { it.key in effectiveSelected }

    val summaryText = when {
        options.isEmpty() -> "Nenhum cartão cadastrado"
        selectedOptions.size == options.size -> "Todos os cartões (${options.size})"
        selectedOptions.isEmpty() -> "Nenhum cartão selecionado"
        selectedOptions.size <= 2 -> selectedOptions.joinToString(", ") { it.label }
        else -> "${selectedOptions.size} de ${options.size} cartões selecionados"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(RdsShapes.RadiusLg),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountTree,
                contentDescription = null,
                tint = LobsTheme.colors.credit,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Cartões considerados",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                Text(
                    text = summaryText,
                    style = LobsTextStyles.BodyItem,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = "Selecionar cartões",
                tint = LobsTheme.colors.mutedForeground
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardTreeSelectSheet(
    options: List<CreditFilterOption>,
    selectedOptionKeys: Set<String>?,
    onToggleOption: (String) -> Unit,
    onToggleInstitution: (String) -> Unit,
    onSelectAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val effectiveSelected = selectedOptionKeys ?: options.map { it.key }.toSet()
    val grouped = remember(options) {
        options
            .groupBy { it.institutionName.ifBlank { "Outros" } }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }
    val expandedState = remember { mutableStateMapOf<String, Boolean>() }
    val treeLineColor = LobsTheme.colors.border

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Selecionar Cartões",
                        style = LobsTextStyles.HeadlineSection,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Escolha por banco ou individualmente",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
                TextButton(onClick = onSelectAll) {
                    Text("Todos")
                }
            }

            HorizontalDivider(thickness = RdsShapes.BorderWidth, color = LobsTheme.colors.border)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                grouped.forEach { (institution, instOptions) ->
                    val isExpanded = expandedState[institution] ?: true
                    val selectedInInst = instOptions.count { it.key in effectiveSelected }
                    val triState = when (selectedInInst) {
                        0 -> ToggleableState.Off
                        instOptions.size -> ToggleableState.On
                        else -> ToggleableState.Indeterminate
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleInstitution(institution) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TriStateCheckbox(
                            state = triState,
                            onClick = { onToggleInstitution(institution) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = institution,
                                style = LobsTextStyles.TitleCard,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$selectedInInst de ${instOptions.size} cartão(ões)",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.mutedForeground
                            )
                        }
                        IconButton(onClick = { expandedState[institution] = !isExpanded }) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (isExpanded) "Recolher" else "Expandir"
                            )
                        }
                    }

                    if (isExpanded) {
                        instOptions.forEachIndexed { idx, option ->
                            val isLast = idx == instOptions.lastIndex
                            val isChecked = option.key in effectiveSelected

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleOption(option.key) }
                                    .padding(start = 20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .height(48.dp)
                                ) {
                                    val midX = size.width * 0.45f
                                    val midY = size.height * 0.5f
                                    drawLine(
                                        color = treeLineColor,
                                        start = Offset(midX, 0f),
                                        end = Offset(midX, if (isLast) midY else size.height),
                                        strokeWidth = 3f
                                    )
                                    drawLine(
                                        color = treeLineColor,
                                        start = Offset(midX, midY),
                                        end = Offset(size.width, midY),
                                        strokeWidth = 3f
                                    )
                                }
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { onToggleOption(option.key) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.label,
                                        style = LobsTextStyles.BodyItem,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = LobsTextStyles.CaptionMeta,
                                        color = LobsTheme.colors.mutedForeground
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(RdsShapes.RadiusLg),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Aplicar (${effectiveSelected.size} selecionados)")
            }
        }
    }
}
