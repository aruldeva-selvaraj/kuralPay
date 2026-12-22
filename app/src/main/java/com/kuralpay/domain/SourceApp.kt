package com.kuralpay.domain

/**
 * UPI apps that Kural Pay knows how to read.
 *
 * @property packageName Android package of the app, or null for non-app sources.
 * @property displayName Human-readable name, also used in the "on {app}" announcement suffix.
 */
enum class SourceApp(val packageName: String?, val displayName: String) {
    GPAY("com.google.android.apps.nbu.paisa.user", "Google Pay"),
    PHONEPE("com.phonepe.app", "PhonePe"),
    PAYTM("net.one97.paytm", "Paytm"),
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

        /** Maps a notification's package to a [SourceApp], falling back to [OTHER]. */
        fun fromPackage(packageName: String): SourceApp =
            entries.firstOrNull { it.packageName == packageName } ?: OTHER
    }
}
