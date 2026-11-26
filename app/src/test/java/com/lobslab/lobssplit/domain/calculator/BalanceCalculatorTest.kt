package com.lobslab.lobssplit.domain.calculator

import com.lobslab.lobssplit.domain.model.Account
import com.lobslab.lobssplit.domain.model.AccountType
import com.lobslab.lobssplit.domain.model.BillStatus
import com.lobslab.lobssplit.domain.model.Goal
import com.lobslab.lobssplit.domain.model.Invoice
import com.lobslab.lobssplit.domain.model.InvoiceStatus
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.domain.model.ScheduledBill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BalanceCalculatorTest {

    private val sampleAccounts = listOf(
        Account(
            id = "a1",
            name = "C6",
            institutionName = "C6 Bank",
            type = AccountType.CHECKING,
            ownerUid = "u1",
            balanceCents = 300_000L, // R$ 3.000,00
            includeInRealBalance = true
        ),
        Account(
            id = "a2",
            name = "Nubank",
            institutionName = "Nubank",
            type = AccountType.SAVINGS,
            ownerUid = "u2",
            balanceCents = 200_000L, // R$ 2.000,00
            includeInRealBalance = true
        ),
        Account(
            id = "a3",
            name = "Conta Oculta",
            institutionName = "Outro",
            type = AccountType.CHECKING,
            ownerUid = "u1",
            balanceCents = 999_000L,
            includeInRealBalance = false
        )
    )

    private val sampleGoals = listOf(
        Goal(
            id = "g1",
            title = "Reserva",
            targetCents = 500_000L,
            currentCents = 150_000L, // R$ 1.500,00 abatidos do saldo livre
            deductFromFreeBalance = true
        ),
        Goal(
            id = "g2",
            title = "Meta Externa",
            targetCents = 200_000L,
            currentCents = 50_000L, // Não abate do saldo livre
            deductFromFreeBalance = false
        )
    )

    @Test
    fun `calculateRealBalanceGross and Free respect account flags and deducted goals`() {
        val gross = BalanceCalculator.calculateRealBalanceGross(sampleAccounts)
        val free = BalanceCalculator.calculateRealBalanceFree(sampleAccounts, sampleGoals)

        assertEquals(500_000L, gross)
        assertEquals(350_000L, free)
    }

    @Test
    fun `calculateProjectedBalance ignores paid reconciled skipped bills and paid invoices`() {
        val bills = listOf(
            ScheduledBill(
                id = "b1",
                title = "Salário",
                direction = MoneyDirection.INCOME,
                amountCents = 500_000L,
                dueDate = LocalDate.of(2026, 11, 5),
                status = BillStatus.PLANNED
            ),
            ScheduledBill(
                id = "b2",
                title = "Aluguel",
                direction = MoneyDirection.EXPENSE,
                amountCents = 250_000L,
                dueDate = LocalDate.of(2026, 11, 10),
                status = BillStatus.PLANNED
            ),
            ScheduledBill(
                id = "b3",
                title = "Luz (já paga)",
                direction = MoneyDirection.EXPENSE,
                amountCents = 30_000L,
                dueDate = LocalDate.of(2026, 11, 8),
                status = BillStatus.PAID
            ),
            ScheduledBill(
                id = "b4",
                title = "Internet (conciliada)",
                direction = MoneyDirection.EXPENSE,
                amountCents = 12_000L,
                dueDate = LocalDate.of(2026, 11, 9),
                status = BillStatus.RECONCILED
            ),
            ScheduledBill(
                id = "b5",
                title = "Transferência entre cônjuges",
                direction = MoneyDirection.TRANSFER,
                amountCents = 100_000L,
                dueDate = LocalDate.of(2026, 11, 7),
                status = BillStatus.PLANNED
            ),
            ScheduledBill(
                id = "b6",
                title = "Boleto mês seguinte",
                direction = MoneyDirection.EXPENSE,
                amountCents = 80_000L,
                dueDate = LocalDate.of(2026, 12, 5),
                status = BillStatus.PLANNED
            )
        )

        val invoices = listOf(
            Invoice(
                id = "inv1",
                cardId = "c1",
                monthKey = "2026-11",
                closingDate = LocalDate.of(2026, 10, 25),
                dueDate = LocalDate.of(2026, 11, 15),
                totalCents = 120_000L,
                status = InvoiceStatus.CLOSED
            ),
            Invoice(
                id = "inv2",
                cardId = "c2",
                monthKey = "2026-11",
                closingDate = LocalDate.of(2026, 10, 20),
                dueDate = LocalDate.of(2026, 11, 12),
                totalCents = 90_000L,
                status = InvoiceStatus.PAID
            )
        )

        val projected = BalanceCalculator.calculateProjectedBalance(
            accounts = sampleAccounts,
            goals = sampleGoals,
            bills = bills,
            invoices = invoices,
            untilDate = LocalDate.of(2026, 11, 30)
        )

        // Livre: 350_000 + Salário 500_000 - Aluguel 250_000 - Fatura inv1 120_000 = 480_000
        assertEquals(480_000L, projected)
    }

    @Test
    fun `buildMonthlyBalanceCurve flags negative days before income arrives`() {
        val lowAccounts = listOf(
            Account(
                id = "a1",
                name = "Caixa",
                institutionName = "C6",
                type = AccountType.CHECKING,
                ownerUid = "u1",
                balanceCents = 100_000L // R$ 1.000,00
            )
        )
        val bills = listOf(
            ScheduledBill(
                id = "b1",
                title = "Boleto pesado dia 3",
                direction = MoneyDirection.EXPENSE,
                amountCents = 150_000L, // -R$ 1.500,00 -> saldo fica -R$ 500,00
                dueDate = LocalDate.of(2026, 11, 3),
                status = BillStatus.PLANNED
            ),
            ScheduledBill(
                id = "b2",
                title = "Salário dia 5",
                direction = MoneyDirection.INCOME,
                amountCents = 400_000L, // +R$ 4.000,00 -> saldo vai para +R$ 3.500,00
                dueDate = LocalDate.of(2026, 11, 5),
                status = BillStatus.PLANNED
            )
        )

        val curve = BalanceCalculator.buildMonthlyBalanceCurve(
            accounts = lowAccounts,
            goals = emptyList(),
            bills = bills,
            invoices = emptyList(),
            yearMonth = YearMonth.of(2026, 11)
        )

        assertEquals(30, curve.size)
        assertEquals(100_000L, curve[0].projectedBalanceCents) // Dia 1
        assertFalse(curve[0].isNegative)

        assertEquals(-50_000L, curve[2].projectedBalanceCents) // Dia 3
        assertEquals(-150_000L, curve[2].netDayDeltaCents)
        assertTrue(curve[2].isNegative)

        assertEquals(-50_000L, curve[3].projectedBalanceCents) // Dia 4
        assertTrue(curve[3].isNegative)

        assertEquals(350_000L, curve[4].projectedBalanceCents) // Dia 5
        assertEquals(400_000L, curve[4].netDayDeltaCents)
        assertFalse(curve[4].isNegative)
    }
}
