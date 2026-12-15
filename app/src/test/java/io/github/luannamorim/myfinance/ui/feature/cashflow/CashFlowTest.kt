package io.github.luannamorim.myfinance.ui.feature.cashflow

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.luannamorim.myfinance.domain.cash.CashLedger
import io.github.luannamorim.myfinance.domain.cash.OwnerFilter
import io.github.luannamorim.myfinance.domain.fx.ExchangeRates
import io.github.luannamorim.myfinance.domain.fx.Total
import io.github.luannamorim.myfinance.domain.model.Category
import io.github.luannamorim.myfinance.domain.model.Currency
import io.github.luannamorim.myfinance.domain.model.EntryKind.EXPENSE
import io.github.luannamorim.myfinance.domain.model.EntryKind.INCOME
import io.github.luannamorim.myfinance.domain.model.EntryKind.TRANSFER_IN
import io.github.luannamorim.myfinance.domain.model.EntryKind.TRANSFER_OUT
import io.github.luannamorim.myfinance.domain.model.OccurrenceState
import io.github.luannamorim.myfinance.domain.model.Owner
import io.github.luannamorim.myfinance.testutil.PHONE_TALL
import io.github.luannamorim.myfinance.testutil.brl
import io.github.luannamorim.myfinance.testutil.confirmed
import io.github.luannamorim.myfinance.testutil.d
import io.github.luannamorim.myfinance.testutil.opening
import io.github.luannamorim.myfinance.testutil.pending
import io.github.luannamorim.myfinance.testutil.rate
import io.github.luannamorim.myfinance.testutil.snapBothThemes
import io.github.luannamorim.myfinance.testutil.transfer
import io.github.luannamorim.myfinance.testutil.usd
import io.github.luannamorim.myfinance.ui.theme.FinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

/** Cash Flow dashboard state, built from a hand-computed ledger (same numbers as CashCalculatorTest). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE_TALL)
class CashFlowTest {

    @get:Rule val compose = createComposeRule()

    private val today = d("2026-11-12")
    private val categories = listOf(
        Category(10, null, INCOME, "work", "income.salary", false, 0),
        Category(20, null, EXPENSE, "key", "expense.rent", false, 1),
        Category(30, null, EXPENSE, "shopping_basket", "expense.groceries", false, 2),
        Category(40, null, EXPENSE, "bolt", "expense.electricity", false, 3),
        Category(50, null, EXPENSE, "wifi", "expense.internet", false, 4),
        Category(60, null, INCOME, "laptop", "income.freelance", false, 5),
    )
    private val ledger = CashLedger(
        adjustments = listOf(opening(brl("10000.00"), "2026-11-01")),
        occurrences = listOf(
            confirmed(INCOME, brl("9000.00"), "2026-11-05", category = 10, name = "Salary"),
            confirmed(EXPENSE, brl("2500.00"), "2026-11-10", actual = brl("2550.00"), category = 20, name = "Rent"),
            confirmed(EXPENSE, brl("312.40"), "2026-11-12", category = 30, name = "Groceries"),
            pending(EXPENSE, brl("250.00"), "2026-11-20", category = 40, name = "Electricity"),
            pending(EXPENSE, brl("120.00"), "2026-10-25", category = 50, name = "Internet"),
            pending(INCOME, brl("1500.00"), "2026-11-25", category = 60, name = "Website"),
            pending(EXPENSE, brl("2500.00"), "2026-12-10", category = 20, name = "Rent"),
            pending(INCOME, brl("9000.00"), "2026-12-05", category = 10, name = "Salary"),
        ),
    )

    private fun state(month: YearMonth = YearMonth.of(2026, 11)) =
        cashFlowState(ledger, categories, ExchangeRates.EMPTY, Currency.BRL, month, today)

    @Test
    fun currentMonth_figures() {
        val s = state()
        assertEquals(Total(brl("16137.60")), s.balance)
        // 16.137,60 − 250 − 120 + 1.500 = 17.267,60
        assertEquals(Total(brl("17267.60")), s.projectedEnd)
        assertEquals(listOf("Internet"), s.overdue.map { it.name })
        assertEquals(listOf("Electricity"), s.pendingBills.map { it.name })
        assertEquals(listOf("Website"), s.upcomingIncome.map { it.name })
        // Next month: 17.267,60 + 9.000 − 2.500 = 23.767,60
        assertEquals(Total(brl("23767.60")), s.nextMonthProjected)
        assertEquals(brl("9000.00"), s.nextMonth!!.expectedIncome.money)
    }

    @Test
    fun pastMonth_showsMonthEndBalance_andNoOverdueList() {
        val s = state(YearMonth.of(2026, 10))
        assertFalse(s.balanceIsToday)
        assertEquals(Total(brl("0.00")), s.balance)
        assertTrue(s.overdue.isEmpty())
    }

    @Test
    fun usdItem_needsARate() {
        val withUsd = ledger.copy(occurrences = ledger.occurrences + pending(EXPENSE, usd("20.00"), "2026-11-28", category = 40, name = "Cloud"))
        val noRate = cashFlowState(withUsd, categories, ExchangeRates.EMPTY, Currency.BRL, YearMonth.of(2026, 11), today)
        assertTrue(noRate.projectedEnd!!.incomplete)
        val rated = cashFlowState(withUsd, categories, ExchangeRates(listOf(rate("2026-11-12", "5.6143"))), Currency.BRL, YearMonth.of(2026, 11), today)
        // 17.267,60 − 20 × 5,6143 (112,29) = 17.155,31
        assertEquals(Total(brl("17155.31")), rated.projectedEnd)
    }

    @Test
    fun charts_useCalculatorTotals() {
        val charts = cashFlowCharts(ledger, categories, ExchangeRates.EMPTY, Currency.BRL, YearMonth.of(2026, 11), today)
        val nov = charts.incomeVsExpenses.last()
        assertEquals(YearMonth.of(2026, 11), nov.first)
        assertEquals(brl("10500.00"), nov.second) // 9.000 received + 1.500 pending
        assertEquals(brl("3112.40"), nov.third)
        assertEquals(listOf(20L, 30L, 40L), charts.expensesByCategory.map { it.category!!.id })
        // The first record's day, then today (this month's end hasn't come yet): a line from the first month.
        assertEquals(listOf(d("2026-11-01"), today), charts.balance.map { it.first })
    }

    @Test
    fun screenshots() {
        compose.snapBothThemes("cashflow") { CashFlowContent(state(), CashFlowActions()) }
    }

    @Test
    fun pnl_showsSoFar_withTheExpectedUnderneath() {
        compose.setContent { FinanceTheme { CashFlowContent(state(), CashFlowActions()) } }
        compose.onNodeWithText("P&L").assertExists()
        // So far: 9.000,00 received − 2.862,40 paid. Expected: 10.500,00 − 3.112,40.
        compose.onNodeWithText("+R$\u00A06.137,60").assertExists()
        compose.onNodeWithText("of +R$\u00A07.387,60 expected").assertExists()
        compose.onNodeWithText("PTAX", substring = true).assertDoesNotExist()
    }

    @Test
    fun nextMonth_projectedLabel_isShort() {
        compose.setContent { FinanceTheme { CashFlowContent(state(), CashFlowActions()) } }
        compose.onNodeWithText("Projected · 31/12").assertExists()
        compose.onNodeWithText("Projected at the end of December 2026").assertDoesNotExist()
    }

    @Test
    fun screenshots_withTransfers() {
        val withTransfer = ledger.copy(occurrences = ledger.occurrences + transfer(TRANSFER_OUT, brl("2000.00"), "2026-11-15", on = "2026-11-15", name = "Tesouro"))
        compose.snapBothThemes("cashflow_transfers") {
            CashFlowContent(cashFlowState(withTransfer, categories, ExchangeRates.EMPTY, Currency.BRL, YearMonth.of(2026, 11), today), CashFlowActions())
        }
        // The amount sits on the title line; where it went is underneath. The transfer itself is also listed as done.
        compose.onNodeWithText("Transfers").assertExists()
        compose.onAllNodesWithText("\u2212R$\u00A02.000,00").assertCountEquals(2)
        compose.onNodeWithText("to investment").assertExists()
        compose.onNodeWithText("Tesouro").assertExists()
    }

    @Test
    fun transfers_bothWays_showTheNet_andBothParts() {
        val both = ledger.copy(
            occurrences = ledger.occurrences +
                transfer(TRANSFER_OUT, brl("2000.00"), "2026-11-15", on = "2026-11-15", name = "Tesouro") +
                transfer(TRANSFER_IN, brl("500.00"), "2026-11-16", on = "2026-11-16", name = "Tesouro"),
        )
        compose.setContent { FinanceTheme { CashFlowContent(cashFlowState(both, categories, ExchangeRates.EMPTY, Currency.BRL, YearMonth.of(2026, 11), today), CashFlowActions()) } }
        // 500,00 back − 2.000,00 out.
        compose.onNodeWithText("\u2212R$\u00A01.500,00").assertExists()
        compose.onNodeWithText("R$\u00A02.000,00 to investment \u00B7 R$\u00A0500,00 from investment").assertExists()
    }

    private val company = Owner(1, "My Company", archived = false, position = 0)
    private val owned = ledger.copy(
        occurrences = ledger.occurrences + listOf(
            confirmed(INCOME, brl("3000.00"), "2026-11-08", category = 60, name = "Client").copy(ownerId = 1),
            confirmed(EXPENSE, brl("450.00"), "2026-11-10", category = 50, name = "Accountant").copy(ownerId = 1),
            pending(EXPENSE, brl("360.00"), "2026-11-20", category = 50, name = "Tax").copy(ownerId = 1),
        ),
    )

    private fun ownedState(filter: OwnerFilter? = null) =
        cashFlowState(owned, categories, ExchangeRates.EMPTY, Currency.BRL, YearMonth.of(2026, 11), today, listOf(company), filter)

    @Test
    fun owners_splitTheMonth_andTagTheirRows() {
        val s = ownedState()
        assertEquals(listOf(company), s.owners)
        // Personal: 9.000,00 − (2.550,00 + 312,40) = 6.137,60. Company: 3.000,00 − 450,00 = 2.550,00.
        assertEquals(listOf(null, company), s.byOwner.map { it.owner })
        assertEquals(listOf(brl("6137.60"), brl("2550.00")), s.byOwner.map { it.result.money })
        assertEquals(brl("12000.00"), s.summary!!.receivedIncome.money)
        assertEquals(listOf("Electricity" to null, "Tax" to "My Company"), s.pendingBills.map { it.name to it.owner })
    }

    @Test
    fun ownerFilter_narrowsTheMonth_butNotCash() {
        val c = ownedState(OwnerFilter.Of(1))
        assertEquals(brl("3000.00"), c.summary!!.receivedIncome.money)
        assertEquals(brl("450.00"), c.summary!!.paidExpenses.money)
        assertEquals(brl("810.00"), c.summary!!.expectedExpenses.money)
        assertEquals(listOf("Tax" to null), c.pendingBills.map { it.name to it.owner })
        assertTrue(c.overdue.isEmpty() && c.upcomingIncome.isEmpty() && c.byOwner.isEmpty())
        // Cash stays the whole ledger's: 16.137,60 + 3.000,00 − 450,00.
        assertEquals(Total(brl("18687.60")), c.balance)

        val p = ownedState(OwnerFilter.Personal)
        assertEquals(brl("9000.00"), p.summary!!.receivedIncome.money)
        assertEquals(listOf("Internet"), p.overdue.map { it.name })
        assertEquals(listOf("Electricity"), p.pendingBills.map { it.name })

        // An owner that no longer exists falls back to everything.
        assertEquals(null, cashFlowState(owned, categories, ExchangeRates.EMPTY, Currency.BRL, YearMonth.of(2026, 11), today, emptyList(), OwnerFilter.Of(1)).ownerFilter)
    }

    @Test
    fun done_listsWhatHappenedInTheMonth_newestFirst_andFollowsTheFilter() {
        val more = owned.copy(
            occurrences = owned.occurrences + listOf(
                // Due in October, paid in November: it happened in November.
                confirmed(EXPENSE, brl("80.00"), "2026-10-28", on = "2026-11-02", category = 50, name = "Late bill"),
                pending(EXPENSE, brl("99.00"), "2026-11-09", category = 50, name = "Dropped").copy(state = OccurrenceState.CANCELLED),
                confirmed(EXPENSE, brl("70.00"), "2026-12-01", category = 50, name = "December"),
            ),
        )
        val s = cashFlowState(more, categories, ExchangeRates.EMPTY, Currency.BRL, YearMonth.of(2026, 11), today, listOf(company))
        assertEquals(
            listOf("Groceries" to null, "Accountant" to "My Company", "Rent" to null, "Client" to "My Company", "Salary" to null, "Late bill" to null),
            s.done.map { it.name to it.owner },
        )
        val c = cashFlowState(more, categories, ExchangeRates.EMPTY, Currency.BRL, YearMonth.of(2026, 11), today, listOf(company), OwnerFilter.Of(1))
        assertEquals(listOf("Accountant" to null, "Client" to null), c.done.map { it.name to it.owner })
    }

    @Test
    fun done_onScreen_underWhatIsStillOpen() {
        compose.setContent { FinanceTheme { CashFlowContent(ownedState(), CashFlowActions()) } }
        compose.onNodeWithText("DONE THIS MONTH").assertExists()
        compose.onNodeWithText("Accountant").assertExists()
        compose.onNodeWithText("Salary").assertExists()
    }

    @Test
    fun owners_onScreen_cardFilters_andNarrowedHidesBalances() {
        var picked: OwnerFilter? = null
        var state by mutableStateOf(ownedState())
        compose.setContent { FinanceTheme { CashFlowContent(state, CashFlowActions(onOwnerFilter = { picked = it })) } }
        compose.onNodeWithText("BY OWNER").assertExists()
        compose.onNodeWithText("+R$\u00A02.550,00").assertExists()
        compose.onNodeWithText("in R$\u00A03.000,00 \u00B7 out R$\u00A0450,00").performClick()
        assertEquals(OwnerFilter.Of(1), picked)

        state = ownedState(OwnerFilter.Of(1))
        compose.onNodeWithText("Only what belongs to My Company this month. Cash is one, so the balances show under All.").assertExists()
        compose.onNodeWithText("Available").assertDoesNotExist()
        compose.onNodeWithText("BY OWNER").assertDoesNotExist()
    }

    @Test
    fun screenshots_withOwners() {
        compose.snapBothThemes("cashflow_owners") { CashFlowContent(ownedState(), CashFlowActions()) }
    }

    @Test
    fun screenshot_empty() {
        compose.snapBothThemes("cashflow_empty") {
            CashFlowContent(cashFlowState(CashLedger(), categories, ExchangeRates.EMPTY, Currency.BRL, YearMonth.of(2026, 11), today), CashFlowActions())
        }
    }

    @Test
    fun screenshot_charts() {
        val more = ledger.copy(
            occurrences = ledger.occurrences + listOf(
                confirmed(INCOME, brl("8800.00"), "2026-10-05", category = 10),
                confirmed(EXPENSE, brl("2500.00"), "2026-10-10", category = 20),
                confirmed(EXPENSE, brl("640.00"), "2026-10-18", category = 30),
                confirmed(INCOME, brl("8800.00"), "2026-09-05", category = 10),
                confirmed(EXPENSE, brl("3900.00"), "2026-09-10", category = 20),
            ),
            adjustments = listOf(opening(brl("4000.00"), "2026-09-01")),
        )
        compose.snapBothThemes("cashflow_charts") {
            CashFlowChartsContent(cashFlowCharts(more, categories, ExchangeRates.EMPTY, Currency.BRL, YearMonth.of(2026, 11), today), {}, {})
        }
    }
}
