package com.lobslab.lobssplit.domain.model

import java.time.LocalDate

enum class AccountType {
    CHECKING,
    SAVINGS,
    CASH
}

enum class DataSource {
    MANUAL,
    PLUGGY,
    NOTIFICATION_AI
}

enum class PluggyOwnerSlot {
    CPF1,
    CPF2
}

enum class MoneyDirection {
    EXPENSE,
    INCOME,
    TRANSFER
}

enum class PaymentMethod {
    DEBIT_PIX,
    CREDIT_CARD,
    CASH,
    BOLETO
}

enum class InvoiceStatus {
    OPEN,
    CLOSED,
    PAID
}

enum class BillStatus {
    PLANNED,
    PAID,
    RECONCILED,
    SKIPPED
}

enum class RecurrenceRule {
    NONE,
    MONTHLY,
    INSTALLMENT
}

enum class DebtDirection {
    RECEIVABLE,
    PAYABLE
}

enum class DebtStatus {
    OPEN,
    SETTLED
}

enum class ReceiptSourceType {
    NFCE,
    SAT,
    MANUAL_LINK
}

data class Account(
    val id: String,
    val name: String,
    val institutionName: String,
    val type: AccountType,
    val ownerUid: String,
    val balanceCents: Long,
    val includeInRealBalance: Boolean = true,
    val source: DataSource = DataSource.MANUAL,
    val pluggyItemId: String? = null,
    val pluggyAccountId: String? = null,
    val pluggyOwnerSlot: PluggyOwnerSlot? = null
)

data class SubCard(
    val label: String,
    val lastFourDigits: String
)

data class CreditCard(
    val id: String,
    val name: String,
    val institutionName: String,
    val lastFourDigits: String? = null,
    val subCards: List<SubCard> = emptyList(),
    val ownerUid: String,
    val closingDay: Int,
    val dueDay: Int,
    val limitCents: Long,
    val currentInvoiceId: String? = null,
    val source: DataSource = DataSource.MANUAL,
    val pluggyItemId: String? = null,
    val pluggyAccountId: String? = null,
    val pluggyOwnerSlot: PluggyOwnerSlot? = null,
    val isActive: Boolean = true,
    val includeClosingDayAsOpen: Boolean = false
)

data class Invoice(
    val id: String,
    val cardId: String,
    val monthKey: String,
    val closingDate: LocalDate,
    val dueDate: LocalDate,
    val totalCents: Long,
    val status: InvoiceStatus
)

data class ScheduledBill(
    val id: String,
    val title: String,
    val direction: MoneyDirection,
    val amountCents: Long,
    val dueDate: LocalDate,
    val status: BillStatus = BillStatus.PLANNED,
    val barcode: String? = null,
    val attachmentStoragePath: String? = null,
    val accountId: String? = null,
    val recurrenceRule: RecurrenceRule = RecurrenceRule.NONE,
    val recurrenceGroupId: String? = null,
    val installmentNumber: Int? = null,
    val installmentTotal: Int? = null,
    val tags: List<String> = emptyList(),
    val createdByUid: String = ""
)

data class Transaction(
    val id: String,
    val title: String,
    val direction: MoneyDirection,
    val paymentMethod: PaymentMethod,
    val amountCents: Long,
    val date: LocalDate,
    val accountId: String? = null,
    val cardId: String? = null,
    val subCardLastFour: String? = null,
    val invoiceId: String? = null,
    val scheduledBillId: String? = null,
    val attachmentStoragePath: String? = null,
    val tags: List<String> = emptyList(),
    val notes: String? = null,
    val createdByUid: String = "",
    val source: DataSource = DataSource.MANUAL,
    val pluggyTransactionId: String? = null
)

data class Goal(
    val id: String,
    val title: String,
    val targetCents: Long,
    val currentCents: Long,
    val linkedAccountId: String? = null,
    val deductFromFreeBalance: Boolean = true,
    val targetDate: LocalDate? = null,
    val isCompleted: Boolean = false
)

data class DebtPerson(
    val id: String,
    val name: String,
    val notes: String? = null,
    val createdByUid: String = ""
)

data class PersonalDebt(
    val id: String,
    val personName: String,
    val title: String,
    val direction: DebtDirection,
    val amountCents: Long,
    val settledCents: Long = 0L,
    val expectedDate: LocalDate? = null,
    val status: DebtStatus = DebtStatus.OPEN,
    val tags: List<String> = emptyList(),
    val notes: String? = null,
    val linkedTransactionId: String? = null,
    val createdByUid: String = ""
) {
    val remainingCents: Long
        get() = (amountCents - settledCents).coerceAtLeast(0L)
}

data class ReceiptLineItem(
    val name: String,
    val quantityText: String = "1",
    val totalCents: Long
)

data class FiscalReceipt(
    val id: String,
    val accessKey: String? = null,
    val sourceType: ReceiptSourceType = ReceiptSourceType.NFCE,
    val rawQrContent: String = "",
    val merchantName: String,
    val merchantCnpj: String? = null,
    val issueDate: LocalDate,
    val totalCents: Long,
    val items: List<ReceiptLineItem> = emptyList(),
    val linkedTransactionId: String? = null,
    val tags: List<String> = emptyList(),
    val createdByUid: String = ""
)
