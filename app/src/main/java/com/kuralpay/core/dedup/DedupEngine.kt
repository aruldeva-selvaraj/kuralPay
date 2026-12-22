package com.kuralpay.core.dedup

import com.kuralpay.domain.Payment
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Decides whether a newly detected payment is the same real-world payment as one
 * already stored, e.g. the GPay notification and the bank app's notification
 * (or, in Phase 8, the bank SMS) for one transfer.
 *
 * Rules, in order:
 * 1. Both have a UTR: duplicate exactly when the UTRs are equal.
 * 2. Otherwise only same-amount payments within [WINDOW_MS] (or [CROSS_TYPE_WINDOW_MS] between
 *    a notification and an SMS) are considered, and only when
 *    nothing conflicts (both names present but different, or both VPAs present but different).
 *    Then it's a duplicate if
 *    - the name or the VPA positively matches, or
 *    - they came from different apps/sources (one app names the payer, the other only
 *      has the VPA).
 *    Two same-amount payments from the SAME app with no identifying sender are kept separate,
 *    since a shop often gets several identical ₹10 payments within minutes.
 *
 * Pure logic; the repository supplies the candidates.
 */
@Singleton
class DedupEngine @Inject constructor() {

    fun findDuplicate(candidate: Payment, existing: List<Payment>): Payment? {
        candidate.utr?.let { utr ->
            existing.firstOrNull { it.utr == utr }?.let { return it }
        }
        return existing
            .filter { it.amount.compareTo(candidate.amount) == 0 }
            .filter { abs(it.timestamp - candidate.timestamp) <= windowFor(candidate, it) }
            .sortedBy { abs(it.timestamp - candidate.timestamp) }
            .firstOrNull { isSamePayment(candidate, it) }
    }

    /** Fills fields the stored payment is missing; never overwrites known values. */
    fun merge(existing: Payment, candidate: Payment): Payment = existing.copy(
        senderName = existing.senderName ?: candidate.senderName,
        senderVpa = existing.senderVpa ?: candidate.senderVpa,
        utr = existing.utr ?: candidate.utr,
    )

    private fun isSamePayment(a: Payment, b: Payment): Boolean {
        if (a.utr != null && b.utr != null) return a.utr == b.utr

        val namesBoth = a.senderName != null && b.senderName != null
        val nameMatch = namesBoth && normalizeName(a.senderName) == normalizeName(b.senderName)
        val vpasBoth = a.senderVpa != null && b.senderVpa != null
        val vpaMatch = vpasBoth && a.senderVpa.equals(b.senderVpa, ignoreCase = true)

        if ((namesBoth && !nameMatch) || (vpasBoth && !vpaMatch)) return false
        if (nameMatch || vpaMatch) return true

        val differentSource = a.sourceApp != b.sourceApp || a.sourceType != b.sourceType
        return differentSource
    }

    /** Bank SMS often lag the UPI app's notification by minutes, so cross-type pairs get longer. */
    private fun windowFor(a: Payment, b: Payment): Long =
        if (a.sourceType != b.sourceType) CROSS_TYPE_WINDOW_MS else WINDOW_MS

    companion object {
        /** Same amount + compatible sender within this window counts as one payment. */
        const val WINDOW_MS = 120_000L

        /** Notification vs SMS for the same payment. */
        const val CROSS_TYPE_WINDOW_MS = 10 * 60_000L

        /** Widest window; the repository queries candidates with this. */
        const val MAX_WINDOW_MS = CROSS_TYPE_WINDOW_MS

        /** How far back to look for a matching UTR. */
        const val UTR_LOOKBACK_MS = 24 * 60 * 60 * 1000L

        private val nonLetters = Regex("""[^\p{L}\p{M}]""")

        fun normalizeName(name: String?): String? = name?.lowercase()?.replace(nonLetters, "")
    }
}
