package io.github.luannamorim.myfinance.ui.common

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import io.github.luannamorim.myfinance.domain.cash.CashCalculator
import io.github.luannamorim.myfinance.domain.cash.DisplayStatus
import io.github.luannamorim.myfinance.domain.cash.OccurrenceStatus
import io.github.luannamorim.myfinance.domain.fx.Converter
import io.github.luannamorim.myfinance.domain.model.Category
import io.github.luannamorim.myfinance.domain.model.Currency
import io.github.luannamorim.myfinance.domain.model.EntryKind
import io.github.luannamorim.myfinance.domain.model.Money
import io.github.luannamorim.myfinance.domain.model.Occurrence
import io.github.luannamorim.myfinance.domain.model.OccurrenceState
import io.github.luannamorim.myfinance.domain.model.Owner
import io.github.luannamorim.myfinance.ui.components.AdaptiveRow
import io.github.luannamorim.myfinance.ui.components.AmountDisplay
import io.github.luannamorim.myfinance.ui.components.FinanceCard
import io.github.luannamorim.myfinance.ui.feature.settings.CategoryBadge
import io.github.luannamorim.myfinance.ui.theme.FinanceTheme
import io.github.luannamorim.myfinance.ui.theme.Spacing
import java.time.LocalDate

/**
 * A transaction line for lists: actual values once confirmed, expected values before. [amount] is in the
 * display currency when there is a rate, at the same date the totals use ([CashCalculator.rateDate]);
 * [original] is then the amount as entered. [owner] names the company or project it belongs to, shown under
 * the amount (null when personal, or when the list is already narrowed to one owner).
 */
data class OccurrenceRow(
    val id: Long,
    val name: String,
    val category: Category?,
    val kind: EntryKind,
    val amount: Money,
    val date: LocalDate,
    val status: DisplayStatus,
    val occurrence: Occurrence,
    val original: Money? = null,
    val owner: String? = null,
) {
    companion object {
        fun of(
            o: Occurrence,
            categories: Map<Long, Category>,
            today: LocalDate,
            display: Currency,
            converter: Converter,
            owners: Map<Long, Owner> = emptyMap(),
        ): OccurrenceRow {
            val confirmed = o.state == OccurrenceState.CONFIRMED
            val entered = if (confirmed) o.actual ?: o.expected else o.expected
            val date = if (confirmed) o.actualDate ?: o.dueDate else o.dueDate
            val converted = if (entered.currency == display) null else converter.convert(entered, display, CashCalculator.rateDate(o))
            return OccurrenceRow(
                id = o.id,
                name = o.name,
                category = categories[o.categoryId],
                kind = o.kind,
                amount = converted ?: entered,
                original = entered.takeIf { converted != null },
                date = date,
                status = OccurrenceStatus.of(o, today),
                occurrence = o,
                owner = o.ownerId?.let { owners[it]?.name },
            )
        }
    }
}

/**
 * Neutral amount with a sign (what it does to cash: − out, + in); the status chip carries the colour
 * (docs/BRAND.md, money colour rule). Transfers show the transfer icon instead of a category. [action], such as
 * [ConfirmButton], sits at the end of the line, beside the amount, so the card keeps the height of the others.
 */
@Composable
fun OccurrenceRowItem(row: OccurrenceRow, onClick: () -> Unit, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val c = FinanceTheme.colors
    val formats = LocalFormats.current
    FinanceCard(onClick = onClick, modifier = modifier.fillMaxWidth(), contentPadding = Spacing.m) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(if (row.kind.isTransfer) TransferIcon else CategoryIcons.of(row.category?.icon ?: "category"), dimmed = row.status == DisplayStatus.CANCELLED)
            Spacer(Modifier.width(Spacing.m))
            AdaptiveRow(
                main = {
                    Column {
                        Text(row.name, style = FinanceTheme.type.bodyStrong, color = if (row.status == DisplayStatus.CANCELLED) c.textTertiary else c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                            Text(formats.dates.dayMonth(row.date) + " · ", style = FinanceTheme.type.caption, color = c.textSecondary)
                            Text(row.status.label(), style = FinanceTheme.type.caption, color = row.status.color())
                        }
                    }
                },
                trailing = {
                    Column(horizontalAlignment = Alignment.End) {
                        AmountDisplay(if (row.kind.cashInflow) row.amount else -row.amount, signed = row.kind.cashInflow)
                        row.original?.let { Text(formats.money.format(it), style = FinanceTheme.type.caption.copy(fontFeatureSettings = "tnum"), color = c.textSecondary) }
                        row.owner?.let { OwnerTag(it) }
                    }
                },
                modifier = Modifier.weight(1f),
            )
            action?.invoke()
        }
    }
}

/**
 * A round ✓ that confirms the line's payment or receipt, in neutral greys (green stays for money in and the
 * status): a 48 dp target around a 32 dp ring, pulled into the card's end padding so the ring lines up with the
 * other cards' amounts.
 */
@Composable
fun ConfirmButton(label: String, onClick: () -> Unit) {
    val c = FinanceTheme.colors
    IconButton(onClick = onClick, modifier = Modifier.offset(x = Spacing.s)) {
        Box(Modifier.size(32.dp).border(1.5.dp, c.outlineStrong, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Check, contentDescription = label, tint = c.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}
