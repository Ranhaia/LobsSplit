package com.lobslab.lobssplit.domain.calculator

import com.lobslab.lobssplit.domain.model.CreditCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BestCardCalculatorTest {

    private fun card(
        id: String = "c1",
        name: String = "Cartão",
        closingDay: Int,
        dueDay: Int,
        isActive: Boolean = true,
        includeClosingDayAsOpen: Boolean = false
    ) = CreditCard(
        id = id,
        name = name,
        institutionName = "Banco",
        ownerUid = "u1",
        closingDay = closingDay,
        dueDay = dueDay,
        limitCents = 1_000_000L,
        isActive = isActive,
        includeClosingDayAsOpen = includeClosingDayAsOpen
    )

    @Test
    fun `evaluateCard calculates due date in same month when dueDay greater than closingDay`() {
        val c = card(closingDay = 5, dueDay = 12)
        val today = LocalDate.of(2026, 11, 2) // Antes do fechamento 05/11

        val eval = BestCardCalculator.evaluateCard(c, today)

        assertEquals(LocalDate.of(2026, 11, 5), eval.targetClosingDate)
        assertEquals(LocalDate.of(2026, 11, 12), eval.targetDueDate)
        assertEquals(10, eval.daysUntilPayment)
        assertEquals(CardPurchaseWindowStatus.CLOSING_SOON, eval.status)
    }

    @Test
    fun `evaluateCard calculates due date in next month when dueDay less than or equal to closingDay`() {
        val c = card(closingDay = 20, dueDay = 5)
        val today = LocalDate.of(2026, 11, 21) // Dia seguinte ao fechamento -> Melhor Dia!

        val eval = BestCardCalculator.evaluateCard(c, today)

        assertEquals(LocalDate.of(2026, 12, 20), eval.targetClosingDate)
        assertEquals(LocalDate.of(2027, 1, 5), eval.targetDueDate)
        assertEquals(45, eval.daysUntilPayment)
        assertEquals(CardPurchaseWindowStatus.BEST_DAY, eval.status)
    }

    @Test
    fun `evaluateCard rolls purchase on closing day to next cycle by default`() {
        val cDefault = card(closingDay = 20, dueDay = 5, includeClosingDayAsOpen = false)
        val cOpen = card(closingDay = 20, dueDay = 5, includeClosingDayAsOpen = true)
        val closingDay = LocalDate.of(2026, 11, 20)

        val evalDefault = BestCardCalculator.evaluateCard(cDefault, closingDay)
        val evalOpen = BestCardCalculator.evaluateCard(cOpen, closingDay)

        assertEquals(LocalDate.of(2026, 12, 20), evalDefault.targetClosingDate)
        assertEquals(LocalDate.of(2027, 1, 5), evalDefault.targetDueDate)
        assertEquals(CardPurchaseWindowStatus.BEST_DAY, evalDefault.status)

        assertEquals(LocalDate.of(2026, 11, 20), evalOpen.targetClosingDate)
        assertEquals(LocalDate.of(2026, 12, 5), evalOpen.targetDueDate)
        assertEquals(CardPurchaseWindowStatus.CLOSING_SOON, evalOpen.status)
    }

    @Test
    fun `evaluateCard handles year rollover from december to january`() {
        val c = card(closingDay = 20, dueDay = 20) // dueDay == closingDay -> vence no mês seguinte
        val today = LocalDate.of(2026, 12, 22)

        val eval = BestCardCalculator.evaluateCard(c, today)

        assertEquals(LocalDate.of(2027, 1, 20), eval.targetClosingDate)
        assertEquals(LocalDate.of(2027, 2, 20), eval.targetDueDate)
        assertEquals(60, eval.daysUntilPayment)
    }

    @Test
    fun `evaluateCard clamps day 31 in february for non-leap and leap years`() {
        val c = card(closingDay = 31, dueDay = 10)

        val nonLeap = BestCardCalculator.evaluateCard(c, LocalDate.of(2026, 2, 15))
        assertEquals(LocalDate.of(2026, 2, 28), nonLeap.targetClosingDate)
        assertEquals(LocalDate.of(2026, 3, 10), nonLeap.targetDueDate)

        val leap = BestCardCalculator.evaluateCard(c, LocalDate.of(2028, 2, 15))
        assertEquals(LocalDate.of(2028, 2, 29), leap.targetClosingDate)
        assertEquals(LocalDate.of(2028, 3, 10), leap.targetDueDate)
    }

    @Test
    fun `rankCardsForToday filters inactive cards and marks top daysUntilPayment as best`() {
        val today = LocalDate.of(2026, 11, 22)
        val c6 = card(id = "c6", name = "C6 Black", closingDay = 20, dueDay = 5) // fecha 20/12, vence 05/01 -> 44d
        val nubank = card(id = "nu", name = "Nubank", closingDay = 28, dueDay = 5) // fecha 28/11, vence 05/12 -> 13d
        val inativo = card(id = "off", name = "Inativo", closingDay = 21, dueDay = 15, isActive = false)

        val ranked = BestCardCalculator.rankCardsForToday(listOf(nubank, inativo, c6), today)

        assertEquals(2, ranked.size)
        assertEquals("c6", ranked[0].card.id)
        assertTrue(ranked[0].isBestChoiceToday)
        assertEquals("nu", ranked[1].card.id)
        assertFalse(ranked[1].isBestChoiceToday)
    }
}
