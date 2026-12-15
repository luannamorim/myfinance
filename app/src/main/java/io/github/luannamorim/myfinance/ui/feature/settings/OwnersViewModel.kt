package io.github.luannamorim.myfinance.ui.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.luannamorim.myfinance.data.repository.DeleteResult
import io.github.luannamorim.myfinance.data.repository.OwnerRepository
import io.github.luannamorim.myfinance.domain.model.Owner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** An owner on the list, with how many transactions it has. */
data class OwnerItem(val owner: Owner, val count: Int)

/** The add/edit sheet. [id] 0 means a new owner. */
data class OwnerEdit(val id: Long, val name: String, val archived: Boolean, val nameError: Boolean = false)

data class OwnersUiState(
    val loading: Boolean = true,
    val active: List<OwnerItem> = emptyList(),
    val archived: List<OwnerItem> = emptyList(),
    val editing: OwnerEdit? = null,
    /** Shown after deleting an owner that still has transactions (it was kept). */
    val inUse: Boolean = false,
)

@HiltViewModel
class OwnersViewModel @Inject constructor(private val repo: OwnerRepository) : ViewModel() {

    private val local = MutableStateFlow(OwnersUiState())

    val state: StateFlow<OwnersUiState> = combine(repo.observeAll(), repo.observeCounts(), local) { owners, counts, l ->
        val items = owners.map { OwnerItem(it, counts[it.id] ?: 0) }
        l.copy(loading = false, active = items.filterNot { it.owner.archived }, archived = items.filter { it.owner.archived })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OwnersUiState())

    fun startNew() = local.update { it.copy(editing = OwnerEdit(0, "", archived = false)) }

    fun startEdit(owner: Owner) = local.update { it.copy(editing = OwnerEdit(owner.id, owner.name, owner.archived)) }

    fun setName(name: String) = local.update { s -> s.copy(editing = s.editing?.copy(name = name, nameError = false)) }

    fun dismissEditor() = local.update { it.copy(editing = null) }

    fun dismissInUse() = local.update { it.copy(inUse = false) }

    fun save() {
        val edit = local.value.editing ?: return
        if (edit.name.isBlank()) return local.update { it.copy(editing = edit.copy(nameError = true)) }
        viewModelScope.launch {
            if (edit.id == 0L) repo.create(edit.name) else repo.rename(edit.id, edit.name)
            local.update { it.copy(editing = null) }
        }
    }

    fun toggleArchived() {
        val edit = local.value.editing ?: return
        viewModelScope.launch {
            repo.setArchived(edit.id, !edit.archived)
            local.update { it.copy(editing = null) }
        }
    }

    fun delete() {
        val edit = local.value.editing ?: return
        viewModelScope.launch {
            val result = repo.delete(edit.id)
            local.update { it.copy(editing = null, inUse = result == DeleteResult.IN_USE) }
        }
    }
}
