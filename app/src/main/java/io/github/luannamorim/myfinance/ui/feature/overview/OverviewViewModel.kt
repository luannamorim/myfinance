package io.github.luannamorim.myfinance.ui.feature.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.luannamorim.myfinance.core.time.TimeSource
import io.github.luannamorim.myfinance.core.time.today
import io.github.luannamorim.myfinance.data.prefs.SettingsRepository
import io.github.luannamorim.myfinance.data.repository.CashRepository
import io.github.luannamorim.myfinance.data.repository.CategoryRepository
import io.github.luannamorim.myfinance.data.repository.ExchangeRateRepository
import io.github.luannamorim.myfinance.data.repository.OwnerRepository
import io.github.luannamorim.myfinance.data.repository.PortfolioRepository
import io.github.luannamorim.myfinance.domain.cash.CashCalculator
import io.github.luannamorim.myfinance.domain.cash.CashLedger
import io.github.luannamorim.myfinance.domain.cash.MonthSummary
import io.github.luannamorim.myfinance.domain.fx.Converter
import io.github.luannamorim.myfinance.domain.fx.ExchangeRates
import io.github.luannamorim.myfinance.domain.fx.Total
import io.github.luannamorim.myfinance.domain.model.Category
import io.github.luannamorim.myfinance.domain.model.Currency
import io.github.luannamorim.myfinance.domain.model.nextCurrency
import io.github.luannamorim.myfinance.domain.model.Money
import io.github.luannamorim.myfinance.domain.model.OccurrenceState
import io.github.luannamorim.myfinance.domain.model.Owner
import io.github.luannamorim.myfinance.domain.networth.NetWorth
import io.github.luannamorim.myfinance.domain.networth.NetWorthCalculator
import io.github.luannamorim.myfinance.domain.portfolio.PortfolioData
import io.github.luannamorim.myfinance.ui.common.ActionError
import io.github.luannamorim.myfinance.ui.common.OccurrenceRow
import io.github.luannamorim.myfinance.ui.common.TransferTarget
import io.github.luannamorim.myfinance.ui.common.toActionError
import io.github.luannamorim.myfinance.ui.common.transferTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class OverviewUiState(
    val loading: Boolean = true,
    val today: LocalDate = LocalDate.MIN,
    val display: Currency = Currency.BRL,
    /** What a tap on the flag switches to; null when only one currency is on. */
    val nextDisplay: Currency? = null,
    val netWorth: NetWorth? = null,
    val available: Total? = null,
    val projected: Total? = null,
    val month: MonthSummary? = null,
    /** Overdue first, then the rest due this month; at most [OverviewLimits.UPCOMING]. */
    val upcoming: List<OccurrenceRow> = emptyList(),
    val recent: List<OccurrenceRow> = emptyList(),
    val hasOpening: Boolean = false,
    val hasTransactions: Boolean = false,
    val hasAssets: Boolean = false,
    val confirming: OccurrenceRow? = null,
    /** Assets of transfers, for the confirm sheet. */
    val targets: Map<Long, TransferTarget> = emptyMap(),
    val rates: ExchangeRates = ExchangeRates.EMPTY,
    val error: ActionError? = null,
)

object OverviewLimits {
    const val UPCOMING = 5
    const val RECENT = 5
}

fun overviewState(
    cash: CashLedger,
    portfolio: PortfolioData,
    categories: List<Category>,
    rates: ExchangeRates,
    display: Currency,
    today: LocalDate,
    enabled: Set<Currency> = Currency.entries.toSet(),
    owners: List<Owner> = emptyList(),
): OverviewUiState {
    val converter = Converter(rates)
    val byId = categories.associateBy { it.id }
    // Company and project rows name their owner, as everywhere else; personal ones go untagged.
    val ownerById = owners.associateBy { it.id }
    val pending = cash.occurrences.filter { it.state == OccurrenceState.PENDING }
    // Only what is due this month (overdue included): later months belong to the Cash Flow tab.
    val monthEnd = YearMonth.from(today).atEndOfMonth()
    val upcoming = pending.filter { !it.dueDate.isAfter(monthEnd) }.sortedBy { it.dueDate }.take(OverviewLimits.UPCOMING)
    val recent = cash.occurrences.filter { it.state == OccurrenceState.CONFIRMED && it.actualDate != null }
        .sortedWith(compareByDescending<io.github.luannamorim.myfinance.domain.model.Occurrence> { it.actualDate }.thenByDescending { it.id })
        .take(OverviewLimits.RECENT)
    return OverviewUiState(
        loading = false,
        today = today,
        display = display,
        nextDisplay = nextCurrency(display, enabled).takeIf { it != display },
        netWorth = NetWorthCalculator.at(today, cash, portfolio, display, converter),
        available = CashCalculator.consolidate(CashCalculator.available(cash, today), display, converter),
        projected = CashCalculator.consolidate(CashCalculator.projected(cash, today, YearMonth.from(today).atEndOfMonth()), display, converter),
        month = CashCalculator.monthSummary(cash, YearMonth.from(today), today, display, converter),
        upcoming = upcoming.map { OccurrenceRow.of(it, byId, today, display, converter, ownerById) },
        targets = portfolio.assets.mapNotNull { portfolio.transferTarget(it.id) }.associateBy { it.assetId },
        rates = rates,
        recent = recent.map { OccurrenceRow.of(it, byId, today, display, converter, ownerById) },
        hasOpening = cash.adjustments.isNotEmpty(),
        hasTransactions = cash.occurrences.isNotEmpty(),
        hasAssets = portfolio.assets.isNotEmpty(),
    )
}

private data class Local(val confirming: Long? = null, val error: ActionError? = null)

@HiltViewModel
class OverviewViewModel @Inject constructor(
    private val cash: CashRepository,
    portfolio: PortfolioRepository,
    categories: CategoryRepository,
    rates: ExchangeRateRepository,
    private val settings: SettingsRepository,
    owners: OwnerRepository,
    private val time: TimeSource,
) : ViewModel() {

    private val local = MutableStateFlow(Local())

    /** Categories and owners, the names rows show (combine takes at most five flows). */
    private val names = combine(categories.observeAll(), owners.observeAll()) { c, o -> c to o }

    private val base = combine(cash.ledger, portfolio.data, names, rates.rates, settings.settings) { c, p, (cats, own), r, s ->
        overviewState(c, p, cats, r, s.displayCurrency, time.today(), s.enabledCurrencies, own)
    }

    val state: StateFlow<OverviewUiState> = combine(base, local) { s, l ->
        s.copy(
            confirming = l.confirming?.let { id -> s.upcoming.firstOrNull { it.id == id } },
            error = l.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OverviewUiState())

    fun setDisplay(currency: Currency) {
        viewModelScope.launch { settings.update { it.copy(displayCurrency = currency) } }
    }

    fun startConfirm(id: Long) = local.update { it.copy(confirming = id) }
    fun dismissConfirm() = local.update { it.copy(confirming = null) }

    fun confirm(actual: Money, date: LocalDate, note: String?, assetAmount: Money?) {
        val id = local.value.confirming ?: return
        local.update { it.copy(confirming = null) }
        viewModelScope.launch {
            runCatching { cash.confirm(id, actual, date, note, assetAmount) }
                .onFailure { e -> if (e is CancellationException) throw e else local.update { it.copy(error = e.toActionError()) } }
        }
    }

    fun dismissError() = local.update { it.copy(error = null) }
}
