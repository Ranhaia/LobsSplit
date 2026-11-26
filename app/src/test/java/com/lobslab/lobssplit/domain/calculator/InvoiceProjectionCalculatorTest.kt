package com.lobslab.lobssplit.domain.calculator

import com.lobslab.lobssplit.domain.model.Invoice
import com.lobslab.lobssplit.domain.model.InvoiceStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class InvoiceProjectionCalculatorTest {

    @Test
    fun `projectNextMonths aggregates unpaid invoices by month and ignores paid ones`() {
        val invoices = listOf(
            Invoice(
                id = "i1",
                cardId = "c6",
                monthKey = "2026-11",
                closingDate = LocalDate.of(2026, 11, 10),
                dueDate = LocalDate.of(2026, 11, 20),
                totalCents = 150_000L,
                status = InvoiceStatus.PAID
            ),
            Invoice(
                id = "i2",
                cardId = "c6",
                monthKey = "2026-12",
                closingDate = LocalDate.of(2026, 11, 20),
                dueDate = LocalDate.of(2026, 12, 5),
                totalCents = 220_000L,
                status = InvoiceStatus.OPEN
            ),
            Invoice(
                id = "i3",
                cardId = "nu",
                monthKey = "2026-12",
                closingDate = LocalDate.of(2026, 11, 28),
                dueDate = LocalDate.of(2026, 12, 5),
                totalCents = 80_000L,
                status = InvoiceStatus.CLOSED
            ),
            Invoice(
                id = "i4",
                cardId = "c6",
                monthKey = "2027-01",
                closingDate = LocalDate.of(2026, 12, 20),
                dueDate = LocalDate.of(2027, 1, 5),
                totalCents = 95_000L,
                status = InvoiceStatus.OPEN
            )
        )

        val projections = InvoiceProjectionCalculator.projectNextMonths(
            invoices = invoices,
            startMonth = YearMonth.of(2026, 11),
            monthsCount = 6
        )

        assertEquals(6, projections.size)
        assertEquals(YearMonth.of(2026, 11), projections[0].yearMonth)
        assertEquals(0L, projections[0].totalCents) // PAID ignorado

        assertEquals(YearMonth.of(2026, 12), projections[1].yearMonth)
        assertEquals(300_000L, projections[1].totalCents)
        assertEquals(220_000L, projections[1].byCardCents["c6"])
        assertEquals(80_000L, projections[1].byCardCents["nu"])

        assertEquals(YearMonth.of(2027, 1), projections[2].yearMonth)
        assertEquals(95_000L, projections[2].totalCents)

        assertEquals(YearMonth.of(2027, 4), projections[5].yearMonth)
        assertEquals(0L, projections[5].totalCents)
    }
}
