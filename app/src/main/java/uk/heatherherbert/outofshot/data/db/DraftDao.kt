package uk.heatherherbert.outofshot.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Data access object for autosaved Out of Shot drafts. */
@Dao
interface DraftDao {
    /** Observes all drafts ordered by most recently modified first. */
    @Query("SELECT * FROM drafts ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<DraftEntity>>

    /** Loads a single draft by [id], or `null` if not found. */
    @Query("SELECT * FROM drafts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DraftEntity?

    /** Inserts or replaces a draft snapshot. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DraftEntity)

    /** Deletes the draft matching [id]. */
    @Query("DELETE FROM drafts WHERE id = :id")
    suspend fun deleteById(id: String)
}
