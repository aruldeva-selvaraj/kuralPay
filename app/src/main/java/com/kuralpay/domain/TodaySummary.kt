package com.kuralpay.domain

import java.math.BigDecimal

/** Aggregated totals for the Dashboard header. */
data class TodaySummary(
    val total: BigDecimal = BigDecimal.ZERO,
    val count: Int = 0,
)
