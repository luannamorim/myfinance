package io.github.luannamorim.myfinance.ui.feature.cashflow

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import io.github.luannamorim.myfinance.domain.cash.OwnerFilter
import io.github.luannamorim.myfinance.ui.common.OwnerFilterRow
import io.github.luannamorim.myfinance.ui.theme.FinanceShapes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luannamorim.myfinance.R
import io.github.luannamorim.myfinance.domain.fx.Total
import io.github.luannamorim.myfinance.ui.common.IconLabel
import io.github.luannamorim.myfinance.ui.common.LocalFormats
import io.github.luannamorim.myfinance.ui.common.OccurrenceRow
import io.github.luannamorim.myfinance.ui.common.OccurrenceRowItem
import io.github.luannamorim.myfinance.ui.common.SummaryIcons
import io.github.luannamorim.myfinance.ui.common.TotalTiles
import io.github.luannamorim.myfinance.ui.components.AdaptiveRow
import io.github.luannamorim.myfinance.ui.components.AmountDisplay
import io.github.luannamorim.myfinance.ui.components.AmountTone
import io.github.luannamorim.myfinance.ui.components.EmptyState
import io.github.luannamorim.myfinance.ui.components.FinanceCard
import io.github.luannamorim.myfinance.ui.components.IncompleteNote
import io.github.luannamorim.myfinance.ui.components.MonthSwitcher
import io.github.luannamorim.myfinance.ui.components.NavRow
import io.github.luannamorim.myfinance.ui.components.PrimaryButton
import io.github.luannamorim.myfinance.ui.components.SectionHeader
import io.github.luannamorim.myfinance.ui.components.TabScreen
import io.github.luannamorim.myfinance.ui.theme.FinanceTheme
import io.github.luannamorim.myfinance.ui.theme.Spacing
import java.time.YearMonth

data class CashFlowActions(
    val onMonth: (YearMonth) -> Unit = {},
    val onOwnerFilter: (OwnerFilter?) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onOpen: (Long) -> Unit = {},
    val onRecurring: () -> Unit = {},
    val onCharts: () -> Unit = {},
)

@Composable
fun CashFlowScreen(actions: CashFlowActions, viewModel: CashFlowViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CashFlowContent(state, actions.copy(onMonth = viewModel::setMonth, onOwnerFilter = viewModel::setOwnerFilter))
}

@Composable
fun CashFlowContent(state: CashFlowUiState, actions: CashFlowActions, modifier: Modifier = Modifier) {
    val c = FinanceTheme.colors
    val formats = LocalFormats.current
    TabScreen(
        title = stringResource(R.string.cashflow_title),
        modifier = modifier,
        actions = { IconButton(onClick = actions.onAdd) { Icon(Icons.Rounded.Add, stringResource(R.string.cashflow_add), tint = c.textPrimary) } },
    ) {
        if (state.loading) return@TabScreen
        if (state.empty) {
            EmptyState(
                stringResource(R.string.cashflow_empty_title),
                stringResource(R.string.cashflow_empty_message),
                action = { PrimaryButton(stringResource(R.string.cashflow_add), onClick = actions.onAdd) },
            )
            return@TabScreen
        }
        MonthSwitcher(state.month, actions.onMonth)
        if (state.owners.isNotEmpty()) OwnerFilterRow(state.owners, state.ownerFilter, actions.onOwnerFilter)
        val filter = state.ownerFilter
        if (filter == null) {
            TotalTiles(
                if (state.balanceIsToday) stringResource(R.string.cashflow_available) else stringResource(R.string.cashflow_balance_end, formats.dates.dayMonth(state.month.atEndOfMonth())),
                SummaryIcons.Cash,
                state.balance,
                stringResource(R.string.cashflow_projected, formats.dates.dayMonth(state.month.atEndOfMonth())),
                SummaryIcons.Projected,
                state.projectedEnd,
            )
        } else {
            val name = when (filter) {
                OwnerFilter.Personal -> stringResource(R.string.owner_personal)
                is OwnerFilter.Of -> state.owners.firstOrNull { it.id == filter.ownerId }?.name.orEmpty()
            }
            Text(stringResource(R.string.cashflow_owner_note, name), style = FinanceTheme.type.caption, color = c.textSecondary)
        }
        state.summary?.let { s ->
            ProgressCard(stringResource(R.string.cashflow_income), SummaryIcons.Income, s.receivedIncome, s.expectedIncome, stringResource(R.string.cashflow_received_of, formats.money.format(s.expectedIncome.money)), c.positive)
            ProgressCard(stringResource(R.string.cashflow_expenses), SummaryIcons.Expenses, s.paidExpenses, s.expectedExpenses, stringResource(R.string.cashflow_paid_of, formats.money.format(s.expectedExpenses.money)), c.negative)
            val result = state.result
            val soFar = state.resultSoFar
            if (result != null && soFar != null) ResultCard(result, soFar)
            if (!s.transfersOut.money.isZero || !s.transfersIn.money.isZero) TransfersCard(s.transfersOut, s.transfersIn)
            if (s.overdueEarlierCount > 0 && state.month != YearMonth.from(state.today)) {
                Text(
                    pluralStringResource(R.plurals.cashflow_overdue_earlier, s.overdueEarlierCount, s.overdueEarlierCount, formats.money.format(s.overdueEarlier.money)),
                    style = FinanceTheme.type.caption,
                    color = c.danger,
                )
            }
        }
        if (state.byOwner.isNotEmpty()) ByOwnerCard(state.byOwner, actions.onOwnerFilter)
        // Income to receive first (user request), then what is owed.
        Section(stringResource(R.string.cashflow_upcoming_income), state.upcomingIncome, actions.onOpen)
        Section(stringResource(R.string.cashflow_overdue), state.overdue, actions.onOpen)
        Section(stringResource(R.string.cashflow_pending_bills), state.pendingBills, actions.onOpen)
        Section(stringResource(R.string.cashflow_pending_transfers), state.pendingTransfers, actions.onOpen)
        if (state.overdue.isEmpty() && state.pendingBills.isEmpty() && state.upcomingIncome.isEmpty() && state.pendingTransfers.isEmpty()) {
            Text(stringResource(R.string.cashflow_nothing_pending), style = FinanceTheme.type.body, color = c.textSecondary)
        }
        // Then what already happened, so the month reads whole (narrowed with the rest).
        Section(stringResource(R.string.cashflow_done), state.done, actions.onOpen)
        state.nextMonth?.let { next ->
            SectionHeader(stringResource(R.string.cashflow_next_month), Modifier.padding(top = Spacing.s))
            FinanceCard(Modifier.fillMaxWidth()) {
                SummaryLine(stringResource(R.string.cashflow_income), next.expectedIncome, AmountTone.NEUTRAL, SummaryIcons.Income)
                SummaryLine(stringResource(R.string.cashflow_expenses), Total(-next.expectedExpenses.money, next.expectedExpenses.incomplete), AmountTone.NEUTRAL, SummaryIcons.Expenses)
                if (!next.transfersOut.money.isZero) SummaryLine(stringResource(R.string.transfer_to_asset), Total(-next.transfersOut.money, next.transfersOut.incomplete), AmountTone.NEUTRAL)
                if (!next.transfersIn.money.isZero) SummaryLine(stringResource(R.string.transfer_from_asset), next.transfersIn, AmountTone.NEUTRAL)
                Spacer(Modifier.height(Spacing.s))
                state.nextMonthProjected?.takeIf { state.ownerFilter == null }?.let {
                    SummaryLine(stringResource(R.string.cashflow_projected, formats.dates.dayMonth(state.month.plusMonths(1).atEndOfMonth())), it, AmountTone.AUTO, SummaryIcons.Projected)
                }
            }
        }
        NavRow(Icons.Rounded.Repeat, stringResource(R.string.recurring_title), stringResource(R.string.recurring_hint), actions.onRecurring, Modifier.padding(top = Spacing.s))
        NavRow(Icons.AutoMirrored.Rounded.ShowChart, stringResource(R.string.cashflow_charts), stringResource(R.string.cashflow_charts_hint), actions.onCharts)
    }
}

/**
 * The month's P&L (income − expenses, not the cash balance): received − paid so far, green when it's left over and
 * red when it's short, with what the month expects underneath.
 */
@Composable
private fun ResultCard(result: Total, soFar: Total) {
    val c = FinanceTheme.colors
    val formats = LocalFormats.current
    FinanceCard(Modifier.fillMaxWidth()) {
        AdaptiveRow(
            main = { IconLabel(SummaryIcons.Result, 18.dp) { Text(stringResource(R.string.cashflow_result), style = FinanceTheme.type.bodyStrong, color = c.textPrimary) } },
            trailing = { AmountDisplay(soFar.money, signed = true, tone = AmountTone.AUTO, approximate = soFar.incomplete) },
            modifier = Modifier.fillMaxWidth(),
        )
        val expected = (if (result.incomplete) "≈ " else "") + formats.money.format(result.money, signed = true)
        Text(stringResource(R.string.cashflow_result_of, expected), style = FinanceTheme.type.caption, color = c.textSecondary)
    }
}

/**
 * The month per owner, personal first: received − paid so far, green or red, with both underneath. Tapping one
 * narrows the screen to it.
 */
@Composable
private fun ByOwnerCard(rows: List<OwnerMonth>, onSelect: (OwnerFilter?) -> Unit) {
    val c = FinanceTheme.colors
    val formats = LocalFormats.current
    SectionHeader(stringResource(R.string.cashflow_by_owner), Modifier.padding(top = Spacing.s))
    FinanceCard(Modifier.fillMaxWidth(), contentPadding = Spacing.xs) {
        rows.forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(color = c.outline, modifier = Modifier.padding(horizontal = Spacing.m))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(FinanceShapes.medium)
                    .clickable(role = Role.Button) { onSelect(row.filter) }
                    .padding(horizontal = Spacing.m, vertical = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(row.owner?.name ?: stringResource(R.string.owner_personal), style = FinanceTheme.type.bodyStrong, color = c.textPrimary)
                    Text(
                        stringResource(R.string.cashflow_owner_line, formats.money.format(row.received.money), formats.money.format(row.paid.money)),
                        style = FinanceTheme.type.caption,
                        color = c.textSecondary,
                    )
                }
                Spacer(Modifier.width(Spacing.s))
                AmountDisplay(row.result.money, signed = true, tone = AmountTone.AUTO, approximate = row.result.incomplete)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = c.textTertiary, modifier = Modifier.padding(start = Spacing.xs))
            }
        }
    }
}

/**
 * Money moved between cash and the portfolio, neither income nor expense: the net for cash on the title line
 * ("−" when it went to investments), and where it went underneath.
 */
@Composable
private fun TransfersCard(toAssets: Total, fromAssets: Total) {
    val c = FinanceTheme.colors
    val formats = LocalFormats.current
    val net = fromAssets - toAssets
    val caption = when {
        fromAssets.money.isZero -> stringResource(R.string.cashflow_transfers_to)
        toAssets.money.isZero -> stringResource(R.string.cashflow_transfers_from)
        else -> stringResource(R.string.cashflow_transfers_both, formats.money.format(toAssets.money), formats.money.format(fromAssets.money))
    }
    FinanceCard(Modifier.fillMaxWidth()) {
        AdaptiveRow(
            main = { IconLabel(SummaryIcons.Transfers, 18.dp) { Text(stringResource(R.string.cashflow_transfers), style = FinanceTheme.type.bodyStrong, color = c.textPrimary) } },
            trailing = { AmountDisplay(net.money, signed = true, approximate = net.incomplete) },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(caption, style = FinanceTheme.type.caption, color = c.textSecondary)
    }
}

@Composable
private fun ProgressCard(title: String, icon: ImageVector, done: Total, expected: Total, caption: String, color: Color) {
    val c = FinanceTheme.colors
    FinanceCard(Modifier.fillMaxWidth()) {
        AdaptiveRow(
            main = { IconLabel(icon, 18.dp) { Text(title, style = FinanceTheme.type.bodyStrong, color = c.textPrimary) } },
            trailing = { AmountDisplay(done.money, approximate = done.incomplete) },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(caption, style = FinanceTheme.type.caption, color = c.textSecondary)
        Spacer(Modifier.height(Spacing.s))
        val share = if (expected.money.minor > 0) (done.money.minor.toFloat() / expected.money.minor).coerceIn(0f, 1f) else 0f
        Box(Modifier.fillMaxWidth().height(6.dp).background(c.surfaceRaised, CircleShape)) {
            if (share > 0f) Box(Modifier.fillMaxWidth(share).height(6.dp).background(color, CircleShape))
        }
        if (done.incomplete || expected.incomplete) IncompleteNote(Modifier.padding(top = Spacing.s))
    }
}

@Composable
private fun SummaryLine(label: String, total: Total, tone: AmountTone, icon: ImageVector? = null) {
    AdaptiveRow(
        main = {
            val text = @Composable { Text(label, style = FinanceTheme.type.body, color = FinanceTheme.colors.textSecondary) }
            if (icon != null) IconLabel(icon, 18.dp, label = text) else text()
        },
        trailing = { AmountDisplay(total.money, tone = tone, approximate = total.incomplete) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Section(title: String, rows: List<OccurrenceRow>, onOpen: (Long) -> Unit) {
    if (rows.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s), modifier = Modifier.padding(top = Spacing.s)) {
        SectionHeader(title)
        rows.forEach { row -> OccurrenceRowItem(row, onClick = { onOpen(row.id) }) }
    }
}
