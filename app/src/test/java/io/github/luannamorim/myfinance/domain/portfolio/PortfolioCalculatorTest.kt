package io.github.luannamorim.myfinance.domain.portfolio

import io.github.luannamorim.myfinance.domain.fx.Converter
import io.github.luannamorim.myfinance.domain.fx.ExchangeRates
import io.github.luannamorim.myfinance.domain.fx.Total
import io.github.luannamorim.myfinance.domain.market.MarketData
import io.github.luannamorim.myfinance.domain.market.PricePoint
import io.github.luannamorim.myfinance.domain.market.Split
import io.github.luannamorim.myfinance.domain.market.SymbolHistory
import io.github.luannamorim.myfinance.domain.model.Asset
import io.github.luannamorim.myfinance.domain.model.AssetCategory
import io.github.luannamorim.myfinance.domain.model.AssetFlow
import io.github.luannamorim.myfinance.domain.model.AssetGroup
import io.github.luannamorim.myfinance.domain.model.Currency
import io.github.luannamorim.myfinance.domain.model.FlowKind
import io.github.luannamorim.myfinance.domain.model.Money
import io.github.luannamorim.myfinance.domain.model.Valuation
import io.github.luannamorim.myfinance.testutil.brl
import io.github.luannamorim.myfinance.testutil.d
import io.github.luannamorim.myfinance.testutil.periodGain
import io.github.luannamorim.myfinance.testutil.rate
import io.github.luannamorim.myfinance.testutil.snapshot
import io.github.luannamorim.myfinance.testutil.usd
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/** Expected values computed by hand in the comments. */
class PortfolioCalculatorTest {

    private var ids = 1L
    private fun asset(currency: Currency = Currency.BRL, category: Long = 1) =
        Asset(ids++, "Asset", category, currency, null, null, d("2026-01-10"), null, null, null)
    private fun flow(a: Asset, kind: FlowKind, amount: Money, on: String) = AssetFlow(ids++, a.id, kind, d(on), amount, null, null)
    private fun valuation(a: Asset, value: Money, on: String) = Valuation(ids++, a.id, d(on), value, null)
    private fun pct(text: String) = BigDecimal(text).setScale(10)

    private val tesouro = asset()
    private val initial = flow(tesouro, FlowKind.INITIAL, brl("5000.00"), "2026-01-10")
    private val march = valuation(tesouro, brl("5120.00"), "2026-03-31")
    private val contribution = flow(tesouro, FlowKind.CONTRIBUTION, brl("1000.00"), "2026-04-15")
    private val partial = flow(tesouro, FlowKind.PARTIAL_DISPOSAL, brl("2000.00"), "2026-05-01")
    private val june = valuation(tesouro, brl("4300.00"), "2026-06-30")
    private val full = flow(tesouro, FlowKind.FULL_DISPOSAL, brl("4350.00"), "2026-07-10")
    private val flows = listOf(initial, contribution, partial, full)
    private val valuations = listOf(march, june)

    private fun at(date: String) = PortfolioCalculator.snapshot(tesouro, flows, valuations, d(date))!!

    @Test
    fun valuation_gainAndReturn() {
        val s = at("2026-03-31")
        assertEquals(brl("5120.00"), s.value)
        assertEquals(brl("120.00"), s.gain) // 5.120 − 5.000
        assertEquals(pct("0.024"), s.simpleReturn) // 120 / 5.000 = 2,40%
        assertFalse(s.carriedForward)
    }

    @Test
    fun contributionAfterValuation_carriesForward_withoutChangingGain() {
        val s = at("2026-04-20")
        assertEquals(brl("6120.00"), s.value) // 5.120 + 1.000
        assertEquals(brl("6000.00"), s.netInvested)
        assertEquals(brl("120.00"), s.gain)
        assertTrue(s.carriedForward)
    }

    @Test
    fun partialDisposal_returnOnWhatIsStillInvested() {
        val s = at("2026-05-01")
        assertEquals(brl("4120.00"), s.value) // 6.120 − 2.000
        assertEquals(brl("4000.00"), s.netInvested) // 6.000 − 2.000
        assertEquals(brl("120.00"), s.gain)
        assertEquals(pct("0.03"), s.simpleReturn) // 120 / 4.000
    }

    @Test
    fun laterValuation_andFullDisposal() {
        assertEquals(brl("300.00"), at("2026-06-30").gain) // 4.300 − 4.000
        assertEquals(pct("0.075"), at("2026-06-30").simpleReturn) // 300 / 4.000
        val closed = at("2026-07-10")
        assertTrue(closed.closed)
        assertEquals(brl("0.00"), closed.value)
        assertEquals(brl("-350.00"), closed.netInvested) // 6.000 − (2.000 + 4.350)
        assertEquals(brl("350.00"), closed.gain)
        // Closed, nothing is left invested: the return is over everything contributed, 350 / 6.000.
        assertEquals(BigDecimal("0.0583333333"), closed.simpleReturn)
    }

    @Test
    fun closedAtALoss_returnOverContributed() {
        // Bought for 1.000, sold for 800: −20%, not −200 ÷ 200 still "invested" = −100%.
        val a = asset()
        val f = listOf(flow(a, FlowKind.INITIAL, brl("1000.00"), "2026-01-10"), flow(a, FlowKind.FULL_DISPOSAL, brl("800.00"), "2026-03-01"))
        val s = PortfolioCalculator.snapshot(a, f, emptyList(), d("2026-03-01"))!!
        assertEquals(brl("-200.00"), s.gain)
        assertEquals(pct("-0.2"), s.simpleReturn)
    }

    @Test
    fun openWithEverythingWithdrawn_hasNoReturn() {
        // 1.000 in, 1.000 out, still worth 300: gain 300 over nothing invested.
        val a = asset()
        val f = listOf(flow(a, FlowKind.INITIAL, brl("1000.00"), "2026-01-10"), flow(a, FlowKind.WITHDRAWAL, brl("1000.00"), "2026-03-01"))
        val s = PortfolioCalculator.snapshot(a, f, listOf(valuation(a, brl("300.00"), "2026-03-31")), d("2026-03-31"))!!
        assertEquals(brl("300.00"), s.gain)
        assertNull(s.simpleReturn)
    }

    @Test
    fun beforeFirstRecord_isNull() {
        assertNull(PortfolioCalculator.snapshot(tesouro, flows, valuations, d("2026-01-09")))
    }

    @Test
    fun sameDayValuation_includesSameDayFlows() {
        val a = asset()
        val f = listOf(flow(a, FlowKind.INITIAL, brl("1000.00"), "2026-01-10"), flow(a, FlowKind.CONTRIBUTION, brl("500.00"), "2026-02-01"))
        val v = listOf(valuation(a, brl("1600.00"), "2026-02-01"))
        val s = PortfolioCalculator.snapshot(a, f, v, d("2026-02-01"))!!
        assertEquals(brl("1600.00"), s.value) // not 1.600 + 500
        assertEquals(brl("100.00"), s.gain)
    }

    @Test
    fun inheritedCar_zeroInitial_hasNoReturn() {
        val car = asset()
        val s = PortfolioCalculator.snapshot(car, listOf(flow(car, FlowKind.INITIAL, brl("0.00"), "2026-01-10")), listOf(valuation(car, brl("40000.00"), "2026-01-10")), d("2026-11-12"))!!
        assertEquals(brl("40000.00"), s.gain)
        assertNull(s.simpleReturn)
    }

    @Test
    fun withdrawalLargerThanValue_clampsAtZero() {
        val a = asset()
        val f = listOf(flow(a, FlowKind.INITIAL, brl("1000.00"), "2026-01-10"), flow(a, FlowKind.WITHDRAWAL, brl("1500.00"), "2026-03-01"))
        val v = listOf(valuation(a, brl("1200.00"), "2026-02-01"))
        assertEquals(brl("0.00"), PortfolioCalculator.snapshot(a, f, v, d("2026-03-01"))!!.value)
    }

    @Test
    fun valuationRows_keepEarlierRowsAsTheyWere() {
        val rows = PortfolioCalculator.valuationRows(tesouro, flows, valuations)
        assertEquals(listOf(brl("120.00"), brl("300.00")), rows.map { it.gain })
        assertEquals(brl("5000.00"), rows[0].netInvested)
        assertEquals(brl("4000.00"), rows[1].netInvested)
        assertEquals(listOf(pct("0.024"), pct("0.075")), rows.map { it.simpleReturn }) // 120 / 5.000, 300 / 4.000
    }

    @Test
    fun periodGain_removesNetFlows() {
        // 31/03 → 30/06: (4.300 − 5.120) − (1.000 − 2.000) = 180
        assertEquals(brl("180.00"), PortfolioCalculator.periodGain(tesouro, flows, valuations, d("2026-03-31"), d("2026-06-30")))
        // Asset created inside the period: value at start is 0, flows count: 5.120 − 5.000 = 120
        assertEquals(brl("120.00"), PortfolioCalculator.periodGain(tesouro, flows, valuations, d("2025-12-31"), d("2026-03-31")))
        assertNull(PortfolioCalculator.periodGain(tesouro, flows, valuations, d("2025-01-01"), d("2025-12-31")))
    }

    @Test
    fun usdAsset_gainInBrlIncludesCurrencyEffect() {
        val etf = asset(Currency.USD)
        val f = listOf(flow(etf, FlowKind.INITIAL, usd("1000.00"), "2026-02-02"))
        val v = listOf(valuation(etf, usd("1100.00"), "2026-11-12"))
        val converter = Converter(ExchangeRates(listOf(rate("2026-02-02", "5.0000"), rate("2026-11-12", "5.6143"))))
        val s = PortfolioCalculator.snapshot(etf, f, v, d("2026-11-12"))!!
        assertEquals(usd("100.00"), s.gain)
        val brl = PortfolioCalculator.convertedSnapshot(s, f, d("2026-11-12"), Currency.BRL, converter)
        assertEquals(Total(brl("5000.00")), brl.contributed)
        assertEquals(Total(brl("6175.73")), brl.value) // 1.100 × 5,6143
        assertEquals(Total(brl("1175.73")), brl.gain)
    }

    private val etfRates = Converter(ExchangeRates(listOf(rate("2026-02-02", "5.0000"), rate("2026-11-12", "5.6143"))))

    @Test
    fun usdAsset_gainSplitsIntoAssetAndExchange() {
        // US$ 100 of gain at today's 5,6143 = 561,43; the rest of the 1.175,73 is the dollar going from 5,00 to
        // 5,6143 on the US$ 1.000 invested: 1.000 × 0,6143 = 614,30.
        val etf = asset(Currency.USD)
        val f = listOf(flow(etf, FlowKind.INITIAL, usd("1000.00"), "2026-02-02"))
        val s = PortfolioCalculator.snapshot(etf, f, listOf(valuation(etf, usd("1100.00"), "2026-11-12")), d("2026-11-12"))!!
        val brl = PortfolioCalculator.convertedSnapshot(s, f, d("2026-11-12"), Currency.BRL, etfRates)
        assertEquals(Total(brl("561.43")), brl.assetGain)
        assertEquals(Total(brl("614.30")), brl.exchangeEffect)
        assertEquals(BigDecimal("5.0000"), brl.averageRate)
        assertEquals(BigDecimal("5.6143"), brl.currentRate)
    }

    @Test
    fun usdAsset_dollarFell_exchangeTakesMoreThanThePriceMoved() {
        // US$ 121,03 at 5,8825 = R$ 711,96 (711,958975); now US$ 118,68 at 5,7446 = R$ 681,77 (681,769128).
        // Gain −30,19 = asset −2,35 × 5,7446 (−13,4998 → −13,50) + exchange −16,69.
        val stock = asset(Currency.USD)
        val f = listOf(flow(stock, FlowKind.INITIAL, usd("121.03"), "2026-10-01"))
        val s = PortfolioCalculator.snapshot(stock, f, listOf(valuation(stock, usd("118.68"), "2026-11-26")), d("2026-11-26"))!!
        val converter = Converter(ExchangeRates(listOf(rate("2026-10-01", "5.8825"), rate("2026-11-26", "5.7446"))))
        val brl = PortfolioCalculator.convertedSnapshot(s, f, d("2026-11-26"), Currency.BRL, converter)
        assertEquals(Total(brl("-30.19")), brl.gain)
        assertEquals(Total(brl("-13.50")), brl.assetGain)
        assertEquals(Total(brl("-16.69")), brl.exchangeEffect)
    }

    @Test
    fun averageRate_weighsContributions_andExchangeCountsWithdrawals() {
        // US$ 1.000 at 5,00 and US$ 3.000 at 6,00: (5.000 + 18.000) ÷ 4.000 = 5,75; the sale at 7,00 doesn't move it.
        // Worth US$ 3.600 at 5,50 = 19.800. Gain in R$ = 19.800 + 3.500 − 23.000 = 300;
        // asset (3.600 − 3.500) × 5,5 = 550; exchange 300 − 550 = −250 (= 3.500 × 5,5 − (23.000 − 3.500)).
        val etf = asset(Currency.USD)
        val f = listOf(
            flow(etf, FlowKind.INITIAL, usd("1000.00"), "2026-02-02"),
            flow(etf, FlowKind.CONTRIBUTION, usd("3000.00"), "2026-06-01"),
            flow(etf, FlowKind.WITHDRAWAL, usd("500.00"), "2026-09-01"),
        )
        val converter = Converter(ExchangeRates(listOf(rate("2026-02-02", "5.0000"), rate("2026-06-01", "6.0000"), rate("2026-09-01", "7.0000"), rate("2026-11-12", "5.5000"))))
        val s = PortfolioCalculator.snapshot(etf, f, listOf(valuation(etf, usd("3600.00"), "2026-11-12")), d("2026-11-12"))!!
        val brl = PortfolioCalculator.convertedSnapshot(s, f, d("2026-11-12"), Currency.BRL, converter)
        assertEquals(Total(brl("300.00")), brl.gain)
        assertEquals(Total(brl("550.00")), brl.assetGain)
        assertEquals(Total(brl("-250.00")), brl.exchangeEffect)
        assertEquals(BigDecimal("5.7500"), brl.averageRate)
        assertEquals(BigDecimal("0.0153846154"), brl.simpleReturn) // 300 ÷ (23.000 − 3.500)
    }

    @Test
    fun brlAsset_inUsd_exchangeGoesTheOtherWay() {
        // R$ 5.000 at 5,00 = US$ 1.000; worth R$ 5.500 at 5,50 = US$ 1.000: nothing gained in dollars.
        // Asset R$ 500 ÷ 5,5 = US$ 90,91; exchange −90,91. Rates stay US$ 1 = R$ x.
        val cdb = asset(Currency.BRL)
        val f = listOf(flow(cdb, FlowKind.INITIAL, brl("5000.00"), "2026-02-02"))
        val s = PortfolioCalculator.snapshot(cdb, f, listOf(valuation(cdb, brl("5500.00"), "2026-11-12")), d("2026-11-12"))!!
        val converter = Converter(ExchangeRates(listOf(rate("2026-02-02", "5.0000"), rate("2026-11-12", "5.5000"))))
        val inUsd = PortfolioCalculator.convertedSnapshot(s, f, d("2026-11-12"), Currency.USD, converter)
        assertEquals(Total(usd("0.00")), inUsd.gain)
        assertEquals(Total(usd("90.91")), inUsd.assetGain)
        assertEquals(Total(usd("-90.91")), inUsd.exchangeEffect)
        assertEquals(BigDecimal("5.0000"), inUsd.averageRate)
        assertEquals(BigDecimal("5.5000"), inUsd.currentRate)
    }

    @Test
    fun sameCurrency_hasNoExchangeEffect() {
        val s = at("2026-06-30")
        val same = PortfolioCalculator.convertedSnapshot(s, flows, d("2026-06-30"), Currency.BRL, Converter(ExchangeRates.EMPTY))
        assertEquals(Total(s.gain), same.assetGain)
        assertEquals(Total(brl("0.00")), same.exchangeEffect)
        assertNull(same.averageRate)
        assertNull(same.currentRate)
    }

    @Test
    fun missingRate_leavesTheSplitIncomplete() {
        // No rate on or before the contribution: the R$ figures are partial, so is the split, and there is no average.
        val etf = asset(Currency.USD)
        val f = listOf(flow(etf, FlowKind.INITIAL, usd("1000.00"), "2026-01-15"))
        val s = PortfolioCalculator.snapshot(etf, f, listOf(valuation(etf, usd("1100.00"), "2026-11-12")), d("2026-11-12"))!!
        val brl = PortfolioCalculator.convertedSnapshot(s, f, d("2026-11-12"), Currency.BRL, etfRates)
        assertTrue(brl.exchangeEffect.incomplete)
        assertNull(brl.averageRate)
    }

    @Test
    fun totals_returnIsGainOverInvested() {
        // On 30/06 the Tesouro is worth 4.300 with 4.000 still invested (6.000 − 2.000): 300 ÷ 4.000 = 7,50%.
        val data = PortfolioData(assets = listOf(tesouro), flows = mapOf(tesouro.id to flows), valuations = mapOf(tesouro.id to valuations))
        val t = PortfolioCalculator.totals(data, d("2026-06-30"), Currency.BRL, Converter(ExchangeRates.EMPTY))
        assertEquals(Total(brl("4000.00")), t.invested)
        assertEquals(Total(brl("300.00")), t.gain)
        assertEquals(pct("0.075"), t.simpleReturn)
        // Only an inherited car: nothing invested, no return.
        val car = asset()
        val onlyCar = PortfolioData(
            assets = listOf(car),
            flows = mapOf(car.id to listOf(flow(car, FlowKind.INITIAL, brl("0.00"), "2026-01-10"))),
            valuations = mapOf(car.id to listOf(valuation(car, brl("40000.00"), "2026-01-10"))),
        )
        assertNull(PortfolioCalculator.totals(onlyCar, d("2026-11-12"), Currency.BRL, Converter(ExchangeRates.EMPTY)).simpleReturn)
    }

    @Test
    fun totals_openAssetsAndRealizedClosed() {
        val open = asset()
        val data = PortfolioData(
            assets = listOf(tesouro, open),
            flows = mapOf(tesouro.id to flows, open.id to listOf(flow(open, FlowKind.INITIAL, brl("1000.00"), "2026-08-01"))),
            valuations = mapOf(tesouro.id to valuations, open.id to listOf(valuation(open, brl("1100.00"), "2026-10-01"))),
        )
        val t = PortfolioCalculator.totals(data, d("2026-11-12"), Currency.BRL, Converter(ExchangeRates.EMPTY))
        assertEquals(Total(brl("1100.00")), t.value)
        assertEquals(Total(brl("1000.00")), t.invested)
        assertEquals(Total(brl("100.00")), t.gain)
        assertEquals(Total(brl("350.00")), t.realizedClosed)
        assertEquals(d("2026-10-01"), t.lastValuationDate)
        assertEquals(1, t.openCount)
        assertEquals(1, t.closedCount)
    }

    @Test
    fun allocation_sharesSumToOne() {
        val categories = listOf(AssetCategory(1, "A", AssetGroup.INVESTMENT, "x", null, false, 0), AssetCategory(2, "B", AssetGroup.INVESTMENT, "x", null, false, 1), AssetCategory(3, "C", AssetGroup.PERSONAL, "x", null, false, 2))
        val a = asset(category = 1)
        val b = asset(category = 2)
        val c = asset(category = 3)
        val data = PortfolioData(
            assets = listOf(a, b, c),
            flows = mapOf(a.id to listOf(flow(a, FlowKind.INITIAL, brl("6000.00"), "2026-01-10")), b.id to listOf(flow(b, FlowKind.INITIAL, brl("3000.00"), "2026-01-10")), c.id to listOf(flow(c, FlowKind.INITIAL, brl("1000.00"), "2026-01-10"))),
            categories = categories,
        )
        val all = Allocation.of(data, d("2026-11-12"), Currency.BRL, Converter(ExchangeRates.EMPTY))
        assertEquals(listOf(BigDecimal("0.6000"), BigDecimal("0.3000"), BigDecimal("0.1000")), all.map { it.share })
        val investments = Allocation.of(data, d("2026-11-12"), Currency.BRL, Converter(ExchangeRates.EMPTY), AssetGroup.INVESTMENT)
        assertEquals(listOf(1L, 2L), investments.map { it.categoryId })

        // Thirds: 0,3333 × 3 = 0,9999 → the largest slice takes the remainder.
        val thirds = PortfolioData(
            assets = listOf(a, b, c),
            flows = listOf(a, b, c).associate { it.id to listOf(flow(it, FlowKind.INITIAL, brl("100.00"), "2026-01-10")) },
            categories = categories,
        )
        val shares = Allocation.of(thirds, d("2026-11-12"), Currency.BRL, Converter(ExchangeRates.EMPTY)).map { it.share }
        assertEquals(BigDecimal.ONE.setScale(4), shares.reduce(BigDecimal::add))
    }

    @Test
    fun series_startsAtFirstRecord_andEndsToday() {
        val dates = Series.sampleDates(Period.Y1, d("2026-01-10"), d("2026-11-12"))
        assertEquals(d("2026-01-31"), dates.first())
        assertEquals(d("2026-11-12"), dates.last())
        assertEquals(11, dates.size) // Jan..Oct month ends + today
        val month = Series.sampleDates(Period.M1, d("2026-01-10"), d("2026-11-12"))
        assertEquals(d("2026-10-12"), month.first())
        assertEquals(d("2026-11-12"), month.last())
        assertTrue(Series.sampleDates(Period.ALL, d("2026-11-20"), d("2026-11-12")).isEmpty())
    }

    @Test
    fun series_cumulativeGainKeepsClosedAssets() {
        val data = PortfolioData(assets = listOf(tesouro), flows = mapOf(tesouro.id to flows), valuations = mapOf(tesouro.id to valuations))
        val points = Series.portfolio(data, Period.ALL, d("2026-11-12"), Currency.BRL, Converter(ExchangeRates.EMPTY))
        val last = points.last()
        assertEquals(brl("0.00"), last.value.money)
        assertEquals(brl("350.00"), last.gain.money)
        assertEquals(brl("5120.00"), points.first { it.date == d("2026-03-31") }.value.money)
    }

    // --- Tracked assets (ticker != null): value = quantity × quote ---

    private fun tracked(ticker: String = "AAPL") =
        Asset(ids++, "Tracked", 1, Currency.USD, null, null, d("2026-11-02"), null, null, null, ticker)
    private fun shares(a: Asset, kind: FlowKind, amount: Money, on: String, quantity: String) =
        AssetFlow(ids++, a.id, kind, d(on), amount, BigDecimal(quantity), null)
    private fun market(symbol: String, prices: List<Pair<String, String>>, splits: List<Split> = emptyList()) =
        MarketData(mapOf(symbol to SymbolHistory(prices.map { (on, p) -> PricePoint(d(on), BigDecimal(p)) }, splits)))

    private val aapl = tracked()
    private val aaplFlows = listOf(shares(aapl, FlowKind.INITIAL, usd("1000.00"), "2026-11-02", "2.5"))
    private val aaplMarket = market("AAPL", listOf("2026-11-20" to "347.19"))

    @Test
    fun tracked_valueIsQuantityTimesPrice() {
        val s = PortfolioCalculator.snapshot(aapl, aaplFlows, emptyList(), aaplMarket, d("2026-11-23"))!!
        assertEquals(usd("867.98"), s.value) // 2,5 × 347,19 = 867,975
        assertEquals(usd("-132.02"), s.gain)
        assertEquals(BigDecimal("2.5"), s.quantity)
        assertEquals(d("2026-11-20"), s.price!!.date)
        assertEquals(d("2026-11-20"), s.lastValuationDate)
        assertFalse(s.carriedForward)
    }

    @Test
    fun tracked_splitMidSeries() {
        val nvda = tracked("NVDA")
        val f = listOf(shares(nvda, FlowKind.INITIAL, usd("2321.60"), "2024-06-03", "2"))
        val m = market(
            "NVDA", listOf("2024-06-07" to "1208.88", "2024-06-10" to "121.79"),
            listOf(Split(d("2024-06-10"), BigDecimal(10), BigDecimal.ONE)),
        )
        assertEquals(usd("2417.76"), PortfolioCalculator.valueAt(nvda, f, emptyList(), m, d("2024-06-07")))
        assertEquals(usd("2435.80"), PortfolioCalculator.valueAt(nvda, f, emptyList(), m, d("2024-06-10")))
    }

    @Test
    fun tracked_splitAfterLastPrice_dividesThePrice() {
        // The split is stored before the day's first candle: 06-07's raw close is pre-split.
        val nvda = tracked("NVDA")
        val f = listOf(shares(nvda, FlowKind.INITIAL, usd("2321.60"), "2024-06-03", "2"))
        val m = market("NVDA", listOf("2024-06-07" to "1209.98"), listOf(Split(d("2024-06-10"), BigDecimal(10), BigDecimal.ONE)))
        val s = PortfolioCalculator.snapshot(nvda, f, emptyList(), m, d("2024-06-10"))!!
        assertEquals(usd("2419.96"), s.value) // 20 × 120,998
        assertEquals(0, BigDecimal(20).compareTo(s.quantity))
        assertEquals(0, BigDecimal("120.998").compareTo(s.price!!.price))
    }

    @Test
    fun tracked_valueOverflow_fallsBackToNetInvested() {
        val f = listOf(shares(aapl, FlowKind.INITIAL, usd("1000.00"), "2026-11-02", "999999999999"))
        val m = market("AAPL", listOf("2026-11-20" to "9999999"))
        val s = PortfolioCalculator.snapshot(aapl, f, emptyList(), m, d("2026-11-23"))!!
        assertEquals(usd("1000.00"), s.value)
        assertNull(s.price)
    }

    @Test
    fun tracked_crypto_tinyPrice() {
        val shib = tracked("SHIB-USD")
        val f = listOf(shares(shib, FlowKind.INITIAL, usd("200.00"), "2026-11-02", "50000000"))
        val m = market("SHIB-USD", listOf("2026-11-20" to "0.00000379"))
        assertEquals(usd("189.50"), PortfolioCalculator.valueAt(shib, f, emptyList(), m, d("2026-11-23")))
    }

    @Test
    fun tracked_withoutPrice_isNetInvested() {
        val s = PortfolioCalculator.snapshot(aapl, aaplFlows, emptyList(), MarketData.EMPTY, d("2026-11-23"))!!
        assertEquals(usd("1000.00"), s.value)
        assertNull(s.price)
    }

    @Test
    fun tracked_closed_isZero() {
        val f = aaplFlows + shares(aapl, FlowKind.FULL_DISPOSAL, usd("900.00"), "2026-11-10", "2.5")
        val s = PortfolioCalculator.snapshot(aapl, f, emptyList(), aaplMarket, d("2026-11-23"))!!
        assertTrue(s.closed)
        assertEquals(usd("0.00"), s.value)
    }

    private fun trackedData(vararg extra: Pair<Asset, List<AssetFlow>>, valuations: Map<Long, List<Valuation>> = emptyMap()) = PortfolioData(
        assets = listOf(aapl) + extra.map { it.first },
        flows = mapOf(aapl.id to aaplFlows) + extra.associate { it.first.id to it.second },
        valuations = valuations,
    )

    @Test
    fun totals_trackedWithoutPrice_usesInvested() {
        val t = PortfolioCalculator.totals(trackedData(), d("2026-11-23"), Currency.USD, Converter(ExchangeRates.EMPTY))
        assertEquals(usd("1000.00"), t.value.money)
        assertFalse(t.value.incomplete)
    }

    @Test
    fun totals_lastValuationDate_ignoresTracked() {
        val manual = Asset(ids++, "Manual", 1, Currency.USD, null, null, d("2026-10-01"), null, null, null)
        val data = trackedData(
            manual to listOf(flow(manual, FlowKind.INITIAL, usd("500.00"), "2026-10-01")),
            valuations = mapOf(manual.id to listOf(valuation(manual, usd("520.00"), "2026-10-31"))),
        ).copy(market = aaplMarket)
        val t = PortfolioCalculator.totals(data, d("2026-11-23"), Currency.USD, Converter(ExchangeRates.EMPTY))
        assertEquals(d("2026-10-31"), t.lastValuationDate)
    }

    // --- Day change of tracked assets: shares held × (last close − previous close) ---

    private fun dayOf(flows: List<AssetFlow>, m: MarketData, at: String): DayChange? {
        val s = PortfolioCalculator.snapshot(aapl, flows, emptyList(), m, d(at))!!
        return PortfolioCalculator.dayChange(s, m, d(at))
    }

    @Test
    fun dayChange_sharesTimesTheCloseToCloseMove() {
        val m = market("AAPL", listOf("2026-11-19" to "340.00", "2026-11-20" to "347.19"))
        val day = dayOf(aaplFlows, m, "2026-11-20")!!
        assertEquals(usd("17.98"), day.amount) // 2,5 × 7,19 = 17,975
        assertEquals(usd("850.00"), day.base) // 2,5 × 340
        assertEquals(pct("0.0211470588"), day.ratio) // 7,19 ÷ 340
        assertEquals(d("2026-11-20"), day.date)
    }

    @Test
    fun dayChange_onAWeekend_isTheLastTradingDay() {
        val m = market("AAPL", listOf("2026-11-19" to "350.00", "2026-11-20" to "347.19"))
        val day = dayOf(aaplFlows, m, "2026-11-22")!!
        assertEquals(usd("-7.02"), day.amount) // 2,5 × −2,81 = −7,025, half-even
        assertEquals(d("2026-11-20"), day.date)
    }

    @Test
    fun dayChange_acrossASplit_comparesAdjustedCloses() {
        val nvda = tracked("NVDA")
        val f = listOf(shares(nvda, FlowKind.INITIAL, usd("2321.60"), "2024-06-03", "2"))
        val m = market(
            "NVDA", listOf("2024-06-07" to "1208.88", "2024-06-10" to "121.79"),
            listOf(Split(d("2024-06-10"), BigDecimal(10), BigDecimal.ONE)),
        )
        val s = PortfolioCalculator.snapshot(nvda, f, emptyList(), m, d("2024-06-10"))!!
        val day = PortfolioCalculator.dayChange(s, m, d("2024-06-10"))!!
        assertEquals(usd("18.04"), day.amount) // 20 × (121,79 − 120,888)
        assertEquals(pct("0.0074614519"), day.ratio)
    }

    @Test
    fun dayChange_none_withoutAPreviousClose_orForManualAndClosedAssets() {
        assertNull(dayOf(aaplFlows, aaplMarket, "2026-11-20"))
        val m = market("AAPL", listOf("2026-11-19" to "340.00", "2026-11-20" to "347.19"))
        assertNull(dayOf(aaplFlows + shares(aapl, FlowKind.FULL_DISPOSAL, usd("900.00"), "2026-11-20", "2.5"), m, "2026-11-20"))
        val manual = asset(Currency.USD)
        val s = PortfolioCalculator.snapshot(manual, listOf(flow(manual, FlowKind.INITIAL, usd("10.00"), "2026-01-10")), emptyList(), m, d("2026-11-20"))!!
        assertNull(PortfolioCalculator.dayChange(s, m, d("2026-11-20")))
    }

    @Test
    fun dayTotal_convertsAtTheDayRate_andKeepsACommonDate() {
        val m = market("AAPL", listOf("2026-11-19" to "340.00", "2026-11-20" to "347.19"))
        val usdDay = dayOf(aaplFlows, m, "2026-11-20")!!
        val brlDay = DayChange(brl("-10.00"), brl("1000.00"), pct("-0.01"), d("2026-11-20"))
        val converter = Converter(ExchangeRates(listOf(rate("2026-11-20", "5.0000"))))
        val total = PortfolioCalculator.dayTotal(listOf(usdDay, brlDay), Currency.BRL, converter, d("2026-11-20"))!!
        assertEquals(brl("79.90"), total.amount.money) // 17,98 × 5 − 10
        assertFalse(total.amount.incomplete)
        assertEquals(pct("0.0152190476"), total.ratio) // 79,90 ÷ (850 × 5 + 1.000)
        assertEquals(d("2026-11-20"), total.date)

        // Crypto on Sunday, stocks from Friday: no single date.
        val mixed = PortfolioCalculator.dayTotal(listOf(usdDay, brlDay.copy(date = d("2026-11-22"))), Currency.BRL, converter, d("2026-11-22"))!!
        assertNull(mixed.date)
        assertNull(PortfolioCalculator.dayTotal(emptyList(), Currency.BRL, converter, d("2026-11-22")))
        // A missing rate: the sum is partial and has no percentage.
        val partial = PortfolioCalculator.dayTotal(listOf(usdDay, brlDay), Currency.BRL, Converter(ExchangeRates.EMPTY), d("2026-11-20"))!!
        assertTrue(partial.amount.incomplete)
        assertNull(partial.ratio)
    }
}
