package io.github.luannamorim.myfinance.domain.cash

import io.github.luannamorim.myfinance.domain.fx.Converter
import io.github.luannamorim.myfinance.domain.fx.ExchangeRates
import io.github.luannamorim.myfinance.domain.model.Currency
import io.github.luannamorim.myfinance.domain.model.EntryKind.EXPENSE
import io.github.luannamorim.myfinance.domain.model.EntryKind.INCOME
import io.github.luannamorim.myfinance.domain.model.EntryKind.TRANSFER_OUT
import io.github.luannamorim.myfinance.testutil.adjustment
import io.github.luannamorim.myfinance.testutil.brl
import io.github.luannamorim.myfinance.testutil.confirmed
import io.github.luannamorim.myfinance.testutil.d
import io.github.luannamorim.myfinance.testutil.opening
import io.github.luannamorim.myfinance.testutil.pending
import io.github.luannamorim.myfinance.testutil.transfer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.YearMonth

/**
 * December 2026, today the 15th. Hand-computed per owner (company = 1, app project = 2, personal = none):
 *
 * | Owner    | Income received | Income expected | Expenses paid        | Expenses expected          |
 * |----------|-----------------|-----------------|----------------------|----------------------------|
 * | Personal | 9.000,00        | 9.000,00        | 2.500,00 + 412,30    | 2.912,30 + 250,00 = 3.162,30 |
 * | Company  | 6.000,00        | 6.000,00        | 84,00 + 450,00 = 534 | 534,00 + 360,00 = 894,00   |
 * | App      | 0               | 350,00          | 120,00               | 120,00 + 60,00 = 180,00    |
 *
 * The transfer (personal, no owner) counts only as a transfer. Totals: received 15.000,00, paid 3.566,30.
 */
class OwnerFilterTest {

    private val company = 1L
    private val app = 2L
    private val today = d("2026-12-15")
    private val dec = YearMonth.of(2026, 12)
    private val converter = Converter(ExchangeRates.EMPTY)

    private val ledger = CashLedger(
        occurrences = listOf(
            confirmed(INCOME, brl("9000.00"), "2026-12-05", name = "Salary"),
            confirmed(EXPENSE, brl("2500.00"), "2026-12-10", name = "Rent"),
            confirmed(EXPENSE, brl("412.30"), "2026-12-12", name = "Groceries"),
            pending(EXPENSE, brl("250.00"), "2026-12-20", name = "Electricity"),
            confirmed(INCOME, brl("6000.00"), "2026-12-08", name = "Client").copy(ownerId = company),
            confirmed(EXPENSE, brl("84.00"), "2026-12-03", name = "Workspace").copy(ownerId = company),
            confirmed(EXPENSE, brl("450.00"), "2026-12-10", name = "Accountant").copy(ownerId = company),
            pending(EXPENSE, brl("360.00"), "2026-12-20", name = "Tax").copy(ownerId = company),
            confirmed(EXPENSE, brl("120.00"), "2026-12-02", name = "Hosting").copy(ownerId = app),
            pending(EXPENSE, brl("60.00"), "2026-12-28", name = "Domain").copy(ownerId = app),
            pending(INCOME, brl("350.00"), "2026-12-30", name = "Subscriptions").copy(ownerId = app),
            transfer(TRANSFER_OUT, brl("1000.00"), "2026-12-11", on = "2026-12-11"),
        ),
        adjustments = listOf(opening(brl("10000.00"), "2026-12-01"), adjustment(brl("-37.60"), "2026-12-14")),
    )

    private fun summary(filter: OwnerFilter?) = CashCalculator.monthSummary(ledger.ownedBy(filter), dec, today, Currency.BRL, converter)

    @Test
    fun noFilter_isTheWholeLedger() {
        assertSame(ledger, ledger.ownedBy(null))
        val all = summary(null)
        assertEquals(brl("15000.00"), all.receivedIncome.money)
        assertEquals(brl("15350.00"), all.expectedIncome.money)
        assertEquals(brl("3566.30"), all.paidExpenses.money)
        assertEquals(brl("4236.30"), all.expectedExpenses.money)
    }

    @Test
    fun personal_isEverythingWithoutAnOwner_transfersIncluded() {
        val s = summary(OwnerFilter.Personal)
        assertEquals(brl("9000.00"), s.receivedIncome.money)
        assertEquals(brl("2912.30"), s.paidExpenses.money)
        assertEquals(brl("3162.30"), s.expectedExpenses.money)
        assertEquals(brl("1000.00"), s.transfersOut.money)
    }

    @Test
    fun anOwner_isOnlyItsOwnIncomeAndExpenses() {
        val c = summary(OwnerFilter.Of(company))
        assertEquals(brl("6000.00"), c.receivedIncome.money)
        assertEquals(brl("534.00"), c.paidExpenses.money)
        assertEquals(brl("894.00"), c.expectedExpenses.money)
        assertEquals(brl("0.00"), c.transfersOut.money)

        val a = summary(OwnerFilter.Of(app))
        assertEquals(brl("0.00"), a.receivedIncome.money)
        assertEquals(brl("350.00"), a.expectedIncome.money)
        assertEquals(brl("120.00"), a.paidExpenses.money)
        assertEquals(brl("180.00"), a.expectedExpenses.money)
    }

    @Test
    fun theOwnersAddUpToTheTotal() {
        val parts = listOf(OwnerFilter.Personal, OwnerFilter.Of(company), OwnerFilter.Of(app)).map(::summary)
        assertEquals(summary(null).receivedIncome.money, parts.map { it.receivedIncome.money }.reduce { a, b -> a + b })
        assertEquals(summary(null).paidExpenses.money, parts.map { it.paidExpenses.money }.reduce { a, b -> a + b })
    }

    @Test
    fun cashStaysOne_adjustmentsAreKept() {
        val narrowed = ledger.ownedBy(OwnerFilter.Of(company))
        assertEquals(ledger.adjustments, narrowed.adjustments)
        assertEquals(4, narrowed.occurrences.size)
    }

    @Test
    fun history_narrowsByOwner_andLeavesAdjustmentsOut() {
        fun names(owner: OwnerFilter?) = History.filter(ledger.occurrences, ledger.adjustments, HistoryFilter(dec, owner = owner)) { it.name }.map {
            when (it) {
                is HistoryEntry.Transaction -> it.occurrence.name
                is HistoryEntry.Adjustment -> "adjustment"
            }
        }
        assertEquals(listOf("Subscriptions", "Domain", "Hosting"), names(OwnerFilter.Of(app)))
        assertEquals(listOf("Electricity", "Groceries", "Transfer", "Rent", "Salary"), names(OwnerFilter.Personal))
        assertEquals(true, "adjustment" in names(null))
    }
}
