package com.lobslab.lobssplit.domain.calculator

import com.lobslab.lobssplit.domain.model.CreditCard
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class CardPurchaseWindowStatus {
    BEST_DAY,
    OPEN,
    CLOSING_SOON
}

data class CardPurchaseEvaluation(
    val card: CreditCard,
    val targetClosingDate: LocalDate,
    val targetDueDate: LocalDate,
    val daysUntilPayment: Int,
    val daysUntilClosing: Int,
    val status: CardPurchaseWindowStatus,
    val isBestChoiceToday: Boolean = false
)

/**
 * Calcula a fatura que receberá uma compra feita hoje, quantos dias faltam
 * até o pagamento e qual cartão oferece o maior fôlego de caixa.
 */
object BestCardCalculator {

    private const val BEST_DAY_WINDOW_DAYS = 4
    private const val CLOSING_SOON_WINDOW_DAYS = 3

    fun evaluateCard(
        card: CreditCard,
        today: LocalDate
    ): CardPurchaseEvaluation {
        val currentYm = YearMonth.from(today)
        val currentMonthClosing = safeDate(currentYm, card.closingDay)

        val entersCurrentCycle = if (card.includeClosingDayAsOpen) {
            !today.isAfter(currentMonthClosing)
        } else {
            today.isBefore(currentMonthClosing)
        }

        val targetClosingDate = if (entersCurrentCycle) {
            currentMonthClosing
        } else {
            safeDate(currentYm.plusMonths(1), card.closingDay)
        }

        val previousClosingDate = if (entersCurrentCycle) {
            safeDate(currentYm.minusMonths(1), card.closingDay)
        } else {
            currentMonthClosing
        }

        val targetClosingYm = YearMonth.from(targetClosingDate)
        val targetDueDate = if (card.dueDay > card.closingDay) {
            safeDate(targetClosingYm, card.dueDay)
        } else {
            safeDate(targetClosingYm.plusMonths(1), card.dueDay)
        }

        val daysUntilPayment = ChronoUnit.DAYS.between(today, targetDueDate).toInt()
        val daysUntilClosing = ChronoUnit.DAYS.between(today, targetClosingDate).toInt()
        val daysSinceLastClosing = ChronoUnit.DAYS.between(previousClosingDate, today).toInt()

        val status = when {
            daysSinceLastClosing in 0..BEST_DAY_WINDOW_DAYS -> CardPurchaseWindowStatus.BEST_DAY
            daysUntilClosing in 0..CLOSING_SOON_WINDOW_DAYS -> CardPurchaseWindowStatus.CLOSING_SOON
            else -> CardPurchaseWindowStatus.OPEN
        }

        return CardPurchaseEvaluation(
            card = card,
            targetClosingDate = targetClosingDate,
            targetDueDate = targetDueDate,
            daysUntilPayment = daysUntilPayment,
            daysUntilClosing = daysUntilClosing,
            status = status
        )
    }

    fun rankCardsForToday(
        cards: List<CreditCard>,
        today: LocalDate
    ): List<CardPurchaseEvaluation> {
        val sorted = cards
            .filter { it.isActive }
            .map { evaluateCard(it, today) }
            .sortedWith(
                compareByDescending<CardPurchaseEvaluation> { it.daysUntilPayment }
                    .thenBy { it.card.name }
            )

        return sorted.mapIndexed { index, evaluation ->
            evaluation.copy(isBestChoiceToday = index == 0)
        }
    }

    private fun safeDate(yearMonth: YearMonth, dayOfMonth: Int): LocalDate {
        return yearMonth.atDay(dayOfMonth.coerceIn(1, yearMonth.lengthOfMonth()))
    }
}
