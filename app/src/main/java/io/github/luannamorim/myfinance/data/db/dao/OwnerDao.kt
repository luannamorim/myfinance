package io.github.luannamorim.myfinance.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import io.github.luannamorim.myfinance.data.db.entity.OwnerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OwnerDao {

    @Query("SELECT * FROM owner WHERE (:includeArchived OR archived = 0) ORDER BY position, id")
    fun observe(includeArchived: Boolean): Flow<List<OwnerEntity>>

    @Query("SELECT * FROM owner WHERE id = :id")
    suspend fun get(id: Long): OwnerEntity?

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM owner")
    suspend fun nextPosition(): Int

    @Insert
    suspend fun insert(owner: OwnerEntity): Long

    @Update
    suspend fun update(owner: OwnerEntity)

    @Query("DELETE FROM owner WHERE id = :id")
    suspend fun delete(id: Long)

    /** Templates and occurrences that belong to the owner (deleting it would break them). */
    @Query(
        "SELECT (SELECT COUNT(*) FROM transaction_template WHERE ownerId = :id) + " +
            "(SELECT COUNT(*) FROM transaction_occurrence WHERE ownerId = :id)",
    )
    suspend fun usageCount(id: Long): Int

    /** Occurrences per owner (personal ones left out), for the counts on the owners screen. */
    @Query("SELECT ownerId, COUNT(*) AS count FROM transaction_occurrence WHERE ownerId IS NOT NULL GROUP BY ownerId")
    fun observeOccurrenceCounts(): Flow<List<OwnerCount>>

    @Query("SELECT * FROM owner ORDER BY id")
    suspend fun getAll(): List<OwnerEntity>
}

data class OwnerCount(val ownerId: Long, val count: Int)
