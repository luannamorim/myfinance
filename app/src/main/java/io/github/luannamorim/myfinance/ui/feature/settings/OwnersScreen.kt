package io.github.luannamorim.myfinance.ui.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.luannamorim.myfinance.R
import io.github.luannamorim.myfinance.domain.model.Owner
import io.github.luannamorim.myfinance.ui.components.DetailScaffold
import io.github.luannamorim.myfinance.ui.components.FinanceCard
import io.github.luannamorim.myfinance.ui.components.FinanceTextField
import io.github.luannamorim.myfinance.ui.components.PrimaryButton
import io.github.luannamorim.myfinance.ui.components.SecondaryButton
import io.github.luannamorim.myfinance.ui.components.SectionHeader
import io.github.luannamorim.myfinance.ui.components.TextAction
import io.github.luannamorim.myfinance.ui.theme.FinanceTheme
import io.github.luannamorim.myfinance.ui.theme.Spacing

data class OwnersActions(
    val onBack: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onEdit: (Owner) -> Unit = {},
    val onName: (String) -> Unit = {},
    val onSave: () -> Unit = {},
    val onToggleArchived: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onDismissEditor: () -> Unit = {},
    val onDismissInUse: () -> Unit = {},
)

@Composable
fun OwnersScreen(onBack: () -> Unit, viewModel: OwnersViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OwnersContent(
        state,
        OwnersActions(
            onBack = onBack,
            onAdd = viewModel::startNew,
            onEdit = viewModel::startEdit,
            onName = viewModel::setName,
            onSave = viewModel::save,
            onToggleArchived = viewModel::toggleArchived,
            onDelete = viewModel::delete,
            onDismissEditor = viewModel::dismissEditor,
            onDismissInUse = viewModel::dismissInUse,
        ),
    )
}

/** Personal (fixed, the default) and the user's companies and projects; archived ones at the end. */
@Composable
fun OwnersContent(state: OwnersUiState, actions: OwnersActions) {
    val c = FinanceTheme.colors
    DetailScaffold(
        title = stringResource(R.string.owners_title),
        onBack = actions.onBack,
        actions = {
            IconButton(onClick = actions.onAdd) { Icon(Icons.Rounded.Add, stringResource(R.string.owner_new_title), tint = c.textPrimary) }
        },
    ) {
        Text(stringResource(R.string.owners_intro), style = FinanceTheme.type.body, color = c.textSecondary)
        if (state.loading) return@DetailScaffold
        FinanceCard(Modifier.fillMaxWidth(), contentPadding = Spacing.m) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).background(c.surfaceRaised, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(Spacing.m))
                Column {
                    Text(stringResource(R.string.owner_personal), style = FinanceTheme.type.bodyStrong, color = c.textPrimary)
                    Text(stringResource(R.string.owners_personal_hint), style = FinanceTheme.type.caption, color = c.textSecondary)
                }
            }
        }
        state.active.forEach { OwnerRow(it, actions) }
        if (state.archived.isNotEmpty()) {
            SectionHeader(stringResource(R.string.owners_archived), Modifier.padding(top = Spacing.s))
            state.archived.forEach { OwnerRow(it, actions) }
        }
        Text(stringResource(R.string.owners_archive_hint), style = FinanceTheme.type.caption, color = c.textSecondary)
    }
    state.editing?.let { OwnerEditor(it, actions) }
    if (state.inUse) {
        AlertDialog(
            onDismissRequest = actions.onDismissInUse,
            title = { Text(stringResource(R.string.owner_in_use_title)) },
            text = { Text(stringResource(R.string.owner_in_use_message)) },
            confirmButton = { TextAction(stringResource(R.string.action_ok), onClick = actions.onDismissInUse) },
            containerColor = c.surfaceRaised,
        )
    }
}

@Composable
private fun OwnerRow(item: OwnerItem, actions: OwnersActions) {
    val c = FinanceTheme.colors
    val owner = item.owner
    FinanceCard(onClick = { actions.onEdit(owner) }, modifier = Modifier.fillMaxWidth(), contentPadding = Spacing.m) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).background(c.surfaceRaised, CircleShape), contentAlignment = Alignment.Center) {
                Text(initials(owner.name), style = FinanceTheme.type.caption, color = if (owner.archived) c.textTertiary else c.textSecondary)
            }
            Spacer(Modifier.width(Spacing.m))
            Column(Modifier.weight(1f)) {
                Text(owner.name, style = FinanceTheme.type.bodyStrong, color = if (owner.archived) c.textTertiary else c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (item.count == 0) stringResource(R.string.owners_none) else pluralStringResource(R.plurals.owners_count, item.count, item.count),
                    style = FinanceTheme.type.caption,
                    color = c.textSecondary,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = c.textTertiary)
        }
    }
}

/** Up to two initials, from the first letters of the first two words ("Minha Empresa" → "ME"). */
internal fun initials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1).uppercase() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OwnerEditor(edit: OwnerEdit, actions: OwnersActions) {
    val c = FinanceTheme.colors
    ModalBottomSheet(
        onDismissRequest = actions.onDismissEditor,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surfaceRaised,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.screen).padding(bottom = Spacing.xl).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            Text(stringResource(if (edit.id == 0L) R.string.owner_new_title else R.string.owner_edit_title), style = FinanceTheme.type.headline, color = c.textPrimary)
            FinanceTextField(
                value = edit.name,
                onValueChange = actions.onName,
                label = stringResource(R.string.owner_name),
                placeholder = stringResource(R.string.owner_name_hint),
                isError = edit.nameError,
                supportingText = if (edit.nameError) stringResource(R.string.error_name_required) else null,
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            )
            PrimaryButton(stringResource(R.string.action_save), onClick = actions.onSave, modifier = Modifier.fillMaxWidth())
            if (edit.id != 0L) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                    SecondaryButton(stringResource(if (edit.archived) R.string.action_unarchive else R.string.action_archive), onClick = actions.onToggleArchived)
                    TextAction(stringResource(R.string.action_delete), onClick = actions.onDelete, color = c.danger)
                }
            }
        }
    }
}
