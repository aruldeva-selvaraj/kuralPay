package com.kuralpay.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RawSampleDao {

    @Insert
    abstract suspend fun insert(sample: RawSampleEntity): Long

    /** Keeps only the newest [keep] samples so recording can't fill the disk. */
    @Query(
        """
        DELETE FROM raw_samples WHERE id NOT IN (
            SELECT id FROM raw_samples ORDER BY postedAt DESC, id DESC LIMIT :keep
        )
        """,
    )
    abstract suspend fun trimTo(keep: Int)

    @Transaction
    open suspend fun insertAndTrim(sample: RawSampleEntity, keep: Int = MAX_SAMPLES) {
        insert(sample)
        trimTo(keep)
    }

    @Query("SELECT * FROM raw_samples ORDER BY postedAt DESC, id DESC LIMIT :limit")
    abstract fun observeRecent(limit: Int): Flow<List<RawSampleEntity>>

    @Query("SELECT COUNT(*) FROM raw_samples")
    abstract fun observeCount(): Flow<Int>

    @Query("SELECT * FROM raw_samples ORDER BY postedAt ASC, id ASC")
    abstract suspend fun getAll(): List<RawSampleEntity>

    @Query("DELETE FROM raw_samples")
    abstract suspend fun clear()

    companion object {
        const val MAX_SAMPLES = 2_000
    }
}
