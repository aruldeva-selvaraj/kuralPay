package com.kuralpay.domain

import java.math.BigDecimal

/**
 * A single incoming UPI payment detected by Kural Pay.
 *
 * @property amount Amount credited, always positive.
 * @property senderName Display name of the payer, if the source exposed one.
 * @property senderVpa Payer's UPI ID (e.g. `ramesh@okaxis`), if present.
 * @property utr 12-digit UPI reference number, if present. Used for deduplication.
 * @property rawText Original notification or SMS text, kept for debugging and replay.
 * @property timestamp Epoch millis when the payment was detected.
 * @property announced Whether the payment was spoken aloud.
 * @property sourcePackage Package of the app whose notification reported it (null for SMS).
 *   Lets the UI show that app's own icon, including for bank apps the user added.
 */
data class Payment(
    val id: Long = 0,
    val amount: BigDecimal,
    val senderName: String?,
    val senderVpa: String?,
    val utr: String?,
    val sourceApp: SourceApp,
    val sourceType: SourceType,
    val rawText: String,
    val timestamp: Long,
    val announced: Boolean = false,
    val sourcePackage: String? = null,
) {
    /** Package whose icon represents this payment: the reporting app, else the known app's package. */
    val iconPackage: String?
        get() = sourcePackage ?: sourceApp.packageName

    /**
     * Best available label for the payer: name, then the VPA username, else null.
     * A VPA username that is just a phone number (9876543210@ybl) isn't a useful label.
     */
    val displaySender: String?
        get() = senderName?.takeIf { it.isNotBlank() }
            ?: senderVpa?.substringBefore('@')
                ?.takeIf { it.isNotBlank() && !it.all(Char::isDigit) }
}

/** Where the payment signal came from. */
enum class SourceType { NOTIFICATION, SMS }
