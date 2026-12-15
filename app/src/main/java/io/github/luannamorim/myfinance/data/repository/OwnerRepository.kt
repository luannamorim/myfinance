package io.github.luannamorim.myfinance.data.repository

import androidx.room.withTransaction
import io.github.luannamorim.myfinance.core.time.TimeSource
import io.github.luannamorim.myfinance.data.db.MyFinanceDatabase
import io.github.luannamorim.myfinance.data.db.entity.OwnerEntity
import io.github.luannamorim.myfinance.domain.model.Owner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owners ("titulares"): the companies and projects an income or expense can belong to. Like categories, one in
 * use can only be archived, so history keeps its owner.
 */
@Singleton
class OwnerRepository @Inject constructor(
    private val db: MyFinanceDatabase,
    private val time: TimeSource,
    private val backup: BackupTrigger,
) {
    private val dao = db.ownerDao()

    /** Every owner, archived included (lists and filters decide what to show). */
    fun observeAll(): Flow<List<Owner>> = dao.observe(includeArchived = true).map { list -> list.map { it.toDomain() } }

    /** How many transactions each owner has. */
    fun observeCounts(): Flow<Map<Long, Int>> = dao.observeOccurrenceCounts().map { list -> list.associate { it.ownerId to it.count } }

    suspend fun create(name: String): Long {
        require(name.isNotBlank()) { "Name is required" }
        val id = db.withTransaction {
            dao.insert(OwnerEntity(name = name.trim(), position = dao.nextPosition(), createdAtMs = time.nowMs()))
        }
        backup.onDataChanged()
        return id
    }

    suspend fun rename(id: Long, name: String) {
        require(name.isNotBlank()) { "Name is required" }
        val current = checkNotNull(dao.get(id)) { "Owner $id not found" }
        dao.update(current.copy(name = name.trim()))
        backup.onDataChanged()
    }

    suspend fun setArchived(id: Long, archived: Boolean) {
        val current = checkNotNull(dao.get(id)) { "Owner $id not found" }
        dao.update(current.copy(archived = archived))
        backup.onDataChanged()
    }

    suspend fun delete(id: Long): DeleteResult {
        val result = db.withTransaction {
            if (dao.usageCount(id) > 0) DeleteResult.IN_USE else DeleteResult.DELETED.also { dao.delete(id) }
        }
        if (result == DeleteResult.DELETED) backup.onDataChanged()
        return result
    }
}
