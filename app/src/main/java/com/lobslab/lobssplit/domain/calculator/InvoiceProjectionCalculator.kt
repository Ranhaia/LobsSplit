package com.lobslab.lobssplit.domain.calculator

import com.lobslab.lobssplit.domain.model.Invoice
import com.lobslab.lobssplit.domain.model.InvoiceStatus
import java.time.YearMonth

data class MonthlyInvoiceProjection(
    val yearMonth: YearMonth,
    val totalCents: Long,
    val byCardCents: Map<String, Long>
)

/**
 * Agrupa faturas em aberto/fechadas pelos próximos meses para o gráfico
 * de Projeção de Faturas (3 a 6 meses).
 */
object InvoiceProjectionCalculator {

    fun projectNextMonths(
        invoices: List<Invoice>,
        startMonth: YearMonth,
        monthsCount: Int = 6
    ): List<MonthlyInvoiceProjection> {
        require(monthsCount > 0) { "monthsCount deve ser maior que zero" }

        val unpaidByMonthKey = invoices
            .filter { it.status != InvoiceStatus.PAID }
            .groupBy { it.monthKey }

        return (0 until monthsCount).map { offset ->
            val targetMonth = startMonth.plusMonths(offset.toLong())
            val monthInvoices = unpaidByMonthKey[targetMonth.toString()].orEmpty()
            val byCard = monthInvoices
                .groupBy { it.cardId }
                .mapValues { (_, list) -> list.sumOf { it.totalCents } }

            MonthlyInvoiceProjection(
                yearMonth = targetMonth,
                totalCents = monthInvoices.sumOf { it.totalCents },
                byCardCents = byCard
            )
        }
    }
}
