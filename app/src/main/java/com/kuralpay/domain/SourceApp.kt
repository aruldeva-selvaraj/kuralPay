package com.kuralpay.domain

/**
 * UPI apps that Kural Pay knows how to read.
 *
 * Entries are stored in the database by [name], so they can be reordered or added freely
 * but never renamed.
 *
 * @property packageName Android package of the app, or null for non-app sources.
 * @property displayName Human-readable name, also used in the "on {app}" announcement suffix.
 */
enum class SourceApp(val packageName: String?, val displayName: String) {
    GPAY("com.google.android.apps.nbu.paisa.user", "Google Pay"),
    GPAY_BUSINESS("com.google.android.apps.nbu.paisa.merchant", "Google Pay Business"),
    PHONEPE("com.phonepe.app", "PhonePe"),
    PHONEPE_BUSINESS("com.phonepe.app.business", "PhonePe Business"),
    PAYTM("net.one97.paytm", "Paytm"),
    PAYTM_BUSINESS("com.paytm.business", "Paytm Business"),
    BHIM("in.org.npci.upiapp", "BHIM"),
    AMAZONPAY("in.amazon.mShop.android.shopping", "Amazon Pay"),
    CRED("com.dreamplug.androidapp", "CRED"),
    MOBIKWIK("com.mobikwik_new", "MobiKwik"),
    FREECHARGE("com.freecharge.android", "Freecharge"),
    WHATSAPP("com.whatsapp", "WhatsApp Pay"),
    BANK_SMS(null, "Bank SMS"),
    OTHER(null, "UPI"),
    ;

    companion object {
        /** Apps listened to by default on first install. */
        val defaultAllowlist: Set<String> =
            entries.mapNotNull { it.packageName }.toSet()

        /**
         * The default allowlist of version 1.0.0, before the business apps were added.
         * Lets [com.kuralpay.data.prefs.SettingsRepository] switch new defaults on for
         * people who had already saved their own app list.
         */
        val legacyDefaultAllowlist: Set<String> = setOf(
            "com.google.android.apps.nbu.paisa.user",
            "com.phonepe.app",
            "net.one97.paytm",
            "in.org.npci.upiapp",
            "in.amazon.mShop.android.shopping",
            "com.dreamplug.androidapp",
            "com.mobikwik_new",
            "com.freecharge.android",
            "com.whatsapp",
        )

        /**
         * The saved allowlist plus any default app added after the user last saved it.
         * Apps the user switched off stay off, because saving records the defaults seen.
         *
         * @param saved the stored allowlist, or null if the user never changed it.
         * @param seenDefaults the defaults that existed when [saved] was written, or null
         *   for lists saved by version 1.0.0.
         */
        fun resolveAllowlist(saved: Set<String>?, seenDefaults: Set<String>?): Set<String> {
            if (saved == null) return defaultAllowlist
            val known = seenDefaults ?: legacyDefaultAllowlist
            return saved + (defaultAllowlist - known)
        }

        /** Maps a notification's package to a [SourceApp], falling back to [OTHER]. */
        fun fromPackage(packageName: String): SourceApp =
            entries.firstOrNull { it.packageName == packageName } ?: OTHER
    }
}
