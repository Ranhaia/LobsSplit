package com.lobslab.lobssplit.data.firestore

import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.WriteBatch
import com.lobslab.lobssplit.data.firestore.FirestoreMappers.toAccount
import com.lobslab.lobssplit.data.firestore.FirestoreMappers.toCreditCard
import com.lobslab.lobssplit.data.firestore.FirestoreMappers.toDebtPerson
import com.lobslab.lobssplit.data.firestore.FirestoreMappers.toFiscalReceipt
import com.lobslab.lobssplit.data.firestore.FirestoreMappers.toGoal
import com.lobslab.lobssplit.data.firestore.FirestoreMappers.toInvoice
import com.lobslab.lobssplit.data.firestore.FirestoreMappers.toNoonUtcTimestamp
import com.lobslab.lobssplit.data.firestore.FirestoreMappers.toPersonalDebt
import com.lobslab.lobssplit.data.firestore.FirestoreMappers.toScheduledBill
import com.lobslab.lobssplit.data.firestore.FirestoreMappers.toTransaction
import com.lobslab.lobssplit.domain.calculator.BestCardCalculator
import com.lobslab.lobssplit.domain.model.Account
import com.lobslab.lobssplit.domain.model.AccountType
import com.lobslab.lobssplit.domain.model.BillStatus
import com.lobslab.lobssplit.domain.model.CreditCard
import com.lobslab.lobssplit.domain.model.DataSource
import com.lobslab.lobssplit.domain.model.DebtDirection
import com.lobslab.lobssplit.domain.model.DebtPerson
import com.lobslab.lobssplit.domain.model.DebtStatus
import com.lobslab.lobssplit.domain.model.FiscalReceipt
import com.lobslab.lobssplit.domain.model.Goal
import com.lobslab.lobssplit.domain.model.Invoice
import com.lobslab.lobssplit.domain.model.InvoiceStatus
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.domain.model.PaymentMethod
import com.lobslab.lobssplit.domain.model.PersonalDebt
import com.lobslab.lobssplit.domain.model.ReceiptLineItem
import com.lobslab.lobssplit.domain.model.ReceiptSourceType
import com.lobslab.lobssplit.domain.model.RecurrenceRule
import com.lobslab.lobssplit.domain.model.ScheduledBill
import com.lobslab.lobssplit.domain.model.Transaction
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreHouseholdRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private val _firestoreError = MutableStateFlow<String?>(null)
    val firestoreError: StateFlow<String?> = _firestoreError.asStateFlow()
    companion object {
        const val DEFAULT_HOUSEHOLD_ID = "default_couple"
    }

    private fun householdRef(householdId: String = DEFAULT_HOUSEHOLD_ID) =
        firestore.collection("households").document(householdId)

    private fun accountsRef(householdId: String = DEFAULT_HOUSEHOLD_ID) =
        householdRef(householdId).collection("accounts")

    private fun cardsRef(householdId: String = DEFAULT_HOUSEHOLD_ID) =
        householdRef(householdId).collection("creditCards")

    private fun invoicesRef(householdId: String = DEFAULT_HOUSEHOLD_ID) =
        householdRef(householdId).collection("invoices")

    private fun billsRef(householdId: String = DEFAULT_HOUSEHOLD_ID) =
        householdRef(householdId).collection("scheduledBills")

    private fun transactionsRef(householdId: String = DEFAULT_HOUSEHOLD_ID) =
        householdRef(householdId).collection("transactions")

    private fun goalsRef(householdId: String = DEFAULT_HOUSEHOLD_ID) =
        householdRef(householdId).collection("goals")

    private fun personalDebtsRef(householdId: String = DEFAULT_HOUSEHOLD_ID) =
        householdRef(householdId).collection("personalDebts")

    private fun debtPeopleRef(householdId: String = DEFAULT_HOUSEHOLD_ID) =
        householdRef(householdId).collection("debtPeople")

    private fun fiscalReceiptsRef(householdId: String = DEFAULT_HOUSEHOLD_ID) =
        householdRef(householdId).collection("fiscalReceipts")

    fun observeAccounts(): Flow<List<Account>> = observeCollection(
        query = accountsRef().orderBy("name", Query.Direction.ASCENDING),
        mapper = { it.toAccount() }
    )

    fun observeCreditCards(): Flow<List<CreditCard>> = observeCollection(
        query = cardsRef().orderBy("name", Query.Direction.ASCENDING),
        mapper = { it.toCreditCard() }
    )

    fun observeInvoices(): Flow<List<Invoice>> = observeCollection(
        query = invoicesRef().orderBy("dueDate", Query.Direction.ASCENDING),
        mapper = { it.toInvoice() }
    )

    fun observeScheduledBills(): Flow<List<ScheduledBill>> = observeCollection(
        query = billsRef().orderBy("dueDate", Query.Direction.ASCENDING),
        mapper = { it.toScheduledBill() }
    )

    fun observeTransactions(): Flow<List<Transaction>> = observeCollection(
        query = transactionsRef().orderBy("date", Query.Direction.DESCENDING),
        mapper = { it.toTransaction() }
    )

    fun observeGoals(): Flow<List<Goal>> = observeCollection(
        query = goalsRef().orderBy("title", Query.Direction.ASCENDING),
        mapper = { it.toGoal() }
    )

    fun observePersonalDebts(): Flow<List<PersonalDebt>> = observeCollection(
        query = personalDebtsRef().orderBy("createdAt", Query.Direction.DESCENDING),
        mapper = { it.toPersonalDebt() }
    )

    fun observeDebtPeople(): Flow<List<DebtPerson>> = observeCollection(
        query = debtPeopleRef().orderBy("name", Query.Direction.ASCENDING),
        mapper = { it.toDebtPerson() }
    )

    fun observeFiscalReceipts(): Flow<List<FiscalReceipt>> = observeCollection(
        query = fiscalReceiptsRef().orderBy("issueDate", Query.Direction.DESCENDING),
        mapper = { it.toFiscalReceipt() }
    )

    suspend fun ensureHouseholdMember(
        uid: String,
        email: String,
        displayName: String
    ): Result<Unit> = runCatching {
        val docRef = householdRef()
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val payload = hashMapOf<String, Any?>(
                "memberUids" to listOf(uid),
                "memberEmails" to listOf(email),
                "memberNames" to mapOf(uid to displayName.take(60)),
                "currency" to "BRL"
            )
            docRef.set(payload).await()
        } else {
            val existingUids = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
            val existingEmails = (snap.get("memberEmails") as? List<*>)?.filterIsInstance<String>().orEmpty()
            if (uid !in existingUids && existingUids.size < 2) {
                val updatedUids = (existingUids + uid).distinct().take(2)
                val updatedEmails = (existingEmails + email).distinct().take(2)
                val existingNames = (snap.get("memberNames") as? Map<*, *>)
                    ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
                    ?.toMap()
                    .orEmpty()
                    .toMutableMap()
                existingNames[uid] = displayName.take(60)
                docRef.update(
                    mapOf(
                        "memberUids" to updatedUids,
                        "memberEmails" to updatedEmails,
                        "memberNames" to existingNames
                    )
                ).await()
            }
        }
    }

    suspend fun addAccount(
        name: String,
        institutionName: String,
        type: AccountType,
        ownerUid: String,
        balanceCents: Long,
        includeInRealBalance: Boolean = true
    ): Result<Unit> = runCatching {
        val docRef = accountsRef().document()
        val payload = hashMapOf<String, Any?>(
            "name" to name.trim().take(80),
            "institutionName" to institutionName.trim().take(80),
            "type" to type.name,
            "ownerUid" to ownerUid,
            "balanceCents" to balanceCents,
            "includeInRealBalance" to includeInRealBalance,
            "source" to DataSource.MANUAL.name
        )
        docRef.set(payload).await()
    }

    suspend fun addCreditCard(
        name: String,
        institutionName: String,
        lastFourDigits: String?,
        ownerUid: String,
        closingDay: Int,
        dueDay: Int,
        limitCents: Long
    ): Result<Unit> = runCatching {
        val docRef = cardsRef().document()
        val cleanDigits = lastFourDigits?.filter { it.isDigit() }?.takeIf { it.length == 4 }
        val payload = hashMapOf<String, Any?>(
            "name" to name.trim().take(80),
            "institutionName" to institutionName.trim().take(80),
            "lastFourDigits" to cleanDigits,
            "ownerUid" to ownerUid,
            "closingDay" to closingDay.coerceIn(1, 31),
            "dueDay" to dueDay.coerceIn(1, 31),
            "limitCents" to limitCents.coerceAtLeast(0L),
            "source" to DataSource.MANUAL.name,
            "isActive" to true
        )
        docRef.set(payload).await()
    }

    suspend fun addGoal(
        title: String,
        targetCents: Long,
        currentCents: Long,
        deductFromFreeBalance: Boolean
    ): Result<Unit> = runCatching {
        val docRef = goalsRef().document()
        val safeTarget = targetCents.coerceAtLeast(1L)
        val safeCurrent = currentCents.coerceAtLeast(0L)
        val payload = hashMapOf<String, Any?>(
            "title" to title.trim().take(100),
            "targetCents" to safeTarget,
            "currentCents" to safeCurrent,
            "deductFromFreeBalance" to deductFromFreeBalance,
            "isCompleted" to (safeCurrent >= safeTarget)
        )
        docRef.set(payload).await()
    }

    suspend fun addQuickTransaction(
        title: String,
        direction: MoneyDirection,
        paymentMethod: PaymentMethod,
        amountCents: Long,
        date: LocalDate,
        accountId: String?,
        card: CreditCard?,
        existingInvoices: List<Invoice>,
        tags: List<String>,
        notes: String? = null,
        createdByUid: String
    ): Result<Unit> = runCatching {
        require(amountCents >= 0L) { "Valor não pode ser negativo." }
        val batch = firestore.batch()
        appendTransactionToBatch(
            batch = batch,
            title = title,
            direction = direction,
            paymentMethod = paymentMethod,
            amountCents = amountCents,
            date = date,
            accountId = accountId,
            card = card,
            existingInvoices = existingInvoices,
            tags = tags,
            notes = notes,
            createdByUid = createdByUid
        )
        batch.commit().await()
    }

    private fun appendTransactionToBatch(
        batch: WriteBatch,
        title: String,
        direction: MoneyDirection,
        paymentMethod: PaymentMethod,
        amountCents: Long,
        date: LocalDate,
        accountId: String?,
        card: CreditCard?,
        existingInvoices: List<Invoice>,
        tags: List<String>,
        notes: String?,
        createdByUid: String
    ): String {
        val cleanTags = sanitizeTags(tags)
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
        val txRef = transactionsRef().document()

        var targetInvoiceId: String? = null
        if (paymentMethod == PaymentMethod.CREDIT_CARD) {
            val selectedCard = requireNotNull(card) { "Selecione um cartão de crédito." }
            val evaluation = BestCardCalculator.evaluateCard(selectedCard, date)
            val monthKey = YearMonth.from(evaluation.targetDueDate).toString()
            targetInvoiceId = "${selectedCard.id}_$monthKey"
            val invoiceRef = invoicesRef().document(targetInvoiceId)
            val existingInvoice = existingInvoices.firstOrNull { it.id == targetInvoiceId }

            if (existingInvoice != null) {
                batch.update(invoiceRef, "totalCents", FieldValue.increment(amountCents))
            } else {
                val invoicePayload = hashMapOf<String, Any?>(
                    "cardId" to selectedCard.id,
                    "monthKey" to monthKey,
                    "closingDate" to evaluation.targetClosingDate.toNoonUtcTimestamp(),
                    "dueDate" to evaluation.targetDueDate.toNoonUtcTimestamp(),
                    "totalCents" to amountCents,
                    "status" to InvoiceStatus.OPEN.name,
                    "source" to "CALCULATED"
                )
                batch.set(invoiceRef, invoicePayload)
            }
        } else {
            val selectedAccountId = requireNotNull(accountId) { "Selecione uma conta bancária." }
            val delta = when (direction) {
                MoneyDirection.INCOME -> amountCents
                MoneyDirection.EXPENSE -> -amountCents
                MoneyDirection.TRANSFER -> 0L
            }
            if (delta != 0L) {
                batch.update(
                    accountsRef().document(selectedAccountId),
                    "balanceCents",
                    FieldValue.increment(delta)
                )
            }
        }

        val txPayload = hashMapOf<String, Any?>(
            "title" to title.trim().take(120),
            "direction" to direction.name,
            "paymentMethod" to paymentMethod.name,
            "amountCents" to amountCents,
            "date" to date.toNoonUtcTimestamp(),
            "accountId" to if (paymentMethod == PaymentMethod.CREDIT_CARD) null else accountId,
            "cardId" to if (paymentMethod == PaymentMethod.CREDIT_CARD) card?.id else null,
            "invoiceId" to targetInvoiceId,
            "tags" to cleanTags,
            "notes" to cleanNotes,
            "createdByUid" to createdByUid,
            "source" to DataSource.MANUAL.name,
            "createdAt" to Timestamp.now()
        )
        batch.set(txRef, txPayload)
        return txRef.id
    }

    suspend fun addScheduledBill(
        title: String,
        direction: MoneyDirection,
        amountCents: Long,
        dueDate: LocalDate,
        accountId: String?,
        barcode: String?,
        recurrenceRule: RecurrenceRule,
        installmentTotal: Int?,
        tags: List<String>,
        createdByUid: String
    ): Result<Unit> = runCatching {
        require(direction != MoneyDirection.TRANSFER) { "Boleto/previsão deve ser despesa ou receita." }
        require(amountCents >= 0L) { "Valor não pode ser negativo." }

        val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }.take(15).map { it.take(32) }
        val cleanBarcode = barcode?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
        val batch = firestore.batch()
        val groupId = if (recurrenceRule != RecurrenceRule.NONE) {
            UUID.randomUUID().toString().replace("-", "").take(24)
        } else {
            null
        }

        val count = when (recurrenceRule) {
            RecurrenceRule.NONE -> 1
            RecurrenceRule.MONTHLY -> 6
            RecurrenceRule.INSTALLMENT -> (installmentTotal ?: 2).coerceIn(2, 60)
        }

        for (index in 1..count) {
            val billRef = billsRef().document()
            val itemDate = dueDate.plusMonths((index - 1).toLong())
            val itemTitle = if (recurrenceRule == RecurrenceRule.INSTALLMENT) {
                "${title.trim()} ($index/$count)".take(120)
            } else {
                title.trim().take(120)
            }
            val payload = hashMapOf<String, Any?>(
                "title" to itemTitle,
                "direction" to direction.name,
                "amountCents" to amountCents,
                "dueDate" to itemDate.toNoonUtcTimestamp(),
                "status" to BillStatus.PLANNED.name,
                "barcode" to if (index == 1) cleanBarcode else null,
                "accountId" to accountId,
                "recurrenceRule" to recurrenceRule.name,
                "recurrenceGroupId" to groupId,
                "installmentNumber" to if (recurrenceRule == RecurrenceRule.INSTALLMENT) index else null,
                "installmentTotal" to if (recurrenceRule == RecurrenceRule.INSTALLMENT) count else null,
                "tags" to cleanTags,
                "createdByUid" to createdByUid
            )
            batch.set(billRef, payload)
        }

        batch.commit().await()
    }

    suspend fun markBillAsPaid(
        bill: ScheduledBill,
        accountId: String,
        paidByUid: String
    ): Result<Unit> = runCatching {
        val batch = firestore.batch()
        val billRef = billsRef().document(bill.id)
        val txRef = transactionsRef().document()
        val nowTs = Timestamp.now()
        val paymentMethod = if (bill.direction == MoneyDirection.INCOME) {
            PaymentMethod.DEBIT_PIX
        } else {
            PaymentMethod.BOLETO
        }
        val delta = when (bill.direction) {
            MoneyDirection.INCOME -> bill.amountCents
            MoneyDirection.EXPENSE -> -bill.amountCents
            MoneyDirection.TRANSFER -> 0L
        }

        batch.update(
            billRef,
            mapOf(
                "status" to BillStatus.PAID.name,
                "paidAt" to nowTs,
                "reconciledTransactionId" to txRef.id,
                "accountId" to accountId
            )
        )

        val txPayload = hashMapOf<String, Any?>(
            "title" to bill.title.take(120),
            "direction" to bill.direction.name,
            "paymentMethod" to paymentMethod.name,
            "amountCents" to bill.amountCents,
            "date" to LocalDate.now().toNoonUtcTimestamp(),
            "accountId" to accountId,
            "scheduledBillId" to bill.id,
            "tags" to bill.tags.take(15),
            "createdByUid" to paidByUid,
            "source" to DataSource.MANUAL.name,
            "createdAt" to nowTs
        )
        batch.set(txRef, txPayload)

        if (delta != 0L) {
            batch.update(
                accountsRef().document(accountId),
                "balanceCents",
                FieldValue.increment(delta)
            )
        }

        batch.commit().await()
    }

    suspend fun updateTransactionTags(
        transactionId: String,
        tags: List<String>
    ): Result<Unit> = runCatching {
        val cleanTags = sanitizeTags(tags)
        transactionsRef().document(transactionId)
            .update("tags", cleanTags)
            .await()
    }

    suspend fun addPersonalDebt(
        personName: String,
        title: String,
        direction: DebtDirection,
        amountCents: Long,
        expectedDate: LocalDate?,
        tags: List<String>,
        notes: String?,
        linkedTransactionId: String?,
        createdByUid: String
    ): Result<Unit> = runCatching {
        require(personName.isNotBlank()) { "Informe o nome da pessoa." }
        require(title.isNotBlank()) { "Informe a descrição do acerto." }
        require(amountCents > 0L) { "Valor deve ser maior que zero." }

        val cleanTags = sanitizeTags(tags)
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
        val cleanLinkedTxId = linkedTransactionId?.trim()?.takeIf { it.isNotEmpty() }?.take(128)
        val payload = hashMapOf<String, Any?>(
            "personName" to personName.trim().take(80),
            "title" to title.trim().take(120),
            "direction" to direction.name,
            "amountCents" to amountCents,
            "settledCents" to 0L,
            "expectedDate" to expectedDate?.toNoonUtcTimestamp(),
            "status" to DebtStatus.OPEN.name,
            "tags" to cleanTags,
            "notes" to cleanNotes,
            "linkedTransactionId" to cleanLinkedTxId,
            "createdByUid" to createdByUid,
            "createdAt" to Timestamp.now()
        )
        personalDebtsRef().document().set(payload).await()
    }

    suspend fun settlePersonalDebt(
        debt: PersonalDebt,
        settleAmountCents: Long,
        accountId: String?,
        recordInAccount: Boolean,
        settledByUid: String
    ): Result<Unit> = runCatching {
        require(settleAmountCents > 0L) { "Valor do abate deve ser maior que zero." }
        val effectiveSettle = settleAmountCents.coerceAtMost(debt.remainingCents)
        require(effectiveSettle > 0L) { "Este acerto já está quitado." }
        if (recordInAccount) {
            require(!accountId.isNullOrBlank()) { "Selecione uma conta bancária." }
        }

        val batch = firestore.batch()
        val debtRef = personalDebtsRef().document(debt.id)
        val newSettled = (debt.settledCents + effectiveSettle).coerceAtMost(debt.amountCents)
        val newStatus = if (newSettled >= debt.amountCents) DebtStatus.SETTLED else DebtStatus.OPEN

        batch.update(
            debtRef,
            mapOf(
                "settledCents" to newSettled,
                "status" to newStatus.name
            )
        )

        if (recordInAccount && !accountId.isNullOrBlank()) {
            val txRef = transactionsRef().document()
            val txDirection = if (debt.direction == DebtDirection.RECEIVABLE) {
                MoneyDirection.INCOME
            } else {
                MoneyDirection.EXPENSE
            }
            val delta = if (debt.direction == DebtDirection.RECEIVABLE) {
                effectiveSettle
            } else {
                -effectiveSettle
            }
            val txPayload = hashMapOf<String, Any?>(
                "title" to "Acerto ${debt.personName}: ${debt.title}".take(120),
                "direction" to txDirection.name,
                "paymentMethod" to PaymentMethod.DEBIT_PIX.name,
                "amountCents" to effectiveSettle,
                "date" to LocalDate.now().toNoonUtcTimestamp(),
                "accountId" to accountId,
                "tags" to sanitizeTags(debt.tags),
                "createdByUid" to settledByUid,
                "source" to DataSource.MANUAL.name,
                "createdAt" to Timestamp.now()
            )
            batch.set(txRef, txPayload)
            batch.update(
                accountsRef().document(accountId),
                "balanceCents",
                FieldValue.increment(delta)
            )
        }

        batch.commit().await()
    }

    suspend fun deletePersonalDebt(debtId: String): Result<Unit> = runCatching {
        personalDebtsRef().document(debtId).delete().await()
    }

    suspend fun addDebtPerson(
        name: String,
        notes: String?,
        createdByUid: String
    ): Result<Unit> = runCatching {
        val cleanName = name.trim().take(80)
        require(cleanName.isNotEmpty()) { "Informe o nome da pessoa." }
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
        val payload = hashMapOf<String, Any?>(
            "name" to cleanName,
            "notes" to cleanNotes,
            "createdByUid" to createdByUid,
            "createdAt" to Timestamp.now()
        )
        debtPeopleRef().document().set(payload).await()
    }

    suspend fun deleteDebtPerson(personId: String): Result<Unit> = runCatching {
        debtPeopleRef().document(personId).delete().await()
    }

    suspend fun saveFiscalReceipt(
        accessKey: String?,
        sourceType: ReceiptSourceType,
        rawQrContent: String,
        merchantName: String,
        merchantCnpj: String?,
        issueDate: LocalDate,
        totalCents: Long,
        items: List<ReceiptLineItem>,
        tags: List<String>,
        linkedTransaction: Transaction?,
        createTransaction: Boolean,
        paymentMethod: PaymentMethod,
        accountId: String?,
        card: CreditCard?,
        existingInvoices: List<Invoice>,
        createdByUid: String
    ): Result<Unit> = runCatching {
        val cleanMerchant = merchantName.trim().take(120)
        require(cleanMerchant.isNotEmpty()) { "Informe o nome do estabelecimento." }
        require(totalCents > 0L) { "Valor da nota deve ser maior que zero." }

        val cleanKey = accessKey?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
        val docId = if (cleanKey != null) {
            "nfe_${cleanKey.replace(Regex("[^a-zA-Z0-9_-]"), "")}"
        } else {
            UUID.randomUUID().toString()
        }
        val receiptRef = fiscalReceiptsRef().document(docId)
        val existingSnap = runCatching { receiptRef.get().await() }.getOrNull()
        val preservedCreator = existingSnap?.takeIf { it.exists() }?.getString("createdByUid") ?: createdByUid
        val preservedCreatedAt = existingSnap?.takeIf { it.exists() }?.getTimestamp("createdAt") ?: Timestamp.now()

        val cleanTags = sanitizeTags(tags)
        val limitedItems = items.take(80).map { item ->
            mapOf(
                "name" to item.name.trim().take(120).ifEmpty { "Item" },
                "quantityText" to item.quantityText.trim().take(32),
                "totalCents" to item.totalCents.coerceAtLeast(0L)
            )
        }
        val itemsSummary = if (items.isNotEmpty()) {
            val preview = items.take(4).joinToString(", ") { it.name.trim().take(30) }
            val extra = if (items.size > 4) ", ..." else ""
            "NF $cleanMerchant (${items.size} itens: $preview$extra)"
        } else {
            "NF $cleanMerchant"
        }.take(500)

        val batch = firestore.batch()
        val effectiveTxId: String? = when {
            linkedTransaction != null -> {
                val mergedTags = sanitizeTags(linkedTransaction.tags + cleanTags)
                val mergedNotes = when {
                    linkedTransaction.notes.isNullOrBlank() -> itemsSummary
                    linkedTransaction.notes.startsWith("NF ") -> itemsSummary
                    else -> "${linkedTransaction.notes} • $itemsSummary".take(500)
                }
                batch.update(
                    transactionsRef().document(linkedTransaction.id),
                    mapOf(
                        "tags" to mergedTags,
                        "notes" to mergedNotes
                    )
                )
                linkedTransaction.id
            }
            createTransaction -> {
                appendTransactionToBatch(
                    batch = batch,
                    title = cleanMerchant,
                    direction = MoneyDirection.EXPENSE,
                    paymentMethod = paymentMethod,
                    amountCents = totalCents,
                    date = issueDate,
                    accountId = accountId,
                    card = card,
                    existingInvoices = existingInvoices,
                    tags = cleanTags,
                    notes = itemsSummary,
                    createdByUid = createdByUid
                )
            }
            else -> null
        }

        val cleanRawQr = rawQrContent.trim().ifEmpty { cleanKey ?: cleanMerchant }.take(1000)
        val cleanCnpj = merchantCnpj?.trim()?.takeIf { it.isNotEmpty() }?.take(20)
        val receiptPayload = hashMapOf<String, Any?>(
            "accessKey" to cleanKey,
            "sourceType" to sourceType.name,
            "rawQrContent" to cleanRawQr,
            "merchantName" to cleanMerchant,
            "merchantCnpj" to cleanCnpj,
            "issueDate" to issueDate.toNoonUtcTimestamp(),
            "totalCents" to totalCents,
            "itemsCount" to items.size.coerceIn(0, 500),
            "items" to limitedItems,
            "linkedTransactionId" to effectiveTxId,
            "tags" to cleanTags,
            "createdByUid" to preservedCreator,
            "createdAt" to preservedCreatedAt
        )
        batch.set(receiptRef, receiptPayload)
        batch.commit().await()
    }

    private fun sanitizeTags(tags: List<String>): List<String> =
        tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(15).map { it.take(32) }

    private fun <T> observeCollection(
        query: Query,
        mapper: (DocumentSnapshot) -> T?
    ): Flow<List<T>> = callbackFlow {
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                _firestoreError.value = error.localizedMessage ?: "Erro ao sincronizar com o Firestore."
                return@addSnapshotListener
            }
            if (snapshot != null) {
                _firestoreError.value = null
                val items = snapshot.documents.mapNotNull(mapper)
                trySend(items)
            }
        }
        awaitClose { registration.remove() }
    }

    @Suppress("unused")
    private fun CollectionReference.unusedMarker() = Unit
}
