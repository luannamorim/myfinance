package io.github.luannamorim.myfinance.ui.feature.cashflow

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
import io.github.luannamorim.myfinance.domain.cash.CashCalculator
import io.github.luannamorim.myfinance.domain.cash.CashLedger
import io.github.luannamorim.myfinance.domain.cash.MonthSummary
import io.github.luannamorim.myfinance.domain.cash.OwnerFilter
import io.github.luannamorim.myfinance.domain.cash.ownedBy
import io.github.luannamorim.myfinance.domain.fx.Converter
import io.github.luannamorim.myfinance.domain.fx.ExchangeRates
import io.github.luannamorim.myfinance.domain.fx.Total
import io.github.luannamorim.myfinance.domain.model.Category
import io.github.luannamorim.myfinance.domain.model.Currency
import io.github.luannamorim.myfinance.domain.model.EntryKind
import io.github.luannamorim.myfinance.domain.model.OccurrenceState
import io.github.luannamorim.myfinance.domain.model.Owner
import io.github.luannamorim.myfinance.ui.common.OccurrenceRow
import io.github.luannamorim.myfinance.ui.common.ownersToOffer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class CashFlowUiState(
    val loading: Boolean = true,
    val month: YearMonth = YearMonth.now(),
    val today: LocalDate = LocalDate.now(),
    val display: Currency = Currency.BRL,
    val summary: MonthSummary? = null,
    /** The month's P&L as expected: expected income − expected expenses (transfers don't count). */
    val result: Total? = null,
    /** The P&L so far: income received − expenses paid; the figure the card shows, green or red. */
    val resultSoFar: Total? = null,
    /** Cash today (current month) or at the end of a past month. */
    val balance: Total? = null,
    val balanceIsToday: Boolean = true,
    /** Projected balance at the end of [month] (actual balance for past months). */
    val projectedEnd: Total? = null,
    val overdue: List<OccurrenceRow> = emptyList(),
    val pendingBills: List<OccurrenceRow> = emptyList(),
    val upcomingIncome: List<OccurrenceRow> = emptyList(),
    /** Pending transfers between cash and assets due in the month (from today on). */
    val pendingTransfers: List<OccurrenceRow> = emptyList(),
    /** What happened in the month (confirmed, by when it was paid or received), newest first. */
    val done: List<OccurrenceRow> = emptyList(),
    val nextMonth: MonthSummary? = null,
    val nextMonthProjected: Total? = null,
    val empty: Boolean = true,
    /** The owners the filter offers (empty: no filter row). */
    val owners: List<Owner> = emptyList(),
    /** What the month is narrowed to; null is everything (and the only view with balances). */
    val ownerFilter: OwnerFilter? = null,
    /** The month per owner, personal first; only for the whole view. */
    val byOwner: List<OwnerMonth> = emptyList(),
)

/** One owner's month: what came in, what went out and the difference so far. [owner] null is personal. */
data class OwnerMonth(val owner: Owner?, val filter: OwnerFilter, val received: Total, val paid: Total) {
    val result: Total get() = received - paid
}

/** Builds the Cash Flow state from the ledger. All figures come from CashCalculator. */
fun cashFlowState(
    ledger: CashLedger,
    categories: List<Category>,
    rates: ExchangeRates,
    display: Currency,
    month: YearMonth,
    today: LocalDate,
    allOwners: List<Owner> = emptyList(),
    requested: OwnerFilter? = null,
): CashFlowUiState {
    val converter = Converter(rates)
    // An owner deleted while selected leaves nothing to narrow to: back to everything.
    val filter = requested?.takeIf { it !is OwnerFilter.Of || allOwners.any { o -> o.id == it.ownerId } }
    val owners = ownersToOffer(allOwners, ledger.occurrences.filter { CashCalculator.monthOf(it) == month }.mapNotNullTo(mutableSetOf()) { it.ownerId }, filter)
    val ownerById = allOwners.associateBy { it.id }
    // Balances come from the whole ledger (cash is one); the month's figures and lists from the owner's part.
    val scoped = ledger.ownedBy(filter)
    val byId = categories.associateBy { it.id }
    val current = YearMonth.from(today)
    val past = month.isBefore(current)
    val balance = if (past) {
        CashCalculator.consolidate(CashCalculator.available(ledger, month.atEndOfMonth()), display, converter, month.atEndOfMonth())
    } else {
        CashCalculator.consolidate(CashCalculator.available(ledger, today), display, converter)
    }
    val projectedEnd = if (past) balance else CashCalculator.consolidate(CashCalculator.projected(ledger, today, month.atEndOfMonth()), display, converter)
    val next = month.plusMonths(1)
    val pendingInMonth = scoped.occurrences.filter {
        it.state == OccurrenceState.PENDING && YearMonth.from(it.dueDate) == month && !it.dueDate.isBefore(today)
    }
    // Rows name their owner only in the whole view: narrowed to one, it goes without saying.
    val tags = if (filter == null) ownerById else emptyMap()
    fun rows(list: List<io.github.luannamorim.myfinance.domain.model.Occurrence>) = list.sortedBy { it.dueDate }.map { OccurrenceRow.of(it, byId, today, display, converter, tags) }
    val summary = CashCalculator.monthSummary(scoped, month, today, display, converter)
    val byOwner = if (filter != null || owners.isEmpty()) {
        emptyList()
    } else {
        (listOf<Owner?>(null) + owners).map { owner ->
            val f = owner?.let { OwnerFilter.Of(it.id) } ?: OwnerFilter.Personal
            val s = CashCalculator.monthSummary(ledger.ownedBy(f), month, today, display, converter)
            OwnerMonth(owner, f, s.receivedIncome, s.paidExpenses)
        }
    }
    return CashFlowUiState(
        loading = false,
        month = month,
        today = today,
        display = display,
        summary = summary,
        result = summary.expectedIncome - summary.expectedExpenses,
        resultSoFar = summary.receivedIncome - summary.paidExpenses,
        balance = balance,
        balanceIsToday = !past,
        projectedEnd = projectedEnd,
        overdue = if (month == current) rows(scoped.occurrences.filter { it.state == OccurrenceState.PENDING && it.dueDate.isBefore(today) }) else emptyList(),
        pendingBills = rows(pendingInMonth.filter { it.kind == EntryKind.EXPENSE }),
        upcomingIncome = rows(pendingInMonth.filter { it.kind == EntryKind.INCOME }),
        pendingTransfers = rows(pendingInMonth.filter { it.kind.isTransfer }),
        done = scoped.occurrences
            .filter { it.state == OccurrenceState.CONFIRMED && CashCalculator.monthOf(it) == month }
            .sortedWith(compareByDescending<io.github.luannamorim.myfinance.domain.model.Occurrence> { it.actualDate }.thenByDescending { it.id })
            .map { OccurrenceRow.of(it, byId, today, display, converter, tags) },
        nextMonth = CashCalculator.monthSummary(scoped, next, today, display, converter),
        nextMonthProjected = CashCalculator.consolidate(CashCalculator.projected(ledger, today, next.atEndOfMonth()), display, converter),
        empty = ledger.occurrences.isEmpty() && ledger.adjustments.isEmpty(),
        owners = owners,
        ownerFilter = filter,
        byOwner = byOwner,
    )
}

@HiltViewModel
class CashFlowViewModel @Inject constructor(
    cash: CashRepository,
    categories: CategoryRepository,
    rates: ExchangeRateRepository,
    settings: SettingsRepository,
    owners: OwnerRepository,
    private val time: TimeSource,
) : ViewModel() {

    private val month = MutableStateFlow(YearMonth.from(time.today()))
    private val ownerFilter = MutableStateFlow<OwnerFilter?>(null)

    /** The month and the owner it is narrowed to (combine takes at most five flows). */
    private val view = combine(month, ownerFilter) { m, f -> m to f }

    /** Categories and owners, the names rows and filters show. */
    private val names = combine(categories.observeAll(), owners.observeAll()) { c, o -> c to o }

    val state: StateFlow<CashFlowUiState> = combine(cash.ledger, names, rates.rates, settings.settings, view) { ledger, (cats, own), r, s, (m, f) ->
        cashFlowState(ledger, cats, r, s.displayCurrency, m, time.today(), own, f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CashFlowUiState(month = month.value, today = time.today()))

    fun setMonth(value: YearMonth) {
        month.value = value
    }

    fun setOwnerFilter(value: OwnerFilter?) {
        ownerFilter.value = value
    }
}
