package com.kuralpay.domain

/**
 * History screen filter.
 * @property from inclusive epoch millis, or null for no lower bound.
 * @property to inclusive epoch millis, or null for no upper bound.
 */
data class HistoryFilter(
    val search: String = "",
    val apps: Set<SourceApp> = emptySet(),
    val from: Long? = null,
    val to: Long? = null,
)

/** SQL parameters for a [HistoryFilter]. Pure, so the mapping is unit-tested. */
data class HistoryQuery(
    val search: String?,
    val allApps: Boolean,
    val apps: List<String>,
    val from: Long,
    val to: Long,
) {
    companion object {
        fun of(filter: HistoryFilter): HistoryQuery {
            val term = filter.search.trim()
                // % and _ are LIKE wildcards; treat them as plain text by dropping them.
                .replace("%", "")
                .replace("_", "")
            return HistoryQuery(
                search = term.takeIf { it.isNotEmpty() }?.let { "%$it%" },
                allApps = filter.apps.isEmpty(),
                apps = filter.apps.map { it.name }.sorted(),
                from = filter.from ?: 0L,
                to = filter.to ?: Long.MAX_VALUE,
            )
        }
    }
}

/** Total received on one local day. */
data class DayTotal(val dayStart: Long, val total: java.math.BigDecimal)
