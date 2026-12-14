package io.github.luannamorim.myfinance.ui.feature.portfolio

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luannamorim.myfinance.R
import io.github.luannamorim.myfinance.data.prefs.RateError
import io.github.luannamorim.myfinance.domain.fx.Total
import io.github.luannamorim.myfinance.domain.model.AssetGroup
import io.github.luannamorim.myfinance.domain.portfolio.DayChange
import io.github.luannamorim.myfinance.ui.common.AssetIcon
import io.github.luannamorim.myfinance.ui.common.LocalFormats
import io.github.luannamorim.myfinance.ui.common.displayName
import io.github.luannamorim.myfinance.ui.components.AdaptiveRow
import io.github.luannamorim.myfinance.ui.components.AmountDisplay
import io.github.luannamorim.myfinance.ui.components.AmountTone
import io.github.luannamorim.myfinance.ui.components.DonutChart
import io.github.luannamorim.myfinance.ui.components.DonutSlice
import io.github.luannamorim.myfinance.ui.components.EmptyState
import io.github.luannamorim.myfinance.ui.components.FinanceCard
import io.github.luannamorim.myfinance.ui.components.FinanceChip
import io.github.luannamorim.myfinance.ui.components.IncompleteNote
import io.github.luannamorim.myfinance.ui.components.LegendDot
import io.github.luannamorim.myfinance.ui.components.NavRow
import io.github.luannamorim.myfinance.ui.components.PrimaryButton
import io.github.luannamorim.myfinance.ui.components.SectionHeader
import io.github.luannamorim.myfinance.ui.components.TabScreen
import io.github.luannamorim.myfinance.ui.components.TextAction
import io.github.luannamorim.myfinance.ui.feature.settings.CategoryBadge
import io.github.luannamorim.myfinance.ui.feature.settings.messageRes
import io.github.luannamorim.myfinance.ui.theme.FinanceTheme
import io.github.luannamorim.myfinance.ui.theme.Spacing
import java.math.BigDecimal

data class PortfolioActions(
    val onGroup: (AssetGroup?) -> Unit = {},
    val onSelect: (Long?) -> Unit = {},
    val onAdd: () -> Unit = {},
    val onOpen: (Long) -> Unit = {},
    val onCharts: () -> Unit = {},
    val onOpenCash: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onHideZero: (Boolean) -> Unit = {},
)

@Composable
fun PortfolioScreen(actions: PortfolioActions, viewModel: PortfolioViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val result by viewModel.refreshResult.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(result) {
        val r = result ?: return@LaunchedEffect
        viewModel.refreshShown()
        snackbar.currentSnackbarData?.dismiss()
        snackbar.showSnackbar(resources.getString(r.messageRes()))
    }
    val c = FinanceTheme.colors
    Box {
        PortfolioContent(state, actions.copy(onGroup = viewModel::setGroup, onSelect = viewModel::select, onRefresh = viewModel::refresh, onHideZero = viewModel::setHideZero))
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(Spacing.m)) {
            Snackbar(it, containerColor = c.surfaceRaised, contentColor = c.textPrimary)
        }
    }
}

private fun PortfolioRefresh.messageRes(): Int = when (this) {
    PortfolioRefresh.Updated -> R.string.currency_updated
    PortfolioRefresh.UpToDate -> R.string.currency_up_to_date
    is PortfolioRefresh.RatesFailed -> if (reason == RateError.NETWORK) R.string.currency_error_network else R.string.currency_error_format
    is PortfolioRefresh.PricesFailed -> reason.messageRes()
}

/** The refresh icon; it turns while an update runs and can't be tapped again until it ends. */
@Composable
private fun RefreshButton(refreshing: Boolean, onClick: () -> Unit) {
    val c = FinanceTheme.colors
    val angle = if (refreshing) {
        rememberInfiniteTransition(label = "refresh").animateFloat(
            0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "angle",
        ).value
    } else {
        0f
    }
    IconButton(onClick = onClick, enabled = !refreshing) {
        Icon(Icons.Rounded.Refresh, stringResource(R.string.portfolio_refresh), tint = c.textPrimary, modifier = Modifier.rotate(angle))
    }
}

@Composable
fun PortfolioContent(state: PortfolioUiState, actions: PortfolioActions, modifier: Modifier = Modifier) {
    val c = FinanceTheme.colors
    val formats = LocalFormats.current
    TabScreen(
        title = stringResource(R.string.nav_portfolio),
        modifier = modifier,
        actions = {
            if (!state.loading && !state.empty) RefreshButton(state.refreshing, actions.onRefresh)
            IconButton(onClick = actions.onAdd) { Icon(Icons.Rounded.Add, stringResource(R.string.portfolio_add), tint = c.textPrimary) }
        },
    ) {
        if (state.loading) return@TabScreen
        if (state.empty) {
            EmptyState(
                stringResource(R.string.portfolio_empty_title),
                stringResource(R.string.portfolio_empty_message),
                action = { PrimaryButton(stringResource(R.string.portfolio_add), onClick = actions.onAdd) },
            )
            return@TabScreen
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            FinanceChip(stringResource(R.string.portfolio_all), selected = state.group == null, onClick = { actions.onGroup(null) })
            FinanceChip(stringResource(R.string.group_investment), selected = state.group == AssetGroup.INVESTMENT, onClick = { actions.onGroup(AssetGroup.INVESTMENT) })
            FinanceChip(stringResource(R.string.group_personal), selected = state.group == AssetGroup.PERSONAL, onClick = { actions.onGroup(AssetGroup.PERSONAL) })
        }
        val totals = state.totals
        // With cash in "All", the asset slices share what cash leaves.
        val cashShare = state.cashShare
        val scale = cashShare?.let { BigDecimal.ONE - it } ?: BigDecimal.ONE
        val cashLabel = stringResource(R.string.portfolio_cash)
        val donut = listOfNotNull(cashShare?.let { DonutSlice(CASH_SLICE, it.toFloat(), c.textTertiary, cashLabel) }) +
            state.slices.mapIndexed { i, (slice, category) ->
                DonutSlice(slice.categoryId, (slice.share * scale).toFloat(), c.chart[i % c.chart.size], category?.displayName().orEmpty())
            }
        val centerTotal = totals?.value?.let { value -> if (cashShare != null && state.cash != null) value + state.cash else value }
        FinanceCard(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                DonutChart(
                    slices = donut,
                    selected = state.selectedCategory,
                    // Cash isn't a category: its slice can't be selected.
                    onSelect = { key -> if (key != CASH_SLICE) actions.onSelect(key) },
                    centerTitle = stringResource(if (cashShare != null) R.string.portfolio_total_with_cash else R.string.portfolio_total),
                    centerValue = centerTotal?.let { (if (it.incomplete) "≈ " else "") + formats.money.format(it.money) }.orEmpty(),
                )
            }
            Spacer(Modifier.height(Spacing.l))
            if (cashShare != null && state.cash != null) {
                AdaptiveRow(
                    main = { LegendDot(c.textTertiary, cashLabel) },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(formats.money.formatPercent(cashShare), style = FinanceTheme.type.numeric, color = c.textSecondary, maxLines = 1)
                            Spacer(Modifier.width(Spacing.m))
                            AmountDisplay(state.cash.money, approximate = state.cash.incomplete)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = Spacing.s),
                )
            }
            state.slices.forEachIndexed { i, (slice, category) ->
                val selected = state.selectedCategory == slice.categoryId
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { actions.onSelect(if (selected) null else slice.categoryId) }.padding(vertical = Spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AdaptiveRow(
                        main = { LegendDot(if (selected) c.accent else c.chart[i % c.chart.size], category?.displayName().orEmpty()) },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(formats.money.formatPercent(slice.share * scale), style = FinanceTheme.type.numeric, color = c.textSecondary, maxLines = 1)
                                Spacer(Modifier.width(Spacing.m))
                                AmountDisplay(slice.value, approximate = slice.incomplete)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (state.selectedCategory != null) TextAction(stringResource(R.string.portfolio_show_all), onClick = { actions.onSelect(null) })
        }
        totals?.let { t ->
            FinanceCard(Modifier.fillMaxWidth()) {
                TotalRow(stringResource(R.string.portfolio_value), t.value)
                TotalRow(stringResource(R.string.portfolio_invested), t.invested)
                TotalRow(stringResource(R.string.portfolio_gain), t.gain, AmountTone.AUTO)
                t.simpleReturn?.let { r ->
                    AdaptiveRow(
                        main = { Text(stringResource(R.string.portfolio_return), style = FinanceTheme.type.body, color = c.textSecondary) },
                        trailing = { Text(formats.money.formatPercent(r, signed = true), style = FinanceTheme.type.numeric, color = if (r.signum() < 0) c.negative else c.positive) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (!t.realizedClosed.money.isZero) TotalRow(stringResource(R.string.portfolio_realized), t.realizedClosed, AmountTone.AUTO)
                t.lastValuationDate?.let {
                    Text(stringResource(R.string.portfolio_last_valuation, formats.dates.date(it)), style = FinanceTheme.type.caption, color = c.textTertiary, modifier = Modifier.padding(top = Spacing.s))
                }
                if (t.value.incomplete || t.gain.incomplete) IncompleteNote(Modifier.padding(top = Spacing.s))
            }
        }
        state.cash?.takeIf { state.selectedCategory == null }?.let { cash ->
            SectionHeader(cashLabel, Modifier.padding(top = Spacing.s))
            CashCard(cash, actions.onOpenCash)
        }
        state.assets.groupBy { it.category }.forEach { (category, rows) ->
            SectionHeader(category?.displayName().orEmpty(), Modifier.padding(top = Spacing.s))
            rows.forEach { AssetCard(it, actions.onOpen) }
        }
        if (state.closed.isNotEmpty() && state.selectedCategory == null) {
            SectionHeader(stringResource(R.string.portfolio_closed), Modifier.padding(top = Spacing.s))
            state.closed.forEach { AssetCard(it, actions.onOpen) }
        }
        if (state.zeroCount > 0) {
            TextAction(
                pluralStringResource(if (state.hideZero) R.plurals.portfolio_show_zero else R.plurals.portfolio_hide_zero, state.zeroCount, state.zeroCount),
                onClick = { actions.onHideZero(!state.hideZero) },
                color = c.textSecondary,
                icon = if (state.hideZero) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
            )
        }
        NavRow(Icons.AutoMirrored.Rounded.ShowChart, stringResource(R.string.portfolio_charts), stringResource(R.string.portfolio_charts_hint), actions.onCharts, Modifier.padding(top = Spacing.s))
    }
}

@Composable
private fun TotalRow(label: String, total: Total, tone: AmountTone = AmountTone.NEUTRAL) {
    AdaptiveRow(
        main = { Text(label, style = FinanceTheme.type.body, color = FinanceTheme.colors.textSecondary) },
        trailing = { AmountDisplay(total.money, tone = tone, signed = tone == AmountTone.AUTO, approximate = total.incomplete) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AssetCard(row: AssetRow, onOpen: (Long) -> Unit) {
    val c = FinanceTheme.colors
    val formats = LocalFormats.current
    val s = row.snapshot
    FinanceCard(onClick = { onOpen(s.asset.id) }, modifier = Modifier.fillMaxWidth(), contentPadding = Spacing.m) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AssetIcon(row.logo, row.category?.icon, dimmed = s.closed)
            Spacer(Modifier.width(Spacing.m))
            AdaptiveRow(
                main = {
                    Column {
                        AssetName(s.asset.name, row.day, closed = s.closed)
                        // In another currency: the gain in the display currency, exchange included, so the lines add up to the total.
                        val converted = row.converted
                        val gain = converted?.gain?.money ?: s.gain
                        val simpleReturn = if (converted != null) converted.simpleReturn else s.simpleReturn
                        FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                            AmountDisplay(
                                gain,
                                style = FinanceTheme.type.caption.copy(fontFeatureSettings = "tnum"),
                                signed = true,
                                tone = AmountTone.AUTO,
                                approximate = converted?.gain?.incomplete == true,
                            )
                            simpleReturn?.let { Text(" · " + formats.money.formatPercent(it, signed = true), style = FinanceTheme.type.caption, color = c.textSecondary, maxLines = 1) }
                        }
                    }
                },
                trailing = {
                    Column(horizontalAlignment = Alignment.End) {
                        AmountDisplay(s.value)
                        row.displayValue?.let { AmountDisplay(it.money, style = FinanceTheme.type.caption.copy(fontFeatureSettings = "tnum"), approximate = true) }
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * The asset's name followed by its last trading day's move in a soft pill (+2,11%, green or red), which flows with the
 * name's last word when the name wraps. A manual asset shows only its name.
 */
@Composable
private fun AssetName(name: String, day: DayChange?, closed: Boolean) {
    val c = FinanceTheme.colors
    val style = FinanceTheme.type.bodyStrong
    val color = if (closed) c.textTertiary else c.textPrimary
    if (day == null) {
        Text(name, style = style, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis)
        return
    }
    val percent = LocalFormats.current.money.formatPercent(day.ratio, signed = true)
    val up = !day.amount.isNegative
    val tone = if (up) c.positive else c.negative
    val fill = if (up) c.accentMuted else c.negative.copy(alpha = if (c.isDark) 0.16f else 0.12f)
    val pillStyle = FinanceTheme.type.caption.copy(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
    // The pill is inline content, so it needs its size up front: the text's, plus the padding.
    val measured = rememberTextMeasurer().measure(percent, pillStyle, maxLines = 1)
    val density = LocalDensity.current
    val placeholder = with(density) {
        Placeholder(
            width = (measured.size.width + (PILL_PADDING_H * 2).roundToPx()).toSp(),
            height = (measured.size.height + (PILL_PADDING_V * 2).roundToPx()).toSp(),
            placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
        )
    }
    val pill = InlineTextContent(placeholder) {
        Box(
            Modifier.fillMaxSize().clip(CircleShape).background(fill).clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) { Text(percent, style = pillStyle, color = tone, maxLines = 1, softWrap = false) }
    }
    Text(
        buildAnnotatedString {
            append(name)
            append(" ")
            appendInlineContent(PILL_ID, percent)
        },
        style = style,
        color = color,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        inlineContent = mapOf(PILL_ID to pill),
    )
}

private const val PILL_ID = "day"
private val PILL_PADDING_H = 7.dp
private val PILL_PADDING_V = 1.dp

/** Key of the cash slice in the donut (categories have positive ids). */
private const val CASH_SLICE = -1L

/** Cash from Cash Flow, for reference: tapping opens Cash Flow, where it is managed. */
@Composable
private fun CashCard(cash: Total, onOpen: () -> Unit) {
    val c = FinanceTheme.colors
    FinanceCard(onClick = onOpen, modifier = Modifier.fillMaxWidth(), contentPadding = Spacing.m) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(Icons.Rounded.AccountBalanceWallet)
            Spacer(Modifier.width(Spacing.m))
            AdaptiveRow(
                main = {
                    Column {
                        Text(stringResource(R.string.portfolio_cash_available), style = FinanceTheme.type.bodyStrong, color = c.textPrimary)
                        Text(stringResource(R.string.portfolio_cash_hint), style = FinanceTheme.type.caption, color = c.textSecondary)
                    }
                },
                trailing = { AmountDisplay(cash.money, tone = if (cash.money.isNegative) AmountTone.NEGATIVE else AmountTone.NEUTRAL, approximate = cash.incomplete) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
