package com.kuralpay.core.billing

import kotlin.math.ceil

/**
 * Product IDs. They must match Play Console → Monetize exactly, and can never be reused
 * for something else once created.
 */
object ProProducts {
    /** Auto-renewing subscription. Base plan [YEARLY_BASE_PLAN]: 1 year, ₹250. No Play free trial: the app gives 14 days itself. */
    const val SUBSCRIPTION = "kural_pro"
    const val YEARLY_BASE_PLAN = "yearly"

    /**
     * One-time "free forever" product. Never offered in the app: it is only unlocked with
     * Play Console one-time promo codes you give to chosen people.
     */
    const val LIFETIME = "kural_pro_lifetime"

    val all = setOf(SUBSCRIPTION, LIFETIME)
}

/** What Play last told us about this user's purchases, cached so the app works offline. */
data class Entitlement(
    /** An active subscription or the lifetime product. */
    val pro: Boolean,
    val lifetime: Boolean,
    /** A purchase is waiting for payment (e.g. a UPI payment not finished yet). */
    val pending: Boolean,
    /** When Play last confirmed this. */
    val verifiedAt: Long,
)

/** What the user may do right now. */
sealed interface AccessState {
    val canAnnounce: Boolean

    /** Free trial running. */
    data class Trial(val daysLeft: Int, val pending: Boolean = false) : AccessState {
        override val canAnnounce = true
    }

    data class Pro(val lifetime: Boolean) : AccessState {
        override val canAnnounce = true
    }

    /** Trial over, payment started but not completed yet. */
    data object Pending : AccessState {
        override val canAnnounce = false
    }

    /** Trial over, not subscribed: payments are still saved, but not announced. */
    data object Expired : AccessState {
        override val canAnnounce = false
    }

    /** Builds without a paywall (sideloaded "full" flavor, debug builds). */
    data object Unlimited : AccessState {
        override val canAnnounce = true
    }
}

/** Trial and subscription rules. Pure, unit-tested. */
object AccessPolicy {

    const val TRIAL_DAYS = 14
    private const val DAY_MS = 24L * 60 * 60 * 1000
    const val TRIAL_MS = TRIAL_DAYS * DAY_MS

    /**
     * How long a confirmed purchase is trusted without hearing from Play again (phone offline,
     * Play Store not reachable). A cancelled subscription is caught at the next successful check.
     */
    const val OFFLINE_GRACE_MS = 30 * DAY_MS

    /**
     * @param trialStart when the app was first installed on this phone.
     * @param cached the last [Entitlement] from Play, or null if Play never answered.
     */
    fun state(now: Long, trialStart: Long, cached: Entitlement?): AccessState {
        if (cached != null && cached.pro && now - cached.verifiedAt <= OFFLINE_GRACE_MS) {
            return AccessState.Pro(cached.lifetime)
        }
        val pending = cached?.pending == true
        val left = trialStart + TRIAL_MS - now
        if (left > 0) {
            val days = ceil(left.toDouble() / DAY_MS).toInt().coerceAtMost(TRIAL_DAYS)
            return AccessState.Trial(days, pending)
        }
        return if (pending) AccessState.Pending else AccessState.Expired
    }
}
