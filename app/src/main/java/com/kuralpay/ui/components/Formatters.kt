package com.kuralpay.ui.components

import android.icu.text.NumberFormat
import android.icu.util.ULocale
import java.math.BigDecimal

private val indianLocale = ULocale("en_IN")

/**
 * Formats an amount as Indian rupees with lakh/crore grouping, e.g. 125000 -> "₹1,25,000".
 * Paise are shown only when non-zero.
 *
 * Uses android.icu (API 24+) because java.text.DecimalFormat can't do Indian grouping.
 */
fun formatRupees(amount: BigDecimal): String {
    val format = NumberFormat.getCurrencyInstance(indianLocale).apply {
        val hasPaise = amount.stripTrailingZeros().scale() > 0
        minimumFractionDigits = if (hasPaise) 2 else 0
        maximumFractionDigits = 2
    }
    return format.format(amount)
}
