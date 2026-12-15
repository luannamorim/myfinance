package io.github.luannamorim.myfinance.ui.common

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.luannamorim.myfinance.R
import io.github.luannamorim.myfinance.domain.cash.OwnerFilter
import io.github.luannamorim.myfinance.domain.model.Owner
import io.github.luannamorim.myfinance.ui.components.FinanceChip
import io.github.luannamorim.myfinance.ui.components.FinanceTextField
import io.github.luannamorim.myfinance.ui.components.TextAction
import io.github.luannamorim.myfinance.ui.theme.FinanceShapes
import io.github.luannamorim.myfinance.ui.theme.FinanceTheme
import io.github.luannamorim.myfinance.ui.theme.Spacing

/**
 * The owners a filter offers: the active ones, the archived ones that still have entries where the screen looks
 * ([used]), and the one already [selected] so it never disappears under the user.
 */
fun ownersToOffer(all: List<Owner>, used: Set<Long>, selected: OwnerFilter?): List<Owner> {
    val selectedId = (selected as? OwnerFilter.Of)?.ownerId
    return all.filter { !it.archived || it.id in used || it.id == selectedId }
}

/** All, Personal and each owner, in one scrolling row; the screen shows it only when there is an owner. */
@Composable
fun OwnerFilterRow(owners: List<Owner>, selected: OwnerFilter?, onSelect: (OwnerFilter?) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        FinanceChip(stringResource(R.string.owner_filter_all), selected = selected == null, onClick = { onSelect(null) })
        FinanceChip(stringResource(R.string.owner_personal), selected = selected == OwnerFilter.Personal, onClick = { onSelect(OwnerFilter.Personal) })
        owners.forEach { owner ->
            val filter = OwnerFilter.Of(owner.id)
            FinanceChip(owner.name, selected = selected == filter, onClick = { onSelect(filter) })
        }
    }
}

/**
 * The owner choice of an income or expense: Personal, each owner, and "New" to create one on the spot. The hint
 * under it, once a company or project is chosen, says that cash stays one.
 */
@Composable
fun OwnerPicker(owners: List<Owner>, selected: Long?, onSelect: (Long?) -> Unit, onNew: () -> Unit) {
    val c = FinanceTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(stringResource(R.string.owner_label), style = FinanceTheme.type.caption, color = c.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            FinanceChip(stringResource(R.string.owner_personal), selected = selected == null, onClick = { onSelect(null) })
            owners.forEach { owner -> FinanceChip(owner.name, selected = owner.id == selected, onClick = { onSelect(owner.id) }) }
            FinanceChip("+ " + stringResource(R.string.owner_new), selected = false, onClick = onNew)
        }
        if (selected != null) Text(stringResource(R.string.owner_editor_hint), style = FinanceTheme.type.caption, color = c.textSecondary)
    }
}

/** Names a new owner (the editor's "New"); [error] flags a blank name. */
@Composable
fun NewOwnerDialog(name: String, error: Boolean, onName: (String) -> Unit, onSave: () -> Unit, onDismiss: () -> Unit) {
    val c = FinanceTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = FinanceShapes.large,
        containerColor = c.surfaceRaised,
        title = { Text(stringResource(R.string.owner_new_title), style = FinanceTheme.type.title, color = c.textPrimary) },
        text = {
            FinanceTextField(
                value = name,
                onValueChange = onName,
                label = stringResource(R.string.owner_name),
                placeholder = stringResource(R.string.owner_name_hint),
                isError = error,
                supportingText = if (error) stringResource(R.string.error_name_required) else null,
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            )
        },
        confirmButton = { TextAction(stringResource(R.string.action_save), onClick = onSave) },
        dismissButton = { TextAction(stringResource(R.string.action_cancel), onClick = onDismiss, color = c.textSecondary) },
    )
}

/** The owner of a company or project entry, under its amount; personal entries carry none. */
@Composable
fun OwnerTag(name: String, modifier: Modifier = Modifier) {
    val c = FinanceTheme.colors
    Text(
        name,
        style = FinanceTheme.type.caption,
        color = c.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .padding(top = 2.dp)
            .background(c.surfaceRaised, FinanceShapes.pill)
            .border(1.dp, c.outline, FinanceShapes.pill)
            .padding(horizontal = Spacing.s, vertical = 1.dp),
    )
}
