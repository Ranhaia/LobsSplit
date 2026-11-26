package com.lobslab.lobssplit.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lobslab.lobssplit.core.ui.theme.LobsTextStyles
import com.lobslab.lobssplit.core.ui.theme.LobsTheme
import com.lobslab.lobssplit.core.ui.theme.RdsShapes
import com.lobslab.lobssplit.core.util.CurrencyFormatter
import com.lobslab.lobssplit.domain.model.Account
import com.lobslab.lobssplit.domain.model.BillStatus
import com.lobslab.lobssplit.domain.model.DebtDirection
import com.lobslab.lobssplit.domain.model.DebtPerson
import com.lobslab.lobssplit.domain.model.DebtStatus
import com.lobslab.lobssplit.domain.model.Goal
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.domain.model.PersonalDebt
import com.lobslab.lobssplit.domain.model.ScheduledBill
import com.lobslab.lobssplit.ui.BillFilter
import com.lobslab.lobssplit.ui.DebtFilter
import com.lobslab.lobssplit.ui.LobsUiState
import com.lobslab.lobssplit.ui.components.TagPickerSection
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val debtShortDate = DateTimeFormatter.ofPattern("dd MMM", Locale.forLanguageTag("pt-BR"))
private val debtFullDate = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("pt-BR"))

data class DebtPrefill(
    val title: String,
    val amountCents: Long,
    val tags: List<String> = emptyList(),
    val linkedTransactionId: String? = null
)

private data class UnifiedPerson(
    val key: String,
    val displayName: String,
    val notes: String?,
    val registeredPerson: DebtPerson?,
    val allDebts: List<PersonalDebt>,
    val filteredDebts: List<PersonalDebt>,
    val openCount: Int,
    val receivableOpenCents: Long,
    val payableOpenCents: Long
) {
    val netOpenCents: Long
        get() = receivableOpenCents - payableOpenCents
}

private sealed interface AcertosFocus {
    data object Bills : AcertosFocus
    data class Person(val name: String) : AcertosFocus
}

@Composable
fun DebtsScreen(
    uiState: LobsUiState,
    prefillDebt: DebtPrefill?,
    onConsumePrefill: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterChange: (DebtFilter) -> Unit,
    onAddPerson: (name: String, notes: String?, onSuccess: () -> Unit) -> Unit,
    onDeletePerson: (String) -> Unit,
    onAddDebt: (
        personName: String,
        title: String,
        direction: DebtDirection,
        amountCents: Long,
        expectedDate: LocalDate?,
        tags: List<String>,
        notes: String?,
        linkedTransactionId: String?,
        onSuccess: () -> Unit
    ) -> Unit,
    onSettleDebt: (
        debt: PersonalDebt,
        settleAmountCents: Long,
        accountId: String?,
        recordInAccount: Boolean,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteDebt: (String) -> Unit,
    onBillSearchChange: (String) -> Unit,
    onBillFilterChange: (BillFilter) -> Unit,
    onMarkBillPaid: (ScheduledBill, String) -> Unit,
    onCopiedBarcode: () -> Unit,
    onOpenAddBill: () -> Unit
) {
    var focusedMode by remember { mutableStateOf<AcertosFocus?>(null) }
    var showAddPersonDialog by remember { mutableStateOf(false) }
    var inlinePersonPickerCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var showAddDebtSheet by remember { mutableStateOf(false) }
    var lockedPersonForSheet by remember { mutableStateOf<String?>(null) }
    var activePrefill by remember { mutableStateOf<DebtPrefill?>(null) }
    var debtToSettle by remember { mutableStateOf<PersonalDebt?>(null) }
    var debtToDelete by remember { mutableStateOf<PersonalDebt?>(null) }
    var personToDelete by remember { mutableStateOf<DebtPerson?>(null) }

    LaunchedEffect(prefillDebt) {
        if (prefillDebt != null) {
            activePrefill = prefillDebt
            lockedPersonForSheet = (focusedMode as? AcertosFocus.Person)?.name
            showAddDebtSheet = true
            onConsumePrefill()
        }
    }

    BackHandler(enabled = focusedMode != null) {
        focusedMode = null
    }

    val openDebts = remember(uiState.personalDebts) {
        uiState.personalDebts.filter { it.status == DebtStatus.OPEN }
    }
    val totalReceivableCents = openDebts
        .filter { it.direction == DebtDirection.RECEIVABLE }
        .sumOf { it.remainingCents }
    val totalPayableCents = openDebts
        .filter { it.direction == DebtDirection.PAYABLE }
        .sumOf { it.remainingCents }
    val netDebtsCents = totalReceivableCents - totalPayableCents

    val query = uiState.debtSearchQuery.trim().lowercase()

    val unifiedPeople = remember(uiState.debtPeople, uiState.personalDebts, uiState.debtFilter, query) {
        val peopleByKey = linkedMapOf<String, DebtPerson>()
        for (person in uiState.debtPeople) {
            val key = person.name.trim().lowercase()
            if (key.isNotEmpty() && key !in peopleByKey) {
                peopleByKey[key] = person
            }
        }
        val debtsByKey = uiState.personalDebts.groupBy { it.personName.trim().lowercase() }
        val allKeys = (peopleByKey.keys + debtsByKey.keys).filter { it.isNotEmpty() }.distinct()

        allKeys.map { key ->
            val registered = peopleByKey[key]
            val allDebts = debtsByKey[key].orEmpty()
            val displayName = registered?.name?.trim()
                ?: allDebts.firstOrNull()?.personName?.trim()
                ?: key
            val notes = registered?.notes
            val openForPerson = allDebts.filter { it.status == DebtStatus.OPEN }
            val receivable = openForPerson
                .filter { it.direction == DebtDirection.RECEIVABLE }
                .sumOf { it.remainingCents }
            val payable = openForPerson
                .filter { it.direction == DebtDirection.PAYABLE }
                .sumOf { it.remainingCents }

            val filterMatched = allDebts.filter { debt ->
                when (uiState.debtFilter) {
                    DebtFilter.OPEN -> debt.status == DebtStatus.OPEN
                    DebtFilter.RECEIVABLE -> debt.status == DebtStatus.OPEN && debt.direction == DebtDirection.RECEIVABLE
                    DebtFilter.PAYABLE -> debt.status == DebtStatus.OPEN && debt.direction == DebtDirection.PAYABLE
                    DebtFilter.SETTLED -> debt.status == DebtStatus.SETTLED
                }
            }
            val personMatchesQuery = query.isEmpty() ||
                displayName.lowercase().contains(query) ||
                (notes?.lowercase()?.contains(query) == true)
            val filteredDebts = filterMatched.filter { debt ->
                personMatchesQuery ||
                    debt.title.lowercase().contains(query) ||
                    (debt.notes?.lowercase()?.contains(query) == true) ||
                    debt.tags.any { it.lowercase().contains(query) }
            }

            UnifiedPerson(
                key = key,
                displayName = displayName,
                notes = notes,
                registeredPerson = registered,
                allDebts = allDebts,
                filteredDebts = filteredDebts,
                openCount = openForPerson.size,
                receivableOpenCents = receivable,
                payableOpenCents = payable
            )
        }.sortedWith(
            compareByDescending<UnifiedPerson> { abs(it.netOpenCents) }
                .thenByDescending { it.openCount }
                .thenBy { it.displayName.lowercase() }
        )
    }

    val visiblePeople = remember(unifiedPeople, uiState.debtFilter, query) {
        unifiedPeople.filter { person ->
            val personMatchesQuery = query.isEmpty() ||
                person.displayName.lowercase().contains(query) ||
                (person.notes?.lowercase()?.contains(query) == true)
            when (uiState.debtFilter) {
                DebtFilter.OPEN -> personMatchesQuery || person.filteredDebts.isNotEmpty()
                DebtFilter.RECEIVABLE,
                DebtFilter.PAYABLE,
                DebtFilter.SETTLED -> person.filteredDebts.isNotEmpty()
            }
        }
    }

    val existingPersonNames = remember(unifiedPeople) {
        unifiedPeople.map { it.displayName }
    }

    val today = remember { LocalDate.now() }
    val pendingBills = remember(uiState.bills) {
        uiState.bills.filter { it.status == BillStatus.PLANNED }
    }
    val pendingOutBills = remember(pendingBills) {
        pendingBills.filter { it.direction == MoneyDirection.EXPENSE }
    }
    val pendingInBills = remember(pendingBills) {
        pendingBills.filter { it.direction == MoneyDirection.INCOME }
    }
    val urgentBillsCount = remember(pendingOutBills, today) {
        pendingOutBills.count { !it.dueDate.isAfter(today.plusDays(3)) }
    }
    val pendingOutBillsCents = pendingOutBills.sumOf { it.amountCents }
    val pendingInBillsCents = pendingInBills.sumOf { it.amountCents }

    val activeFocusedKey = (focusedMode as? AcertosFocus.Person)?.name?.trim()?.lowercase()
    val focusedPerson = activeFocusedKey?.let { key ->
        unifiedPeople.firstOrNull { it.key == key }
    }

    if (focusedMode is AcertosFocus.Bills) {
        BillsScreen(
            uiState = uiState,
            onSearchChange = onBillSearchChange,
            onFilterChange = onBillFilterChange,
            onMarkBillPaid = onMarkBillPaid,
            onCopiedBarcode = onCopiedBarcode,
            onBackToAcertos = { focusedMode = null },
            onOpenAddBill = onOpenAddBill,
            onChargePersonFromBill = { bill ->
                activePrefill = DebtPrefill(
                    title = bill.title,
                    amountCents = bill.amountCents,
                    tags = bill.tags,
                    linkedTransactionId = null
                )
                lockedPersonForSheet = null
                showAddDebtSheet = true
            }
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (focusedPerson == null) {
                item {
                    DebtsSummaryCard(
                        totalReceivableCents = totalReceivableCents,
                        totalPayableCents = totalPayableCents,
                        netCents = netDebtsCents,
                        openCount = openDebts.size,
                        masked = uiState.hideBalances
                    )
                }

                item(key = "pinned_bills") {
                    PinnedBillsCard(
                        pendingCount = pendingBills.size,
                        urgentCount = urgentBillsCount,
                        payableCents = pendingOutBillsCents,
                        receivableCents = pendingInBillsCents,
                        masked = uiState.hideBalances,
                        onClick = { focusedMode = AcertosFocus.Bills }
                    )
                }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pessoas (${visiblePeople.size})",
                        style = LobsTextStyles.TitleCard,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedButton(
                        onClick = {
                            inlinePersonPickerCallback = null
                            showAddPersonDialog = true
                        },
                        shape = RoundedCornerShape(RdsShapes.RadiusLg)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Nova pessoa")
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.debtSearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Buscar pessoa, item ou tag...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(RdsShapes.RadiusLg)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DebtFilter.entries) { filter ->
                            FilterChip(
                                selected = uiState.debtFilter == filter,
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

            if (visiblePeople.isEmpty()) {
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
                                text = "Nenhuma pessoa encontrada",
                                style = LobsTextStyles.TitleCard,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Crie pessoas em '+ Nova pessoa' (ex: Mãe, João, Sogros) e depois toque na pessoa para adicionar os valores a receber ou pagar.",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.mutedForeground
                            )
                        }
                    }
                }
            } else {
                items(visiblePeople, key = { "person_${it.key}" }) { person ->
                    PersonSummaryCard(
                        person = person,
                        masked = uiState.hideBalances,
                        onClick = { focusedMode = AcertosFocus.Person(person.displayName) }
                    )
                }
            }
        } else {
            item(key = "focused_person_header") {
                PersonFocusedHeader(
                    person = focusedPerson,
                    masked = uiState.hideBalances,
                    onBack = { focusedMode = null },
                    onAddItemClick = {
                        activePrefill = null
                        lockedPersonForSheet = focusedPerson.displayName
                        showAddDebtSheet = true
                    },
                    onDeletePersonClick = if (focusedPerson.registeredPerson != null && focusedPerson.allDebts.isEmpty()) {
                        { personToDelete = focusedPerson.registeredPerson }
                    } else {
                        null
                    }
                )
            }

            item(key = "focused_person_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.debtSearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Buscar em ${focusedPerson.displayName}...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(RdsShapes.RadiusLg)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DebtFilter.entries) { filter ->
                            FilterChip(
                                selected = uiState.debtFilter == filter,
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

            if (focusedPerson.filteredDebts.isEmpty()) {
                item(key = "focused_person_empty") {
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
                                text = "Nenhum item neste filtro",
                                style = LobsTextStyles.TitleCard,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Toque em '+ Novo item' acima para registrar algo que ${focusedPerson.displayName} te deve ou que você deve para ${focusedPerson.displayName}.",
                                style = LobsTextStyles.CaptionMeta,
                                color = LobsTheme.colors.mutedForeground
                            )
                        }
                    }
                }
            } else {
                item(key = "focused_person_items") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(RdsShapes.RadiusLg),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
                    ) {
                        Column {
                            focusedPerson.filteredDebts.forEachIndexed { idx, debt ->
                                PersonalDebtRow(
                                    debt = debt,
                                    masked = uiState.hideBalances,
                                    onSettleClick = { debtToSettle = debt },
                                    onDeleteClick = { debtToDelete = debt }
                                )
                                if (idx < focusedPerson.filteredDebts.lastIndex) {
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

    if (showAddPersonDialog) {
        AddPersonDialog(
            isSubmitting = uiState.isSubmitting,
            onDismiss = {
                showAddPersonDialog = false
                inlinePersonPickerCallback = null
            },
            onSave = { name, notes ->
                val inlineCb = inlinePersonPickerCallback
                onAddPerson(name, notes) {
                    showAddPersonDialog = false
                    inlinePersonPickerCallback = null
                    inlineCb?.invoke(name.trim())
                }
            }
        )
    }

    if (showAddDebtSheet) {
        AddDebtSheet(
            lockedPersonName = lockedPersonForSheet,
            prefill = activePrefill,
            existingPeople = existingPersonNames,
            goals = uiState.goals,
            availableTags = uiState.availableTags,
            isSubmitting = uiState.isSubmitting,
            onRequestNewPerson = { onCreated ->
                inlinePersonPickerCallback = onCreated
                showAddPersonDialog = true
            },
            onDismiss = {
                showAddDebtSheet = false
                activePrefill = null
                lockedPersonForSheet = null
            },
            onSave = { person, title, direction, amountCents, expectedDate, tags, notes, linkedTxId ->
                onAddDebt(
                    person,
                    title,
                    direction,
                    amountCents,
                    expectedDate,
                    tags,
                    notes,
                    linkedTxId
                ) {
                    showAddDebtSheet = false
                    activePrefill = null
                    lockedPersonForSheet = null
                }
            }
        )
    }

    val pendingSettle = debtToSettle
    if (pendingSettle != null) {
        SettleDebtSheet(
            debt = pendingSettle,
            accounts = uiState.accounts,
            masked = uiState.hideBalances,
            isSubmitting = uiState.isSubmitting,
            onDismiss = { debtToSettle = null },
            onConfirm = { settleAmountCents, accountId, recordInAccount ->
                onSettleDebt(
                    pendingSettle,
                    settleAmountCents,
                    accountId,
                    recordInAccount
                ) {
                    debtToSettle = null
                }
            }
        )
    }

    val pendingDelete = debtToDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { debtToDelete = null },
            title = { Text("Remover acerto?") },
            text = {
                Text("Excluir '${pendingDelete.title}' (${pendingDelete.personName})? Isso não apaga movimentações já lançadas na conta.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDebt(pendingDelete.id)
                        debtToDelete = null
                    }
                ) {
                    Text("Excluir", color = LobsTheme.colors.dangerText)
                }
            },
            dismissButton = {
                TextButton(onClick = { debtToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val pendingDeletePerson = personToDelete
    if (pendingDeletePerson != null) {
        AlertDialog(
            onDismissRequest = { personToDelete = null },
            title = { Text("Remover pessoa?") },
            text = {
                Text("Remover '${pendingDeletePerson.name}' da lista de pessoas?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePerson(pendingDeletePerson.id)
                        personToDelete = null
                        focusedMode = null
                    }
                ) {
                    Text("Excluir", color = LobsTheme.colors.dangerText)
                }
            },
            dismissButton = {
                TextButton(onClick = { personToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun DebtsSummaryCard(
    totalReceivableCents: Long,
    totalPayableCents: Long,
    netCents: Long,
    openCount: Int,
    masked: Boolean
) {
    val netColor = if (netCents >= 0L) LobsTheme.colors.success else LobsTheme.colors.dangerText

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saldo de Acertos",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                Text(
                    text = "$openCount em aberto",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = CurrencyFormatter.formatBrl(netCents, showPositiveSign = netCents > 0L, masked = masked),
                style = LobsTextStyles.DisplayBalance,
                color = netColor
            )
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = RdsShapes.BorderWidth, color = LobsTheme.colors.border)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "A Receber",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                    Text(
                        text = CurrencyFormatter.formatBrl(totalReceivableCents, masked = masked),
                        style = LobsTextStyles.HeadlineSection,
                        color = LobsTheme.colors.success
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "A Pagar",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                    Text(
                        text = CurrencyFormatter.formatBrl(totalPayableCents, masked = masked),
                        style = LobsTextStyles.HeadlineSection,
                        color = LobsTheme.colors.dangerText
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedBillsCard(
    pendingCount: Int,
    urgentCount: Int,
    payableCents: Long,
    receivableCents: Long,
    masked: Boolean,
    onClick: () -> Unit
) {
    val avatarBg = when {
        urgentCount > 0 -> LobsTheme.colors.warningContainer
        payableCents > 0L -> LobsTheme.colors.creditContainer
        else -> LobsTheme.colors.muted
    }
    val avatarFg = when {
        urgentCount > 0 -> LobsTheme.colors.warning
        payableCents > 0L -> LobsTheme.colors.credit
        else -> LobsTheme.colors.mutedForeground
    }
    val subtitle = when {
        urgentCount > 0 -> "$urgentCount vencendo/atrasado(s) • $pendingCount lembrete(s)"
        pendingCount > 0 -> "$pendingCount boleto(s) em aberto • Toque para abrir"
        else -> "Aluguel, Luz, Gás... • Toque para cadastrar"
    }
    val amountText = when {
        payableCents > 0L -> "A pagar ${CurrencyFormatter.formatBrl(payableCents, masked = masked)}"
        receivableCents > 0L -> "A receber ${CurrencyFormatter.formatBrl(receivableCents, masked = masked)}"
        pendingCount > 0 -> "$pendingCount ativo(s)"
        else -> "Em dia"
    }
    val amountColor = when {
        payableCents > 0L && urgentCount > 0 -> LobsTheme.colors.warning
        payableCents > 0L -> LobsTheme.colors.dangerText
        receivableCents > 0L -> LobsTheme.colors.success
        else -> LobsTheme.colors.mutedForeground
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RdsShapes.RadiusXl))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = RdsShapes.BorderWidth,
            color = if (urgentCount > 0) LobsTheme.colors.warning else LobsTheme.colors.border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(avatarBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = avatarFg,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Boletos & Contas",
                        style = LobsTextStyles.TitleCard,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .background(LobsTheme.colors.muted, RoundedCornerShape(RdsShapes.RadiusSm))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Fixo",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = LobsTextStyles.CaptionMeta,
                    color = if (urgentCount > 0) LobsTheme.colors.warning else LobsTheme.colors.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = amountText,
                    style = LobsTextStyles.AmountRow,
                    color = amountColor
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Abrir boletos e lembretes",
                    tint = LobsTheme.colors.mutedForeground,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PersonSummaryCard(
    person: UnifiedPerson,
    masked: Boolean,
    onClick: () -> Unit
) {
    val avatarBg = when {
        person.netOpenCents > 0L -> LobsTheme.colors.successContainer
        person.netOpenCents < 0L -> LobsTheme.colors.dangerContainer
        else -> LobsTheme.colors.muted
    }
    val avatarFg = when {
        person.netOpenCents > 0L -> LobsTheme.colors.success
        person.netOpenCents < 0L -> LobsTheme.colors.dangerText
        else -> LobsTheme.colors.mutedForeground
    }
    val netText = when {
        person.netOpenCents > 0L -> "Te deve ${CurrencyFormatter.formatBrl(person.netOpenCents, masked = masked)}"
        person.netOpenCents < 0L -> "Você deve ${CurrencyFormatter.formatBrl(abs(person.netOpenCents), masked = masked)}"
        person.allDebts.isNotEmpty() -> "Quitado"
        else -> "Sem pendências"
    }
    val initials = person.displayName
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

    val subtitle = when {
        person.openCount > 0 && !person.notes.isNullOrBlank() ->
            "${person.openCount} item(ns) em aberto • ${person.notes}"
        person.openCount > 0 ->
            "${person.openCount} item(ns) em aberto"
        !person.notes.isNullOrBlank() ->
            "Sem pendências • ${person.notes}"
        else ->
            "Sem pendências • Toque para lançar"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RdsShapes.RadiusXl))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(RdsShapes.RadiusXl),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(RdsShapes.BorderWidth, LobsTheme.colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(avatarBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = LobsTextStyles.AmountRow,
                    fontWeight = FontWeight.Bold,
                    color = avatarFg
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = person.displayName,
                    style = LobsTextStyles.TitleCard,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = netText,
                    style = LobsTextStyles.AmountRow,
                    color = avatarFg
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Abrir itens de ${person.displayName}",
                    tint = LobsTheme.colors.mutedForeground,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PersonFocusedHeader(
    person: UnifiedPerson,
    masked: Boolean,
    onBack: () -> Unit,
    onAddItemClick: () -> Unit,
    onDeletePersonClick: (() -> Unit)?
) {
    val netColor = when {
        person.netOpenCents > 0L -> LobsTheme.colors.success
        person.netOpenCents < 0L -> LobsTheme.colors.dangerText
        else -> LobsTheme.colors.mutedForeground
    }
    val netLabel = when {
        person.netOpenCents > 0L -> "Te deve ${CurrencyFormatter.formatBrl(person.netOpenCents, masked = masked)}"
        person.netOpenCents < 0L -> "Você deve ${CurrencyFormatter.formatBrl(abs(person.netOpenCents), masked = masked)}"
        else -> "Sem saldo em aberto"
    }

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
                        contentDescription = "Voltar para Pessoas",
                        tint = LobsTheme.colors.credit,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Pessoas",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.credit
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onDeletePersonClick != null) {
                        IconButton(
                            onClick = onDeletePersonClick,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remover pessoa",
                                tint = LobsTheme.colors.mutedForeground,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(RdsShapes.RadiusSm))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(onClick = onAddItemClick)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Novo item",
                                style = LobsTextStyles.CaptionMeta,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = person.displayName,
                    style = LobsTextStyles.TitleCard,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!person.notes.isNullOrBlank()) {
                    Text(
                        text = person.notes,
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${person.openCount} item(ns) em aberto",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                Text(
                    text = netLabel,
                    style = LobsTextStyles.AmountRow,
                    color = netColor
                )
            }
        }
    }
}

@Composable
private fun PersonalDebtRow(
    debt: PersonalDebt,
    masked: Boolean,
    onSettleClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isReceivable = debt.direction == DebtDirection.RECEIVABLE
    val isSettled = debt.status == DebtStatus.SETTLED
    val badgeBg = when {
        isSettled -> LobsTheme.colors.muted
        isReceivable -> LobsTheme.colors.successContainer
        else -> LobsTheme.colors.dangerContainer
    }
    val badgeFg = when {
        isSettled -> LobsTheme.colors.mutedForeground
        isReceivable -> LobsTheme.colors.success
        else -> LobsTheme.colors.dangerText
    }
    val badgeLabel = when {
        isSettled -> "Quitado"
        isReceivable -> "A receber"
        else -> "A pagar"
    }
    val displayAmount = if (isSettled) debt.amountCents else debt.remainingCents
    val amountColor = when {
        isSettled -> LobsTheme.colors.mutedForeground
        isReceivable -> LobsTheme.colors.success
        else -> LobsTheme.colors.dangerText
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(badgeBg, RoundedCornerShape(RdsShapes.RadiusSm))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeLabel,
                        style = LobsTextStyles.CaptionMeta,
                        color = badgeFg
                    )
                }
                Text(
                    text = debt.title,
                    style = LobsTextStyles.BodyItem,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormatter.formatBrl(displayAmount, masked = masked),
                    style = LobsTextStyles.AmountRow,
                    color = amountColor
                )
                if (!isSettled && debt.settledCents > 0L) {
                    Text(
                        text = "Abatido ${CurrencyFormatter.formatBrl(debt.settledCents, masked = masked)} de ${CurrencyFormatter.formatBrl(debt.amountCents, masked = masked)}",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
            }
        }

        val metaParts = buildList {
            debt.expectedDate?.let { add("Previsto ${it.format(debtShortDate)}") }
            if (debt.tags.isNotEmpty()) add(debt.tags.joinToString(" • "))
        }
        if (metaParts.isNotEmpty()) {
            Text(
                text = metaParts.joinToString(" • "),
                style = LobsTextStyles.CaptionMeta,
                color = LobsTheme.colors.mutedForeground
            )
        }
        if (!debt.notes.isNullOrBlank()) {
            Text(
                text = debt.notes,
                style = LobsTextStyles.CaptionMeta,
                color = LobsTheme.colors.mutedForeground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remover acerto",
                    tint = LobsTheme.colors.mutedForeground,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (!isSettled) {
                OutlinedButton(
                    onClick = onSettleClick,
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                ) {
                    Text("Abater / Quitar")
                }
            }
        }
    }
}

@Composable
private fun AddPersonDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, notes: String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova pessoa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    placeholder = { Text("Ex: Mãe, João, Sogros") },
                    singleLine = true,
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observação (opcional)") },
                    placeholder = { Text("Ex: Pix, acerto todo dia 5") },
                    singleLine = true,
                    shape = RoundedCornerShape(RdsShapes.RadiusLg)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), notes.trim().takeIf { it.isNotEmpty() }) },
                enabled = !isSubmitting && name.isNotBlank()
            ) {
                Text(if (isSubmitting) "Salvando..." else "Criar pessoa")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddDebtSheet(
    lockedPersonName: String?,
    prefill: DebtPrefill?,
    existingPeople: List<String>,
    goals: List<Goal>,
    availableTags: List<String>,
    isSubmitting: Boolean,
    onRequestNewPerson: ((String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        personName: String,
        title: String,
        direction: DebtDirection,
        amountCents: Long,
        expectedDate: LocalDate?,
        tags: List<String>,
        notes: String?,
        linkedTransactionId: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { LocalDate.now() }

    var direction by remember { mutableStateOf(DebtDirection.RECEIVABLE) }
    var personName by remember(lockedPersonName) { mutableStateOf(lockedPersonName.orEmpty()) }
    var title by remember(prefill) { mutableStateOf(prefill?.title.orEmpty()) }
    var amountInput by remember(prefill) {
        mutableStateOf(prefill?.let { centsToEditableBrl(it.amountCents) }.orEmpty())
    }
    var selectedDate by remember { mutableStateOf<LocalDate?>(today.plusDays(30)) }
    var selectedTags by remember(prefill) {
        mutableStateOf(prefill?.tags.orEmpty().distinct())
    }
    var notes by remember { mutableStateOf("") }

    val amountCents = CurrencyFormatter.parseBrlInputToCents(amountInput)
    val canSubmit = !isSubmitting &&
        personName.isNotBlank() &&
        title.isNotBlank() &&
        amountCents != null &&
        amountCents > 0L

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
                text = if (lockedPersonName != null) "Novo item • $lockedPersonName" else "Novo Acerto",
                style = LobsTextStyles.HeadlineSection,
                color = MaterialTheme.colorScheme.onSurface
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(
                    "Me devem" to DebtDirection.RECEIVABLE,
                    "Estou devendo" to DebtDirection.PAYABLE
                )
                options.forEachIndexed { index, (label, dir) ->
                    SegmentedButton(
                        selected = direction == dir,
                        onClick = { direction = dir },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = options.size
                        )
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            if (lockedPersonName == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pessoa",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
                        TextButton(
                            onClick = {
                                onRequestNewPerson { createdName ->
                                    personName = createdName
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Nova pessoa")
                        }
                    }

                    if (existingPeople.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            existingPeople.forEach { person ->
                                FilterChip(
                                    selected = personName.trim().equals(person, ignoreCase = true),
                                    onClick = { personName = person },
                                    label = { Text(person) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = personName,
                        onValueChange = { personName = it },
                        label = { Text("Ou digite o nome") },
                        placeholder = { Text("Ex: Mãe, João, Sogros") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(RdsShapes.RadiusLg)
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Descrição") },
                placeholder = { Text("Ex: Compra farmácia no meu cartão") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Valor (R$)") },
                placeholder = { Text("0,00") },
                textStyle = LobsTextStyles.HeadlineSection,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Previsão de acerto",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                val dateChoices = listOf(
                    "Sem data" to null,
                    "Hoje (${today.format(debtShortDate)})" to today,
                    "+7d (${today.plusDays(7).format(debtShortDate)})" to today.plusDays(7),
                    "+15d (${today.plusDays(15).format(debtShortDate)})" to today.plusDays(15),
                    "+30d (${today.plusMonths(1).format(debtShortDate)})" to today.plusMonths(1)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dateChoices) { (label, date) ->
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

            HorizontalDivider(thickness = RdsShapes.BorderWidth, color = LobsTheme.colors.border)

            TagPickerSection(
                selectedTags = selectedTags,
                goals = goals,
                availableTags = availableTags,
                onTagsChange = { selectedTags = it }
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Observações (opcional)") },
                placeholder = { Text("Detalhes para lembrar na hora de cobrar/pagar") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val cents = amountCents ?: return@Button
                    onSave(
                        personName.trim(),
                        title.trim(),
                        direction,
                        cents,
                        selectedDate,
                        selectedTags,
                        notes.trim().takeIf { it.isNotEmpty() },
                        prefill?.linkedTransactionId
                    )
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
                Text(if (isSubmitting) "Salvando..." else "Salvar Acerto")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettleDebtSheet(
    debt: PersonalDebt,
    accounts: List<Account>,
    masked: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        settleAmountCents: Long,
        accountId: String?,
        recordInAccount: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountInput by remember(debt.id) {
        mutableStateOf(centsToEditableBrl(debt.remainingCents))
    }
    var recordInAccount by remember { mutableStateOf(accounts.isNotEmpty()) }
    var selectedAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }

    val parsedCents = CurrencyFormatter.parseBrlInputToCents(amountInput)
    val canSubmit = !isSubmitting &&
        parsedCents != null &&
        parsedCents > 0L &&
        (!recordInAccount || selectedAccountId != null)

    val actionVerb = if (debt.direction == DebtDirection.RECEIVABLE) {
        "Lançar entrada na conta bancária"
    } else {
        "Lançar saída na conta bancária"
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
                text = "Abater / Quitar Acerto",
                style = LobsTextStyles.HeadlineSection,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${debt.personName} • ${debt.title}",
                    style = LobsTextStyles.TitleCard,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Restante: ${CurrencyFormatter.formatBrl(debt.remainingCents, masked = masked)} (Total ${CurrencyFormatter.formatBrl(debt.amountCents, masked = masked)})",
                    style = LobsTextStyles.CaptionMeta,
                    color = LobsTheme.colors.mutedForeground
                )
                debt.expectedDate?.let {
                    Text(
                        text = "Previsão: ${it.format(debtFullDate)}",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
            }

            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Valor do abate (R$)") },
                textStyle = LobsTextStyles.HeadlineSection,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RdsShapes.RadiusLg)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = actionVerb,
                        style = LobsTextStyles.BodyItem,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Atualiza automaticamente o saldo da conta e registra no Cronograma",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.mutedForeground
                    )
                }
                Switch(
                    checked = recordInAccount,
                    onCheckedChange = { recordInAccount = it }
                )
            }

            if (recordInAccount) {
                if (accounts.isEmpty()) {
                    Text(
                        text = "Cadastre uma conta na aba Análises ou desative a opção acima.",
                        style = LobsTextStyles.CaptionMeta,
                        color = LobsTheme.colors.dangerText
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Conta",
                            style = LobsTextStyles.CaptionMeta,
                            color = LobsTheme.colors.mutedForeground
                        )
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

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val cents = parsedCents ?: return@Button
                    onConfirm(cents, if (recordInAccount) selectedAccountId else null, recordInAccount)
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
                Text(if (isSubmitting) "Confirmando..." else "Confirmar Abate")
            }
        }
    }
}

private fun centsToEditableBrl(cents: Long): String {
    val safe = cents.coerceAtLeast(0L)
    val whole = safe / 100L
    val frac = (safe % 100L).toString().padStart(2, '0')
    return "$whole,$frac"
}
