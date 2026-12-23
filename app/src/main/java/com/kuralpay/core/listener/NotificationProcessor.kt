package com.kuralpay.core.listener

import android.util.Log
import com.kuralpay.BuildConfig
import com.kuralpay.core.announcer.Announcer
import com.kuralpay.core.parser.ParseResult
import com.kuralpay.core.parser.PaymentParser
import com.kuralpay.data.db.RawSampleDao
import com.kuralpay.data.db.RawSampleEntity
import com.kuralpay.data.prefs.ListenerHealthStore
import com.kuralpay.data.prefs.SettingsRepository
import com.kuralpay.data.repo.PaymentRepository
import com.kuralpay.data.repo.RecordResult
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** What happened to a notification; returned for tests. */
sealed interface ProcessResult {
    /** Not from an allowlisted app, or a summary/ongoing notification. */
    data object Filtered : ProcessResult

    /** No usable text. */
    data object Empty : ProcessResult

    /** Same content already processed (the app updated or re-posted it). */
    data object Repeat : ProcessResult

    /**
     * Went through the parser. [record] is set for credits: New (saved, should be
     * announced) or Duplicate (already known from another source).
     */
    data class Parsed(
        val text: String,
        val result: ParseResult,
        val record: RecordResult? = null,
    ) : ProcessResult
}

/**
 * Pipeline entry point for every posted notification:
 * filter -> extract text -> drop repeats -> record sample (if enabled) -> parse
 * -> dedup + save -> announce new payments (subject to settings).
 */
@Singleton
class NotificationProcessor @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val rawSampleDao: RawSampleDao,
    private val healthStore: ListenerHealthStore,
    private val parser: PaymentParser,
    private val paymentRepository: PaymentRepository,
    private val announcer: Announcer,
    private val config: ProcessorConfig,
) {

    private val recentContent = RecentContentCache()

    suspend fun process(
        snapshot: NotificationSnapshot,
        now: Long = System.currentTimeMillis(),
    ): ProcessResult {
        val settings = settingsRepository.settings.first()
        if (!NotificationFilter.shouldProcess(snapshot, settings.allowedPackages, config)) {
            return ProcessResult.Filtered
        }

        val text = NotificationTextExtractor.combine(snapshot)
        if (text.isBlank()) return ProcessResult.Empty
        if (recentContent.isRepeat(snapshot, text)) return ProcessResult.Repeat

        healthStore.markEvent(now)

        if (settings.logOnlyMode) {
            rawSampleDao.insertAndTrim(
                RawSampleEntity(
                    packageName = snapshot.packageName,
                    channelId = snapshot.channelId,
                    category = snapshot.category,
                    title = snapshot.title,
                    text = text,
                    postedAt = snapshot.postTime,
                ),
            )
        }

        val result = parser.parse(snapshot.packageName, text, snapshot.category)
        if (BuildConfig.DEBUG) {
            // Debug builds only: payment details never reach release logs.
            Log.d(TAG, "${snapshot.packageName}: $result")
        }

        if (result !is ParseResult.Credit) return ProcessResult.Parsed(text, result)

        val payment = result.payment.toPayment(
            sourceApp = SourceApp.fromPackage(snapshot.packageName),
            sourceType = SourceType.NOTIFICATION,
            rawText = text,
            timestamp = snapshot.postTime.takeIf { it > 0 } ?: now,
            sourcePackage = snapshot.packageName,
        )
        val record = paymentRepository.record(payment)
        if (BuildConfig.DEBUG) Log.d(TAG, "Recorded: $record")

        if (record is RecordResult.New) {
            val decision = announcer.announce(record.payment)
            if (BuildConfig.DEBUG) Log.d(TAG, "Announce decision: $decision")
        }
        return ProcessResult.Parsed(text, result, record)
    }

    private companion object {
        const val TAG = "KuralProcessor"
    }
}
