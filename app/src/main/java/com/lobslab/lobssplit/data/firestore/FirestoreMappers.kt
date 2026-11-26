package com.lobslab.lobssplit.data.firestore

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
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
import com.lobslab.lobssplit.domain.model.PluggyOwnerSlot
import com.lobslab.lobssplit.domain.model.ReceiptLineItem
import com.lobslab.lobssplit.domain.model.ReceiptSourceType
import com.lobslab.lobssplit.domain.model.RecurrenceRule
import com.lobslab.lobssplit.domain.model.ScheduledBill
import com.lobslab.lobssplit.domain.model.SubCard
import com.lobslab.lobssplit.domain.model.Transaction
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date

internal object FirestoreMappers {

    fun LocalDate.toNoonUtcTimestamp(): Timestamp {
        val instant = atTime(12, 0).toInstant(ZoneOffset.UTC)
        return Timestamp(Date.from(instant))
    }

    fun Timestamp?.toLocalDateOrToday(): LocalDate {
        if (this == null) return LocalDate.now()
        return toDate().toInstant().atZone(ZoneOffset.UTC).toLocalDate()
    }

    fun DocumentSnapshot.toAccount(): Account? {
        val name = getString("name") ?: return null
        val institutionName = getString("institutionName") ?: return null
        val type = runCatching {
            AccountType.valueOf(getString("type") ?: AccountType.CHECKING.name)
        }.getOrDefault(AccountType.CHECKING)
        val source = runCatching {
            DataSource.valueOf(getString("source") ?: DataSource.MANUAL.name)
        }.getOrDefault(DataSource.MANUAL)
        val slot = getString("pluggyOwnerSlot")?.let {
            runCatching { PluggyOwnerSlot.valueOf(it) }.getOrNull()
        }

        return Account(
            id = id,
            name = name,
            institutionName = institutionName,
            type = type,
            ownerUid = getString("ownerUid").orEmpty(),
            balanceCents = getLong("balanceCents") ?: 0L,
            includeInRealBalance = getBoolean("includeInRealBalance") ?: true,
            source = source,
            pluggyItemId = getString("pluggyItemId"),
            pluggyAccountId = getString("pluggyAccountId"),
            pluggyOwnerSlot = slot
        )
    }

    fun DocumentSnapshot.toCreditCard(): CreditCard? {
        val name = getString("name") ?: return null
        val institutionName = getString("institutionName") ?: return null
        val source = runCatching {
            DataSource.valueOf(getString("source") ?: DataSource.MANUAL.name)
        }.getOrDefault(DataSource.MANUAL)
        val slot = getString("pluggyOwnerSlot")?.let {
            runCatching { PluggyOwnerSlot.valueOf(it) }.getOrNull()
        }
        val rawSubCards = get("subCards") as? List<*>
        val subCards = rawSubCards.orEmpty().mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val label = map["label"] as? String ?: return@mapNotNull null
            val digits = map["lastFourDigits"] as? String ?: return@mapNotNull null
            SubCard(label = label, lastFourDigits = digits)
        }

        return CreditCard(
            id = id,
            name = name,
            institutionName = institutionName,
            lastFourDigits = getString("lastFourDigits"),
            subCards = subCards,
            ownerUid = getString("ownerUid").orEmpty(),
            closingDay = (getLong("closingDay") ?: 1L).toInt().coerceIn(1, 31),
            dueDay = (getLong("dueDay") ?: 10L).toInt().coerceIn(1, 31),
            limitCents = getLong("limitCents") ?: 0L,
            currentInvoiceId = getString("currentInvoiceId"),
            source = source,
            pluggyItemId = getString("pluggyItemId"),
            pluggyAccountId = getString("pluggyAccountId"),
            pluggyOwnerSlot = slot,
            isActive = getBoolean("isActive") ?: true,
            includeClosingDayAsOpen = getBoolean("includeClosingDayAsOpen") ?: false
        )
    }

    fun DocumentSnapshot.toInvoice(): Invoice? {
        val cardId = getString("cardId") ?: return null
        val monthKey = getString("monthKey") ?: return null
        val status = runCatching {
            InvoiceStatus.valueOf(getString("status") ?: InvoiceStatus.OPEN.name)
        }.getOrDefault(InvoiceStatus.OPEN)

        return Invoice(
            id = id,
            cardId = cardId,
            monthKey = monthKey,
            closingDate = getTimestamp("closingDate").toLocalDateOrToday(),
            dueDate = getTimestamp("dueDate").toLocalDateOrToday(),
            totalCents = getLong("totalCents") ?: 0L,
            status = status
        )
    }

    fun DocumentSnapshot.toScheduledBill(): ScheduledBill? {
        val title = getString("title") ?: return null
        val direction = runCatching {
            MoneyDirection.valueOf(getString("direction") ?: MoneyDirection.EXPENSE.name)
        }.getOrDefault(MoneyDirection.EXPENSE)
        val status = runCatching {
            BillStatus.valueOf(getString("status") ?: BillStatus.PLANNED.name)
        }.getOrDefault(BillStatus.PLANNED)
        val recurrence = runCatching {
            RecurrenceRule.valueOf(getString("recurrenceRule") ?: RecurrenceRule.NONE.name)
        }.getOrDefault(RecurrenceRule.NONE)
        val tags = (get("tags") as? List<*>)?.filterIsInstance<String>().orEmpty()

        return ScheduledBill(
            id = id,
            title = title,
            direction = direction,
            amountCents = getLong("amountCents") ?: 0L,
            dueDate = getTimestamp("dueDate").toLocalDateOrToday(),
            status = status,
            barcode = getString("barcode"),
            attachmentStoragePath = getString("attachmentStoragePath"),
            accountId = getString("accountId"),
            recurrenceRule = recurrence,
            recurrenceGroupId = getString("recurrenceGroupId"),
            installmentNumber = getLong("installmentNumber")?.toInt(),
            installmentTotal = getLong("installmentTotal")?.toInt(),
            tags = tags,
            createdByUid = getString("createdByUid").orEmpty()
        )
    }

    fun DocumentSnapshot.toTransaction(): Transaction? {
        val title = getString("title") ?: return null
        val direction = runCatching {
            MoneyDirection.valueOf(getString("direction") ?: MoneyDirection.EXPENSE.name)
        }.getOrDefault(MoneyDirection.EXPENSE)
        val paymentMethod = runCatching {
            PaymentMethod.valueOf(getString("paymentMethod") ?: PaymentMethod.DEBIT_PIX.name)
        }.getOrDefault(PaymentMethod.DEBIT_PIX)
        val source = runCatching {
            DataSource.valueOf(getString("source") ?: DataSource.MANUAL.name)
        }.getOrDefault(DataSource.MANUAL)
        val tags = (get("tags") as? List<*>)?.filterIsInstance<String>().orEmpty()

        return Transaction(
            id = id,
            title = title,
            direction = direction,
            paymentMethod = paymentMethod,
            amountCents = getLong("amountCents") ?: 0L,
            date = getTimestamp("date").toLocalDateOrToday(),
            accountId = getString("accountId"),
            cardId = getString("cardId"),
            subCardLastFour = getString("subCardLastFour"),
            invoiceId = getString("invoiceId"),
            scheduledBillId = getString("scheduledBillId"),
            attachmentStoragePath = getString("attachmentStoragePath"),
            tags = tags,
            notes = getString("notes"),
            createdByUid = getString("createdByUid").orEmpty(),
            source = source,
            pluggyTransactionId = getString("pluggyTransactionId")
        )
    }

    fun DocumentSnapshot.toGoal(): Goal? {
        val title = getString("title") ?: return null
        return Goal(
            id = id,
            title = title,
            targetCents = getLong("targetCents") ?: 1L,
            currentCents = getLong("currentCents") ?: 0L,
            linkedAccountId = getString("linkedAccountId"),
            deductFromFreeBalance = getBoolean("deductFromFreeBalance") ?: true,
            targetDate = getTimestamp("targetDate")?.toLocalDateOrToday(),
            isCompleted = getBoolean("isCompleted") ?: false
        )
    }

    fun DocumentSnapshot.toDebtPerson(): DebtPerson? {
        val name = getString("name") ?: return null
        return DebtPerson(
            id = id,
            name = name,
            notes = getString("notes"),
            createdByUid = getString("createdByUid").orEmpty()
        )
    }

    fun DocumentSnapshot.toPersonalDebt(): PersonalDebt? {
        val personName = getString("personName") ?: return null
        val title = getString("title") ?: return null
        val direction = runCatching {
            DebtDirection.valueOf(getString("direction") ?: DebtDirection.RECEIVABLE.name)
        }.getOrDefault(DebtDirection.RECEIVABLE)
        val status = runCatching {
            DebtStatus.valueOf(getString("status") ?: DebtStatus.OPEN.name)
        }.getOrDefault(DebtStatus.OPEN)
        val tags = (get("tags") as? List<*>)?.filterIsInstance<String>().orEmpty()

        return PersonalDebt(
            id = id,
            personName = personName,
            title = title,
            direction = direction,
            amountCents = getLong("amountCents") ?: 0L,
            settledCents = getLong("settledCents") ?: 0L,
            expectedDate = getTimestamp("expectedDate")?.toLocalDateOrToday(),
            status = status,
            tags = tags,
            notes = getString("notes"),
            linkedTransactionId = getString("linkedTransactionId"),
            createdByUid = getString("createdByUid").orEmpty()
        )
    }

    fun DocumentSnapshot.toFiscalReceipt(): FiscalReceipt? {
        val merchantName = getString("merchantName") ?: return null
        val sourceType = runCatching {
            ReceiptSourceType.valueOf(getString("sourceType") ?: ReceiptSourceType.NFCE.name)
        }.getOrDefault(ReceiptSourceType.NFCE)
        val tags = (get("tags") as? List<*>)?.filterIsInstance<String>().orEmpty()
        val rawItems = get("items") as? List<*>
        val items = rawItems.orEmpty().mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val name = map["name"] as? String ?: return@mapNotNull null
            val qty = map["quantityText"] as? String ?: "1"
            val itemCents = (map["totalCents"] as? Number)?.toLong() ?: 0L
            ReceiptLineItem(
                name = name,
                quantityText = qty,
                totalCents = itemCents
            )
        }

        return FiscalReceipt(
            id = id,
            accessKey = getString("accessKey"),
            sourceType = sourceType,
            rawQrContent = getString("rawQrContent").orEmpty(),
            merchantName = merchantName,
            merchantCnpj = getString("merchantCnpj"),
            issueDate = getTimestamp("issueDate").toLocalDateOrToday(),
            totalCents = getLong("totalCents") ?: 0L,
            items = items,
            linkedTransactionId = getString("linkedTransactionId"),
            tags = tags,
            createdByUid = getString("createdByUid").orEmpty()
        )
    }
}
