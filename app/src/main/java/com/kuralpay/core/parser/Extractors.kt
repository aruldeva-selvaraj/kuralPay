package com.kuralpay.core.parser

import java.math.BigDecimal
import java.math.RoundingMode

/** Turns "₹1,25,000.50", "Rs.500", "INR 99" into a BigDecimal with 2 decimals. */
object AmountNormalizer {

    private val number = Regex("""\d[\d,]*(?:\.\d{1,2})?""")

    /** Larger values are almost certainly a misread (UPI limits are far lower). */
    private val MAX = BigDecimal("10000000") // ₹1 crore

    fun parse(raw: String?): BigDecimal? {
        val digits = raw?.let { number.find(it)?.value } ?: return null
        val value = digits.replace(",", "").toBigDecimalOrNull() ?: return null
        if (value.signum() <= 0 || value > MAX) return null
        return value.setScale(2, RoundingMode.HALF_UP)
    }
}

/** Cleans a captured sender name, or returns null when it isn't a usable person/business name. */
object NameCleaner {

    private const val MAX_LENGTH = 40

    private val symbols = Regex("""[\p{So}\p{Sk}\p{Cs}]""")
    private val trailingNoise = Regex("""(?i)\s+(?:on|via|using|through)\s+.*$""")
    private val whitespace = Regex("""\s+""")

    /** Words that mean the capture is boilerplate or an app name, not a payer. */
    private val generic = Regex(
        """(?i)\b(?:received|payment|money|credited|paid|sent|transaction|upi|alert|bank|account|""" +
            """a/c|wallet|you|someone|unknown|user|customer|pay|gpay|google|phonepe|paytm|bhim|cred|""" +
            """mobikwik|freecharge|whatsapp|amazon)\b""",
    )

    fun clean(raw: String?): String? {
        var name = raw ?: return null
        name = name.replace(symbols, "").replace(trailingNoise, "")
        name = name.replace(whitespace, " ").trim().trim('.', ',', '-', '\'', '&', ' ')
        if (name.length < 2) return null
        if (name.any { it.isDigit() } || '@' in name) return null
        if (generic.containsMatchIn(name)) return null
        if (name.length > MAX_LENGTH) name = name.take(MAX_LENGTH).trimEnd()
        return titleCaseIfUniform(name)
    }

    /** "SURESH S" / "suresh s" -> "Suresh S"; mixed case ("McDonald") is kept as-is. */
    private fun titleCaseIfUniform(name: String): String {
        val uniform = name == name.uppercase() || name == name.lowercase()
        if (!uniform) return name
        return name.split(' ').joinToString(" ") { word ->
            word.lowercase().replaceFirstChar { it.titlecase() }
        }
    }
}

/** Finds a 12-digit UPI reference number (UTR/RRN) next to a label. */
object UtrExtractor {

    private val utr = Regex(
        """(?i)\b(?:upi\s*ref(?:erence)?|upi(?=\s*[:#/])|utr|rrn|ref(?:erence)?|txn|transaction)\.?\s*(?:no\.?|number|id)?\s*[:#.\-/]?\s*(\d{12})\b""",
    )

    fun find(text: String): String? = utr.find(text)?.groupValues?.get(1)
}

/** Finds a UPI ID (handle@psp). Emails like a@gmail.com are skipped (UPI handles have no dot). */
object VpaExtractor {

    private val vpa = Regex("""(?i)\b[a-z0-9][a-z0-9._-]{1,255}@[a-z][a-z0-9]{1,63}\b(?!\.[a-z])""")

    fun find(text: String): String? = vpa.find(text)?.value?.let(::normalize)

    fun normalize(value: String): String = value.trim().trimEnd('.').lowercase()
}
