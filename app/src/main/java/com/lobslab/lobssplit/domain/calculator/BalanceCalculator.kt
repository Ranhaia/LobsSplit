package com.lobslab.lobssplit.domain.calculator

import com.lobslab.lobssplit.domain.model.Account
import com.lobslab.lobssplit.domain.model.AccountType
import com.lobslab.lobssplit.domain.model.BillStatus
import com.lobslab.lobssplit.domain.model.Goal
import com.lobslab.lobssplit.domain.model.Invoice
import com.lobslab.lobssplit.domain.model.InvoiceStatus
import com.lobslab.lobssplit.domain.model.MoneyDirection
import com.lobslab.lobssplit.domain.model.ScheduledBill
import java.time.LocalDate
import java.time.YearMonth

data class DailyProjectedBalance(
    val date: LocalDate,
    val projectedBalanceCents: Long,
    val netDayDeltaCents: Long,
    val isNegative: Boolean = projectedBalanceCents < 0L
)

/**
 * Motor puro para cálculo de Saldo Real Bruto, Saldo Real Livre (após reservas/metas)
 * e Saldo Projetado / Curva Mensal no Cronograma.
 */
object BalanceCalculator {

    private val liquidAccountTypes = setOf(
        AccountType.CHECKING,
        AccountType.SAVINGS,
        AccountType.CASH
    )

    fun calculateRealBalanceGross(accounts: List<Account>): Long {
        return accounts
            .filter { it.includeInRealBalance && it.type in liquidAccountTypes }
            .sumOf { it.balanceCents }
    }

    fun calculateReservedGoalsCents(goals: List<Goal>): Long {
        return goals
            .filter { it.deductFromFreeBalance }
            .sumOf { it.currentCents }
    }

    fun calculateRealBalanceFree(
        accounts: List<Account>,
        goals: List<Goal>
    ): Long {
        return calculateRealBalanceGross(accounts) - calculateReservedGoalsCents(goals)
    }

    fun calculateProjectedBalance(
        accounts: List<Account>,
        goals: List<Goal>,
        bills: List<ScheduledBill>,
        invoices: List<Invoice>,
        untilDate: LocalDate
    ): Long {
        val realFree = calculateRealBalanceFree(accounts, goals)

        val plannedBillsDelta = bills
            .filter { it.status == BillStatus.PLANNED && !it.dueDate.isAfter(untilDate) }
            .sumOf { bill ->
                when (bill.direction) {
                    MoneyDirection.INCOME -> bill.amountCents
                    MoneyDirection.EXPENSE -> -bill.amountCents
                    MoneyDirection.TRANSFER -> 0L
                }
            }

        val unpaidInvoicesTotal = invoices
            .filter {
                (it.status == InvoiceStatus.OPEN || it.status == InvoiceStatus.CLOSED) &&
                    !it.dueDate.isAfter(untilDate)
            }
            .sumOf { it.totalCents }

        return realFree + plannedBillsDelta - unpaidInvoicesTotal
    }

    fun buildMonthlyBalanceCurve(
        accounts: List<Account>,
        goals: List<Goal>,
        bills: List<ScheduledBill>,
        invoices: List<Invoice>,
        yearMonth: YearMonth
    ): List<DailyProjectedBalance> {
        val daysInMonth = yearMonth.lengthOfMonth()
        val realFree = calculateRealBalanceFree(accounts, goals)

        val plannedBillsByDate = bills
            .filter { it.status == BillStatus.PLANNED }
            .groupBy { it.dueDate }

        val unpaidInvoicesByDate = invoices
            .filter { it.status == InvoiceStatus.OPEN || it.status == InvoiceStatus.CLOSED }
            .groupBy { it.dueDate }

        val firstDay = yearMonth.atDay(1)
        val carryOverBeforeMonth = calculateProjectedBalance(
            accounts = accounts,
            goals = goals,
            bills = bills,
            invoices = invoices,
            untilDate = firstDay.minusDays(1)
        ) - realFree

        var runningBalance = realFree + carryOverBeforeMonth
        val curve = ArrayList<DailyProjectedBalance>(daysInMonth)

        for (day in 1..daysInMonth) {
            val date = yearMonth.atDay(day)
            val billsDelta = plannedBillsByDate[date].orEmpty().sumOf { bill ->
                when (bill.direction) {
                    MoneyDirection.INCOME -> bill.amountCents
                    MoneyDirection.EXPENSE -> -bill.amountCents
                    MoneyDirection.TRANSFER -> 0L
                }
            }
            val invoicesOut = unpaidInvoicesByDate[date].orEmpty().sumOf { it.totalCents }
            val netDayDelta = billsDelta - invoicesOut
            runningBalance += netDayDelta

            curve.add(
                DailyProjectedBalance(
                    date = date,
                    projectedBalanceCents = runningBalance,
                    netDayDeltaCents = netDayDelta,
                    isNegative = runningBalance < 0L
                )
            )
        }

        return curve
    }
}
