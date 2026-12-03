package io.github.luannamorim.myfinance.ui.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.luannamorim.myfinance.core.format.Formats
import io.github.luannamorim.myfinance.data.prefs.PriceError
import io.github.luannamorim.myfinance.data.prefs.PriceState
import io.github.luannamorim.myfinance.domain.model.AppSettings
import io.github.luannamorim.myfinance.domain.model.Currency
import io.github.luannamorim.myfinance.domain.model.Money
import io.github.luannamorim.myfinance.domain.model.RegionFormat
import io.github.luannamorim.myfinance.testutil.PHONE_TALL
import io.github.luannamorim.myfinance.ui.common.LocalFormats
import io.github.luannamorim.myfinance.ui.components.AmountDisplay
import io.github.luannamorim.myfinance.ui.theme.FinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

/** Settings → Currency: which currencies the Overview flag switches between. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE_TALL)
class CurrencySettingsTest {

    @get:Rule val compose = createComposeRule()

    private fun show(
        settings: AppSettings,
        priceState: PriceState = PriceState(),
        onUpdate: ((AppSettings) -> AppSettings) -> Unit = {},
    ) = compose.setContent {
        FinanceTheme {
            CurrencySettingsContent(
                CurrencyUiState(loading = false, settings = settings, priceState = priceState),
                CurrencyActions(onUpdate = onUpdate),
            )
        }
    }

    @Test
    fun displayCurrency_setsTheRegionalFormat() {
        var settings by mutableStateOf(AppSettings())
        compose.setContent {
            FinanceTheme {
                CompositionLocalProvider(LocalFormats provides Formats.from(settings, Locale.US)) {
                    Column {
                        AmountDisplay(Money(123_456, Currency.BRL))
                        CurrencySettingsContent(
                            CurrencyUiState(loading = false, settings = settings),
                            CurrencyActions(onUpdate = { settings = it(settings) }),
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("R$\u00a01.234,56").assertIsDisplayed()
        compose.onNodeWithText("Numbers and dates follow it: 1.234,56 · 31/12/2026").assertIsDisplayed()
        // "Show totals in" comes before "Default for new entries".
        compose.onAllNodesWithText("US$")[0].performClick()
        assertEquals(Currency.USD, settings.displayCurrency)
        assertEquals(RegionFormat.UNITED_STATES, settings.region)
        compose.onNodeWithText("R$\u00a01,234.56").assertIsDisplayed()
        compose.onNodeWithText("Numbers and dates follow it: 1,234.56 · 12/31/2026").assertIsDisplayed()
        compose.onAllNodesWithText("R$")[0].performClick()
        assertEquals(RegionFormat.BRAZIL, settings.region)
        compose.onNodeWithText("R$\u00a01.234,56").assertIsDisplayed()
    }

    @Test
    fun turningOffUsd_updatesSettings() {
        var result: AppSettings? = null
        show(AppSettings()) { transform -> result = transform(AppSettings()) }
        compose.onNodeWithText("US dollar · US$").performClick()
        assertEquals(setOf(Currency.BRL), result?.enabledCurrencies)
    }

    @Test
    fun lastCurrency_switchIsDisabled() {
        show(AppSettings(enabledCurrencies = setOf(Currency.BRL)))
        compose.onNodeWithText("Brazilian real · R$").assertIsNotEnabled()
    }

    @Test
    fun showTotalsIn_listsOnlyEnabled_defaultForNewEntriesListsAll() {
        show(AppSettings(enabledCurrencies = setOf(Currency.BRL)))
        // "Show totals in": R$ only. "Default for new entries": R$ and US$.
        compose.onAllNodesWithText("R$").assertCountEquals(2)
        compose.onAllNodesWithText("US$").assertCountEquals(1)
    }

    @Test
    fun stocksSwitch_updatesSetting() {
        var result: AppSettings? = null
        show(AppSettings(autoFetchPrices = true), onUpdate = { transform -> result = transform(AppSettings(autoFetchPrices = true)) })
        compose.onNodeWithText("Fetch stock and crypto quotes").performClick()
        assertEquals(false, result?.autoFetchPrices)
    }

    @Test
    fun stocksError_shown() {
        show(AppSettings(), PriceState(lastError = PriceError.NETWORK))
        compose.onNodeWithText("Couldn't reach Yahoo Finance. The last quotes stay in use.").assertExists()
    }

    @Test
    @Config(qualifiers = "pt-rBR-w360dp-h1400dp-xhdpi")
    fun ptBr_showsStocksCard() {
        show(AppSettings())
        compose.onNodeWithText("Ações e cripto", ignoreCase = true).assertExists()
    }
}
