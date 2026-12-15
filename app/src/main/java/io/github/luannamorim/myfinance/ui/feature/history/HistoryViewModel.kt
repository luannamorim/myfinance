package io.github.luannamorim.myfinance.ui.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.luannamorim.myfinance.core.time.TimeSource
import io.github.luannamorim.myfinance.core.time.today
import io.github.luannamorim.myfinance.data.repository.CashRepository
import io.github.luannamorim.myfinance.data.prefs.SettingsRepository
import io.github.luannamorim.myfinance.data.repository.CategoryRepository
import io.github.luannamorim.myfinance.data.repository.ExchangeRateRepository
import io.github.luannamorim.myfinance.data.repository.OwnerRepository
import io.github.luannamorim.myfinance.domain.cash.CashLedger
import io.github.luannamorim.myfinance.domain.cash.History
import io.github.luannamorim.myfinance.domain.cash.HistoryEntry
import io.github.luannamorim.myfinance.domain.cash.HistoryFilter
import io.github.luannamorim.myfinance.domain.cash.OwnerFilter
import io.github.luannamorim.myfinance.domain.fx.Converter
import io.github.luannamorim.myfinance.domain.fx.ExchangeRates
import io.github.luannamorim.myfinance.domain.model.AdjustmentKind
import io.github.luannamorim.myfinance.domain.model.Category
import io.github.luannamorim.myfinance.domain.model.Currency
import io.github.luannamorim.myfinance.domain.model.Owner
import io.github.luannamorim.myfinance.ui.common.OccurrenceRow
import io.github.luannamorim.myfinance.ui.common.ownersToOffer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** A history line ready to show. */
sealed interface HistoryItem {
    data class Transaction(val row: OccurrenceRow) : HistoryItem
    data class Adjustment(val entry: HistoryEntry.Adjustment) : HistoryItem
}

data class HistoryUiState(
    val loading: Boolean = true,
    val filter: HistoryFilter = HistoryFilter(YearMonth.now()),
    /** The month's lines, newest first. */
    val items: List<HistoryItem> = emptyList(),
    val categories: List<Category> = emptyList(),
    val hasAnyData: Boolean = false,
    val today: LocalDate = LocalDate.MIN,
    /** The owners the filter offers (empty: no filter row). */
    val owners: List<Owner> = emptyList(),
)

fun historyState(
    ledger: CashLedger,
    categories: List<Category>,
    filter: HistoryFilter,
    names: Map<Long, String>,
    today: LocalDate,
    display: Currency = Currency.BRL,
    rates: ExchangeRates = ExchangeRates.EMPTY,
    allOwners: List<Owner> = emptyList(),
): HistoryUiState {
    val byId = categories.associateBy { it.id }
    val ownerById = allOwners.associateBy { it.id }
    val converter = Converter(rates)
    // An owner deleted while selected leaves nothing to narrow to: back to everyone.
    val f = filter.owner.let { o -> if (o is OwnerFilter.Of && o.ownerId !in ownerById) filter.copy(owner = null) else filter }
    // The owner's name is searchable too, so typing a company's name finds its entries.
    val entries = History.filter(ledger.occurrences, ledger.adjustments, f) { o ->
        listOfNotNull(o.name, names[o.categoryId] ?: byId[o.categoryId]?.name, o.description, o.note, o.ownerId?.let { ownerById[it]?.name }).joinToString(" ")
    }
    val used = ledger.occurrences.filter { YearMonth.from(History.dateOf(it)) == f.month }.mapNotNullTo(mutableSetOf()) { it.ownerId }
    val tags = if (f.owner == null) ownerById else emptyMap()
    return HistoryUiState(
        loading = false,
        filter = f,
        items = entries.map {
            when (it) {
                is HistoryEntry.Transaction -> HistoryItem.Transaction(OccurrenceRow.of(it.occurrence, byId, today, display, converter, tags))
                is HistoryEntry.Adjustment -> HistoryItem.Adjustment(it)
            }
        },
        categories = categories,
        // An opening balance alone is no history yet: it is the starting point, not a line.
        hasAnyData = ledger.occurrences.isNotEmpty() || ledger.adjustments.any { it.kind == AdjustmentKind.ADJUSTMENT },
        today = today,
        owners = ownersToOffer(allOwners, used, f.owner),
    )
}

@HiltViewModel
class HistoryViewModel @Inject constructor(
    cash: CashRepository,
    categories: CategoryRepository,
    rates: ExchangeRateRepository,
    settings: SettingsRepository,
    owners: OwnerRepository,
    private val time: TimeSource,
) : ViewModel() {

    /** Opens on the current month, like Cash Flow. */
    private val filter = MutableStateFlow(HistoryFilter(YearMonth.from(time.today())))

    /** Localized category names (the screen resolves predefined ones), so search matches what the user sees. */
    private val names = MutableStateFlow<Map<Long, String>>(emptyMap())

    /** The display currency and the rates rows convert with (combine takes at most five flows). */
    private val conversion = combine(settings.settings, rates.rates) { s, r -> s.displayCurrency to r }

    /** Categories and owners, the names rows, search and filters use. */
    private val lists = combine(categories.observeAll(), owners.observeAll()) { c, o -> c to o }

    val state: StateFlow<HistoryUiState> = combine(cash.ledger, lists, filter, names, conversion) { ledger, (cats, own), f, n, (display, r) ->
        historyState(ledger, cats, f, n, time.today(), display, r, own)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun setCategoryNames(value: Map<Long, String>) {
        names.value = value
    }

    fun update(transform: (HistoryFilter) -> HistoryFilter) = filter.update(transform)
}
