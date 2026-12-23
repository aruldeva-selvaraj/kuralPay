package com.kuralpay.core.listener

import android.app.Notification

/**
 * Plain-Kotlin copy of the parts of a StatusBarNotification that Kural Pay uses.
 * Decoupled from Android types so filtering and text extraction are unit-testable.
 */
data class NotificationSnapshot(
    val key: String,
    val packageName: String,
    val postTime: Long,
    /** Notification.when; usually stays the same when an app updates a notification. */
    val whenTime: Long,
    val flags: Int,
    val channelId: String?,
    val category: String?,
    val title: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    val summaryText: String?,
    val textLines: List<String> = emptyList(),
    val ticker: String?,
)

/** Turns a snapshot's many text fields into the single string the parser reads. */
object NotificationTextExtractor {

    private val invisibleChars = Regex("[\\u200B-\\u200D\\uFEFF\\u2060]")
    private val oddSpaces = Regex("[\\u00A0\\u2007\\u202F\\t]")
    private val repeatedSpaces = Regex(" {2,}")

    /**
     * Joins title, body (big text preferred), inbox lines, sub text and summary,
     * one per line, normalized. Parts fully contained in another part are dropped,
     * so "₹500 received" (title) isn't repeated when the body says
     * "₹500 received from Ramesh". Ticker text is only used when nothing else exists.
     */
    fun combine(snapshot: NotificationSnapshot): String {
        val body = snapshot.bigText.normalizedOrNull() ?: snapshot.text.normalizedOrNull()
        val candidates = buildList {
            snapshot.title.normalizedOrNull()?.let(::add)
            body?.let(::add)
            // Some apps put different info in text vs. big text; keep both if they differ.
            snapshot.text.normalizedOrNull()?.let(::add)
            snapshot.textLines.mapNotNull { it.normalizedOrNull() }.forEach(::add)
            snapshot.subText.normalizedOrNull()?.let(::add)
            snapshot.summaryText.normalizedOrNull()?.let(::add)
        }.ifEmpty { listOfNotNull(snapshot.ticker.normalizedOrNull()) }

        val distinct = candidates.distinct()
        return distinct
            .filterNot { part -> distinct.any { other -> other != part && other.contains(part, ignoreCase = true) } }
            .joinToString("\n")
    }

    /** Normalizes whitespace and strips invisible characters; returns null when blank. */
    fun normalize(value: String): String = value
        .replace(invisibleChars, "")
        .replace(oddSpaces, " ")
        .lines()
        .joinToString("\n") { it.replace(repeatedSpaces, " ").trim() }
        .trim()

    private fun String?.normalizedOrNull(): String? =
        this?.let(::normalize)?.takeIf { it.isNotBlank() }
}

/** Notification-level filter applied before any text processing. */
object NotificationFilter {

    /** Channel for Kural Pay's own test notifications; accepted only in debug builds. */
    const val DEBUG_CHANNEL_ID = "kural_debug_test"

    private const val SKIP_FLAGS =
        Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE

    fun shouldProcess(
        snapshot: NotificationSnapshot,
        allowedPackages: Set<String>,
        config: ProcessorConfig,
    ): Boolean {
        if (snapshot.flags and SKIP_FLAGS != 0) return false
        if (snapshot.packageName == config.ownPackageName) {
            return config.allowDebugTestNotifications && snapshot.channelId == DEBUG_CHANNEL_ID
        }
        return snapshot.packageName in allowedPackages
    }
}

/**
 * @property ownPackageName Kural Pay's own package (differs between debug and release).
 * @property allowDebugTestNotifications Accept our own test notifications (debug builds only).
 */
data class ProcessorConfig(
    val ownPackageName: String,
    val allowDebugTestNotifications: Boolean,
)
