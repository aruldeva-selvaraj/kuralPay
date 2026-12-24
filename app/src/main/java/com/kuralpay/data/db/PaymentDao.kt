package com.kuralpay.data.db

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {

    @Insert
    suspend fun insert(payment: PaymentEntity): Long

    @Update
    suspend fun update(payment: PaymentEntity)

    @Query("SELECT * FROM payments WHERE id = :id")
    suspend fun getById(id: Long): PaymentEntity?

    /** Dedup: same UTR seen since [since]. */
    @Query("SELECT * FROM payments WHERE utr = :utr AND timestamp >= :since")
    suspend fun findByUtrSince(utr: String, since: Long): List<PaymentEntity>

    /** Dedup: same amount within a time window (uses the amountPaise+timestamp index). */
    @Query("SELECT * FROM payments WHERE amountPaise = :amountPaise AND timestamp BETWEEN :from AND :to")
    suspend fun findInWindow(amountPaise: Long, from: Long, to: Long): List<PaymentEntity>

    @Query("UPDATE payments SET announced = 1 WHERE id = :id")
    suspend fun markAnnounced(id: Long)

    @Query(
        "SELECT COALESCE(SUM(amountPaise), 0) AS totalPaise, COUNT(*) AS count " +
            "FROM payments WHERE timestamp >= :since",
    )
    fun observeSummarySince(since: Long): Flow<SummaryRow>

    @Query("SELECT * FROM payments WHERE timestamp >= :since ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeSince(since: Long, limit: Int): Flow<List<PaymentEntity>>

    /** The most recently received payment, or null if there are none. */
    @Query("SELECT * FROM payments ORDER BY timestamp DESC, id DESC LIMIT 1")
    suspend fun latest(): PaymentEntity?

    @Query("DELETE FROM payments")
    suspend fun clear()

    /**
     * History list. Parameters come from [com.kuralpay.domain.HistoryQuery]: [search] is a LIKE
     * pattern or null, the in* flags pick the fields it is matched against, and [allApps]
     * ignores [apps].
     */
    @Query(HISTORY_QUERY)
    fun historyPagingSource(
        search: String?,
        inName: Boolean,
        inVpa: Boolean,
        inUtr: Boolean,
        inAmountText: Boolean,
        minPaise: Long,
        maxPaise: Long,
        allApps: Boolean,
        apps: List<String>,
        from: Long,
        to: Long,
    ): PagingSource<Int, PaymentEntity>

    /** Same filter as [historyPagingSource], all rows at once (CSV export). */
    @Query(HISTORY_QUERY)
    suspend fun historyList(
        search: String?,
        inName: Boolean,
        inVpa: Boolean,
        inUtr: Boolean,
        inAmountText: Boolean,
        minPaise: Long,
        maxPaise: Long,
        allApps: Boolean,
        apps: List<String>,
        from: Long,
        to: Long,
    ): List<PaymentEntity>

    /** Count and total of the payments matching the History filter. */
    @Query(HISTORY_SUMMARY)
    fun observeHistorySummary(
        search: String?,
        inName: Boolean,
        inVpa: Boolean,
        inUtr: Boolean,
        inAmountText: Boolean,
        minPaise: Long,
        maxPaise: Long,
        allApps: Boolean,
        apps: List<String>,
        from: Long,
        to: Long,
    ): Flow<SummaryRow>

    /** Raw amounts for the Dashboard chart; grouped by local day in Kotlin (SQLite has no tz). */
    @Query("SELECT timestamp, amountPaise FROM payments WHERE timestamp >= :since")
    fun observeAmountsSince(since: Long): Flow<List<AmountAt>>
}

/**
 * Shared by every History query. The text search only checks the fields whose flag is set;
 * with the "All" field, searching "500" also matches ₹500.xx via the rupee part.
 */
private const val HISTORY_WHERE = """
    WHERE timestamp BETWEEN :from AND :to
      AND (:allApps OR sourceApp IN (:apps))
      AND amountPaise BETWEEN :minPaise AND :maxPaise
      AND (:search IS NULL
           OR (:inName AND senderName LIKE :search)
           OR (:inVpa AND senderVpa LIKE :search)
           OR (:inUtr AND utr LIKE :search)
           OR (:inAmountText AND CAST(amountPaise / 100 AS TEXT) LIKE :search))
"""

private const val HISTORY_QUERY = "SELECT * FROM payments $HISTORY_WHERE ORDER BY timestamp DESC, id DESC"

private const val HISTORY_SUMMARY =
    "SELECT COALESCE(SUM(amountPaise), 0) AS totalPaise, COUNT(*) AS count FROM payments $HISTORY_WHERE"

data class AmountAt(val timestamp: Long, val amountPaise: Long)

@Dao
interface VpaNameDao {

    @Query("SELECT * FROM vpa_name_cache WHERE vpa = :vpa")
    suspend fun get(vpa: String): VpaNameEntity?

    @Upsert
    suspend fun upsert(entry: VpaNameEntity)
}
