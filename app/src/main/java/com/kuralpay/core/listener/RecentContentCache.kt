package com.kuralpay.core.listener

/**
 * Remembers recently seen notification content so app-side updates/re-posts of the
 * same notification aren't processed twice.
 *
 * Identity = notification key + `when` + text. A genuinely new payment either gets a
 * new key or a new `when`, so it is never suppressed. Cross-source duplicates
 * (notification + SMS) are handled separately by DedupEngine in Phase 4.
 */
class RecentContentCache(private val maxEntries: Int = 200) {

    private val seen = object : LinkedHashMap<String, Unit>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Unit>?): Boolean =
            size > maxEntries
    }

    /** Returns true if this exact content was seen before; otherwise records it and returns false. */
    @Synchronized
    fun isRepeat(snapshot: NotificationSnapshot, text: String): Boolean {
        val identity = "${snapshot.key}|${snapshot.whenTime}|${text.hashCode()}"
        if (seen.containsKey(identity)) return true
        seen[identity] = Unit
        return false
    }
}
