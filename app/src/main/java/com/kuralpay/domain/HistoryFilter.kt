package com.kuralpay.domain

import java.math.BigDecimal

/** Which part of a payment the History search box looks in. */
enum class SearchField { ALL, NAME, UPI_ID, AMOUNT, REFERENCE }

/**
 * History screen filter.
 * @property field where [search] is looked for; [SearchField.AMOUNT] parses it with [AmountSearch].
 * @property from inclusive epoch millis, or null for no lower bound.
 * @property to inclusive epoch millis, or null for no upper bound.
 */
data class HistoryFilter(
    val search: String = "",
    val field: SearchField = SearchField.ALL,
    val apps: Set<SourceApp> = emptySet(),
    val from: Long? = null,
    val to: Long? = null,
)

/**
 * Turns what the user types in Amount search into an inclusive range in paise. Pure, unit-tested.
 *
 * - `500` (whole rupees): any ₹500.xx, because notifications sometimes carry paise.
 * - `499.50`: exactly ₹499.50.
 * - `100-500`, `100 to 500`, `₹1,000 – ₹2,000`: a range, either order.
 */
object AmountSearch {

    private val number = Regex("""^\d{1,9}(\.\d{1,2})?$""")
    private val separator = Regex("""\s*(?:-|–|—|\bto\b)\s*""", RegexOption.IGNORE_CASE)

    /** @return the range, or null if [text] isn't an amount or amount range. */
    fun parse(text: String): LongRange? {
        val cleaned = text
            .replace(",", "")
            .replace("₹", "")
            .replace(Regex("""\brs\.?""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split(separator).map { it.trim() }
        return when (parts.size) {
            1 -> bounds(parts[0])
            2 -> {
                val a = bounds(parts[0]) ?: return null
                val b = bounds(parts[1]) ?: return null
                minOf(a.first, b.first)..maxOf(a.last, b.last)
            }
            else -> null
        }
    }

    private fun bounds(part: String): LongRange? {
        if (!number.matches(part)) return null
        val paise = BigDecimal(part).movePointRight(2).toLong()
        return if ('.' in part) paise..paise else paise..(paise + 99)
    }
}

/** SQL parameters for a [HistoryFilter]. Pure, so the mapping is unit-tested. */
data class HistoryQuery(
    /** LIKE pattern for the text fields, or null for no text search. */
    val search: String?,
    val inName: Boolean,
    val inVpa: Boolean,
    val inUtr: Boolean,
    /** Match the rupee part of the amount as text (the "All" field: "500" finds ₹1,500 too). */
    val inAmountText: Boolean,
    val minPaise: Long,
    val maxPaise: Long,
    val allApps: Boolean,
    val apps: List<String>,
    val from: Long,
    val to: Long,
) {
    companion object {
        fun of(filter: HistoryFilter): HistoryQuery {
            val raw = filter.search.trim()
            val base = HistoryQuery(
                search = null,
                inName = false,
                inVpa = false,
                inUtr = false,
                inAmountText = false,
                minPaise = 0L,
                maxPaise = Long.MAX_VALUE,
                allApps = filter.apps.isEmpty(),
                apps = filter.apps.map { it.name }.sorted(),
                from = filter.from ?: 0L,
                to = filter.to ?: Long.MAX_VALUE,
            )
            if (filter.field == SearchField.AMOUNT) {
                if (raw.isEmpty()) return base
                // Not an amount: an impossible range, so the list shows "no results".
                val range = AmountSearch.parse(raw) ?: NO_AMOUNT
                return base.copy(minPaise = range.first, maxPaise = range.last)
            }
            // % and _ are LIKE wildcards; treat them as plain text by dropping them.
            val term = raw.replace("%", "").replace("_", "")
            if (term.isEmpty()) return base
            val all = filter.field == SearchField.ALL
            return base.copy(
                search = "%$term%",
                inName = all || filter.field == SearchField.NAME,
                inVpa = all || filter.field == SearchField.UPI_ID,
                inUtr = all || filter.field == SearchField.REFERENCE,
                inAmountText = all,
            )
        }

        private val NO_AMOUNT = 1L..0L
    }
}

/** Total received on one local day. */
data class DayTotal(val dayStart: Long, val total: java.math.BigDecimal)
