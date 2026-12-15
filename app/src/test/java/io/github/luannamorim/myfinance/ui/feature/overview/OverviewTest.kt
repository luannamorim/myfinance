package io.github.luannamorim.myfinance.ui.feature.overview

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import kotlin.math.absoluteValue
import org.junit.Assert.assertTrue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.luannamorim.myfinance.core.time.FakeTimeSource
import io.github.luannamorim.myfinance.data.images.ImageStore
import io.github.luannamorim.myfinance.data.prefs.RateStateStore
import io.github.luannamorim.myfinance.data.rates.RateClient
import io.github.luannamorim.myfinance.data.repository.BackupTrigger
import io.github.luannamorim.myfinance.data.repository.CashRepository
import io.github.luannamorim.myfinance.data.repository.CategoryRepository
import io.github.luannamorim.myfinance.data.repository.ExchangeRateRepository
import io.github.luannamorim.myfinance.data.repository.OwnerRepository
import io.github.luannamorim.myfinance.data.repository.PortfolioRepository
import io.github.luannamorim.myfinance.data.repository.TransactionDraft
import io.github.luannamorim.myfinance.domain.cash.CashLedger
import io.github.luannamorim.myfinance.domain.fx.ExchangeRates
import io.github.luannamorim.myfinance.domain.model.Asset
import io.github.luannamorim.myfinance.domain.model.AssetCategory
import io.github.luannamorim.myfinance.domain.model.AssetFlow
import io.github.luannamorim.myfinance.domain.model.AssetGroup
import io.github.luannamorim.myfinance.domain.model.Category
import io.github.luannamorim.myfinance.domain.model.Currency
import io.github.luannamorim.myfinance.domain.model.EntryKind
import io.github.luannamorim.myfinance.domain.model.FlowKind
import io.github.luannamorim.myfinance.domain.model.OccurrenceState
import io.github.luannamorim.myfinance.domain.model.Owner
import io.github.luannamorim.myfinance.domain.model.Valuation
import io.github.luannamorim.myfinance.domain.portfolio.PortfolioData
import io.github.luannamorim.myfinance.testutil.MainDispatcherRule
import io.github.luannamorim.myfinance.testutil.PHONE_TALL
import io.github.luannamorim.myfinance.testutil.brl
import io.github.luannamorim.myfinance.testutil.confirmed
import io.github.luannamorim.myfinance.testutil.d
import io.github.luannamorim.myfinance.testutil.inMemoryDb
import io.github.luannamorim.myfinance.testutil.opening
import io.github.luannamorim.myfinance.testutil.pending
import io.github.luannamorim.myfinance.testutil.rate
import io.github.luannamorim.myfinance.testutil.snapBothThemes
import io.github.luannamorim.myfinance.testutil.testSettings
import io.github.luannamorim.myfinance.testutil.usd
import io.github.luannamorim.myfinance.ui.theme.FinanceTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.nio.file.Files

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE_TALL)
class OverviewTest {

    @get:Rule val main = MainDispatcherRule()
    @get:Rule val compose = createComposeRule()

    private val today = d("2026-11-12")
    private val categories = listOf(
        Category(10, null, EntryKind.INCOME, "work", "income.salary", false, 0),
        Category(20, null, EntryKind.EXPENSE, "key", "expense.rent", false, 1),
        Category(30, null, EntryKind.EXPENSE, "bolt", "expense.electricity", false, 2),
        Category(40, null, EntryKind.INCOME, "laptop", "income.freelance", false, 3),
        Category(50, null, EntryKind.EXPENSE, "shopping_basket", "expense.groceries", false, 4),
    )
    private val cash = CashLedger(
        adjustments = listOf(opening(brl("10000.00"), "2026-11-01"), opening(usd("500.00"), "2026-11-01")),
        occurrences = listOf(
            confirmed(EntryKind.INCOME, brl("9000.00"), "2026-11-05", category = 10, name = "Salary"),
            confirmed(EntryKind.EXPENSE, brl("2500.00"), "2026-11-10", actual = brl("2550.00"), category = 20, name = "Rent"),
            confirmed(EntryKind.EXPENSE, brl("312.40"), "2026-11-12", category = 50, name = "Groceries"),
            pending(EntryKind.EXPENSE, brl("250.00"), "2026-11-20", category = 30, name = "Electricity"),
            pending(EntryKind.INCOME, usd("1000.00"), "2026-11-25", category = 40, name = "Website"),
            pending(EntryKind.EXPENSE, brl("2500.00"), "2026-12-10", category = 20, name = "Rent"),
        ),
    )
    private val assetCategories = listOf(
        AssetCategory(1, null, AssetGroup.INVESTMENT, "receipt_long", "asset.fixed_income", false, 0),
        AssetCategory(3, null, AssetGroup.PERSONAL, "directions_car", "asset.vehicles", false, 0),
    )
    private val tesouro = Asset(10, "Tesouro Selic", 1, Currency.BRL, null, null, d("2026-01-10"), null, null, null)
    private val car = Asset(12, "Car", 3, Currency.BRL, null, null, d("2026-01-10"), null, null, null)
    private val portfolio = PortfolioData(
        assets = listOf(tesouro, car),
        flows = mapOf(
            tesouro.id to listOf(AssetFlow(1, tesouro.id, FlowKind.INITIAL, d("2026-01-10"), brl("85000.00"), null, null)),
            car.id to listOf(AssetFlow(2, car.id, FlowKind.INITIAL, d("2026-01-10"), brl("45000.00"), null, null)),
        ),
        valuations = mapOf(
            tesouro.id to listOf(Valuation(3, tesouro.id, d("2026-10-31"), brl("91240.00"), null)),
            car.id to listOf(Valuation(4, car.id, d("2026-10-01"), brl("40000.00"), null)),
        ),
        categories = assetCategories,
    )
    private val rates = ExchangeRates(listOf(rate("2026-11-12", "5.6143")))

    @Test
    fun screenshots() {
        compose.snapBothThemes("overview") { OverviewContent(overviewState(cash, portfolio, categories, rates, Currency.BRL, today), OverviewActions()) }
    }

    @Test
    fun upcomingRow_confirmSitsBesideTheAmount_onItsLine() {
        compose.setContent { FinanceTheme { OverviewContent(overviewState(cash, portfolio, categories, rates, Currency.BRL, today), OverviewActions()) } }
        // Electricity is the first upcoming row.
        val amount = compose.onNodeWithText("\u2212R$\u00A0250,00", useUnmergedTree = true).getBoundsInRoot()
        val button = compose.onAllNodesWithContentDescription("Confirm").onFirst()
        val confirm = button.getBoundsInRoot()
        assertTrue(confirm.left >= amount.right)
        val middle = { r: DpRect -> (r.top + r.bottom) / 2 }
        assertTrue((middle(confirm) - middle(amount)).value.absoluteValue < 4f)
        button.assertTouchHeightIsEqualTo(48.dp).assertTouchWidthIsEqualTo(48.dp)
    }

    @Test
    fun companyRows_carryTheirOwnerTag_personalOnesNone() {
        val company = Owner(1, "My Company", archived = false, position = 0)
        val owned = cash.copy(
            occurrences = cash.occurrences.map { if (it.name == "Groceries" || it.name == "Electricity") it.copy(ownerId = company.id) else it },
        )
        val s = overviewState(owned, portfolio, categories, rates, Currency.BRL, today, owners = listOf(company))
        assertEquals(listOf("Electricity" to "My Company", "Website" to null), s.upcoming.map { it.name to it.owner })
        assertEquals(listOf("Groceries" to "My Company", "Rent" to null, "Salary" to null), s.recent.map { it.name to it.owner })
        compose.setContent { FinanceTheme { OverviewContent(s, OverviewActions()) } }
        compose.onAllNodesWithText("My Company").assertCountEquals(2)
    }

    @Test
    fun thisMonth_showsWhatTheMonthExpects_andThePnl() {
        compose.setContent { FinanceTheme { OverviewContent(overviewState(cash, portfolio, categories, rates, Currency.BRL, today), OverviewActions()) } }
        compose.onNodeWithText("P&L").assertExists()
        // Expected income: 9.000 + US$ 1.000 at 5,6143 = 14.614,30; expected expenses: 3.112,40. Nothing "so far".
        compose.onNodeWithText("R$\u00A014.614,30").assertExists()
        compose.onNodeWithText("R$\u00A03.112,40").assertExists()
        compose.onNodeWithText("+R$\u00A011.501,90").assertExists()
        compose.onNodeWithText("R$ 9.000,00 of 14.614,30").assertDoesNotExist()
        // The transfer hint and the exchange-rate line are gone (the rate lives in Settings).
        compose.onNodeWithText("Moving money", substring = true).assertDoesNotExist()
        compose.onNodeWithText("PTAX", substring = true).assertDoesNotExist()
    }

    @Test
    fun thisMonth_negativeResult_usesTheMinusSign() {
        val short = CashLedger(
            occurrences = listOf(
                confirmed(EntryKind.EXPENSE, brl("100.00"), "2026-11-05", category = 50, name = "Groceries"),
                pending(EntryKind.EXPENSE, brl("500.00"), "2026-11-20", category = 30, name = "Electricity"),
            ),
            // So the projected balance (1.000 − 600 = 400) isn't the same figure as the P&L.
            adjustments = listOf(opening(brl("1000.00"), "2026-11-01")),
        )
        compose.setContent { FinanceTheme { OverviewContent(overviewState(short, PortfolioData(), categories, rates, Currency.BRL, today), OverviewActions()) } }
        // Expected: 0 − 600,00 (100,00 paid + 500,00 to pay).
        compose.onNodeWithText("\u2212R$\u00A0600,00").assertExists()
    }

    @Test
    fun thisMonth_negativeResult_isSpokenWithMinus() {
        val short = CashLedger(
            occurrences = listOf(
                confirmed(EntryKind.EXPENSE, brl("100.00"), "2026-11-05", category = 50, name = "Groceries"),
                pending(EntryKind.EXPENSE, brl("500.00"), "2026-11-20", category = 30, name = "Electricity"),
            ),
            // So the projected balance (1.000 − 600 = 400) isn't the same figure as the P&L.
            adjustments = listOf(opening(brl("1000.00"), "2026-11-01")),
        )
        compose.setContent { FinanceTheme { OverviewContent(overviewState(short, PortfolioData(), categories, rates, Currency.BRL, today), OverviewActions()) } }
        compose.onNodeWithContentDescription("minus R$\u00A0600,00").assertExists()
    }

    @Test
    fun displayInUsd_convertsTheRows_andShowsTheOriginal() {
        compose.snapBothThemes("overview_usd") { OverviewContent(overviewState(cash, portfolio, categories, rates, Currency.USD, today), OverviewActions()) }
        // Electricity: R$ 250,00 at 5,6143.
        compose.onNodeWithText("\u2212US$\u00A044,53").assertExists()
        compose.onNodeWithText("R$\u00A0250,00").assertExists()
    }

    @Test
    fun displayInUsd_monthWithoutOldRates_isMarkedApproximate() {
        // The only rate is 12/11: the R$ salary (05/11) can't be converted, so the expected income is only the US$ 1.000.
        compose.setContent { FinanceTheme { OverviewContent(overviewState(cash, portfolio, categories, rates, Currency.USD, today), OverviewActions()) } }
        compose.onNodeWithText("\u2248 US$\u00A01.000,00").assertExists()
    }

    @Test
    fun flag_tap_switchesToTheNextCurrency() {
        var chosen: Currency? = null
        compose.setContent { FinanceTheme { OverviewContent(overviewState(cash, portfolio, categories, rates, Currency.BRL, today), OverviewActions(onDisplay = { chosen = it })) } }
        compose.onNodeWithText("US$").assertDoesNotExist() // the R$ / US$ chips are gone
        compose.onNodeWithContentDescription("Display currency: Brazilian real. Tap for US dollar").performClick()
        assertEquals(Currency.USD, chosen)
    }

    @Test
    fun flag_withOneCurrencyOn_doesNothing() {
        compose.setContent {
            FinanceTheme { OverviewContent(overviewState(cash, portfolio, categories, rates, Currency.BRL, today, enabled = setOf(Currency.BRL)), OverviewActions()) }
        }
        compose.onNodeWithContentDescription("Display currency: Brazilian real").assertHasNoClickAction()
    }

    @Test
    fun screenshot_empty_showsOnboarding() {
        compose.snapBothThemes("overview_empty") { OverviewContent(overviewState(CashLedger(), PortfolioData(), categories, rates, Currency.BRL, today), OverviewActions()) }
        compose.onNodeWithText("Set your opening balance").assertIsDisplayed()
    }

    @Test
    fun addMenu_opensTheTransactionOrAssetEditor() {
        val opened = mutableListOf<String>()
        val actions = OverviewActions(onAddTransaction = { opened += "transaction" }, onAddAsset = { opened += "asset" })
        compose.setContent { FinanceTheme { OverviewContent(overviewState(cash, portfolio, categories, rates, Currency.BRL, today), actions) } }
        compose.onNodeWithContentDescription("Add").performClick()
        compose.onNodeWithText("Add transaction").performClick()
        compose.onNodeWithContentDescription("Add").performClick()
        compose.onNodeWithText("New asset").performClick()
        assertEquals(listOf("transaction", "asset"), opened)
        // The menu closes after a choice.
        compose.onNodeWithText("New asset").assertDoesNotExist()
    }

    @Test
    fun confirmFromUpcoming_throughTheUi() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = inMemoryDb(seed = true)
        try {
            val time = FakeTimeSource()
            val settings = testSettings()
            val cashRepo = CashRepository(db, time, BackupTrigger { })
            val rateRepo = ExchangeRateRepository(
                db, RateClient { _, _ -> "[]" },
                RateStateStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)) { File(Files.createTempDirectory("r").toFile(), "r.preferences_pb") }),
                settings, time, BackupTrigger { },
            )
            val id = runBlocking {
                val electricity = db.categoryDao().getAll().first { it.seedKey == "expense.electricity" }.id
                cashRepo.create(TransactionDraft("Electricity", electricity, EntryKind.EXPENSE, brl("250.00"), d("2026-11-12"), null))
            }
            val vm = OverviewViewModel(
                cashRepo,
                PortfolioRepository(db, time, BackupTrigger { }, ImageStore(context, Dispatchers.Unconfined)),
                CategoryRepository(db, time, BackupTrigger { }),
                rateRepo,
                settings,
                OwnerRepository(db, time, BackupTrigger { }),
                time,
            )
            compose.setContent { FinanceTheme { OverviewScreen(OverviewActions(), viewModel = vm) } }
            compose.waitUntil(5_000) { vm.state.value.upcoming.isNotEmpty() }
            compose.onAllNodesWithContentDescription("Confirm").onFirst().performClick()
            compose.onNodeWithText("Confirm payment").assertIsDisplayed()
            compose.onNodeWithText("Confirm").performClick()
            compose.waitUntil(5_000) { vm.state.value.upcoming.isEmpty() }
            assertEquals(OccurrenceState.CONFIRMED, runBlocking { cashRepo.occurrence(id)!!.state })
        } finally {
            // Not closed: the ViewModel's collectors may still query it.
        }
    }
}
