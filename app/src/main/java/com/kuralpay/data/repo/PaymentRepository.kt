package com.kuralpay.data.repo

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import androidx.room.withTransaction
import com.kuralpay.data.db.AmountAt
import com.kuralpay.domain.DayTotal
import com.kuralpay.domain.HistoryFilter
import com.kuralpay.domain.HistoryQuery
import com.kuralpay.core.dedup.DedupEngine
import com.kuralpay.core.time.TimeSource
import com.kuralpay.data.db.KuralDatabase
import com.kuralpay.data.db.VpaNameEntity
import com.kuralpay.data.db.paiseToRupees
import com.kuralpay.data.db.toDomain
import com.kuralpay.data.db.toEntity
import com.kuralpay.data.db.toPaise
import com.kuralpay.domain.Payment
import com.kuralpay.domain.TodaySummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Outcome of [PaymentRepository.record]. */
sealed interface RecordResult {
    /** First time this payment was seen; it was saved and should be announced. */
    data class New(val payment: Payment) : RecordResult

    /** Same payment as one already stored (missing fields were merged in). Don't announce again. */
    data class Duplicate(val existing: Payment) : RecordResult
}

/** Buckets raw amounts into local days. Pure, unit-tested. */
object DailyTotals {
    /** @param dayStarts ascending local-midnight millis; each bucket runs to the next start (last: +1 day). */
    fun group(amounts: List<AmountAt>, dayStarts: List<Long>): List<DayTotal> {
        if (dayStarts.isEmpty()) return emptyList()
        val sums = LongArray(dayStarts.size)
        for (a in amounts) {
            val index = dayStarts.indexOfLast { it <= a.timestamp }
            if (index >= 0) sums[index] += a.amountPaise
        }
        return dayStarts.mapIndexed { i, start -> DayTotal(start, paiseToRupees(sums[i])) }
    }
}

/** Stores payments, runs deduplication, and learns VPA -> name pairs. */
@Singleton
class PaymentRepository @Inject constructor(
    private val db: KuralDatabase,
    private val dedup: DedupEngine,
    private val time: TimeSource,
) {
    private val paymentDao = db.paymentDao()
    private val vpaNameDao = db.vpaNameDao()

    /** Notifications are processed concurrently; this keeps check-then-insert atomic. */
    private val writeLock = Mutex()

    suspend fun record(candidate: Payment): RecordResult = writeLock.withLock {
        db.withTransaction {
            val enriched = withCachedName(candidate)

            val byUtr = enriched.utr
                ?.let { paymentDao.findByUtrSince(it, enriched.timestamp - DedupEngine.UTR_LOOKBACK_MS) }
                .orEmpty()
            val inWindow = paymentDao.findInWindow(
                amountPaise = enriched.amount.toPaise(),
                from = enriched.timestamp - DedupEngine.MAX_WINDOW_MS,
                to = enriched.timestamp + DedupEngine.MAX_WINDOW_MS,
            )
            val existing = (byUtr + inWindow).distinctBy { it.id }.map { it.toDomain() }

            val duplicate = dedup.findDuplicate(enriched, existing)
            if (duplicate != null) {
                val merged = dedup.merge(duplicate, enriched)
                if (merged != duplicate) paymentDao.update(merged.toEntity())
                learnName(merged)
                RecordResult.Duplicate(merged)
            } else {
                val id = paymentDao.insert(enriched.copy(id = 0).toEntity())
                val saved = enriched.copy(id = id)
                learnName(saved)
                RecordResult.New(saved)
            }
        }
    }

    suspend fun markAnnounced(id: Long) = paymentDao.markAnnounced(id)

    fun observeSummarySince(since: Long): Flow<TodaySummary> =
        paymentDao.observeSummarySince(since).map { TodaySummary(paiseToRupees(it.totalPaise), it.count) }

    fun observePaymentsSince(since: Long, limit: Int = 100): Flow<List<Payment>> =
        paymentDao.observeSince(since, limit).map { rows -> rows.map { it.toDomain() } }

    /** The most recently received payment (any day), or null if none is saved. */
    suspend fun latestPayment(): Payment? = paymentDao.latest()?.toDomain()

    suspend fun clearAll() = paymentDao.clear()

    fun pagedHistory(filter: HistoryFilter): Flow<PagingData<Payment>> {
        val q = HistoryQuery.of(filter)
        return Pager(PagingConfig(pageSize = 50, enablePlaceholders = false)) {
            with(q) {
                paymentDao.historyPagingSource(
                    search, inName, inVpa, inUtr, inAmountText, minPaise, maxPaise, allApps, apps, from, to,
                )
            }
        }.flow.map { page -> page.map { it.toDomain() } }
    }

    suspend fun historyList(filter: HistoryFilter): List<Payment> = with(HistoryQuery.of(filter)) {
        paymentDao.historyList(search, inName, inVpa, inUtr, inAmountText, minPaise, maxPaise, allApps, apps, from, to)
            .map { it.toDomain() }
    }

    /** How many payments match [filter], and their total. */
    fun observeHistorySummary(filter: HistoryFilter): Flow<TodaySummary> = with(HistoryQuery.of(filter)) {
        paymentDao.observeHistorySummary(
            search, inName, inVpa, inUtr, inAmountText, minPaise, maxPaise, allApps, apps, from, to,
        ).map { TodaySummary(paiseToRupees(it.totalPaise), it.count) }
    }

    /** Totals for each of [dayStarts] (local midnights, oldest first), zero-filled. */
    fun observeDailyTotals(dayStarts: List<Long>): Flow<List<DayTotal>> =
        paymentDao.observeAmountsSince(dayStarts.first()).map { DailyTotals.group(it, dayStarts) }

    /** A payment that only has a VPA gets the name we learned for that VPA earlier. */
    private suspend fun withCachedName(payment: Payment): Payment {
        if (payment.senderName != null || payment.senderVpa == null) return payment
        val cached = vpaNameDao.get(payment.senderVpa) ?: return payment
        return payment.copy(senderName = cached.name)
    }

    private suspend fun learnName(payment: Payment) {
        val vpa = payment.senderVpa ?: return
        val name = payment.senderName ?: return
        vpaNameDao.upsert(VpaNameEntity(vpa = vpa, name = name, updatedAt = time.now()))
    }
}
