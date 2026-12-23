package com.kuralpay.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kuralpay.domain.Payment
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * A stored payment. Amounts are kept as whole paise (Long) so SQL sums are exact.
 * Enums are stored by name; unknown names map to OTHER/NOTIFICATION when read.
 *
 * Keep in sync with [KuralMigrations.MIGRATION_1_2] and [KuralMigrations.MIGRATION_2_3].
 */
@Entity(
    tableName = "payments",
    indices = [
        Index("timestamp"),
        Index("utr"),
        Index(value = ["amountPaise", "timestamp"]),
    ],
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountPaise: Long,
    val senderName: String?,
    val senderVpa: String?,
    val utr: String?,
    val sourceApp: String,
    val sourceType: String,
    val rawText: String,
    val timestamp: Long,
    val announced: Boolean,
    /** Added in v3; null for SMS and for payments saved before v3. */
    val sourcePackage: String? = null,
)

/** Learned "UPI ID -> display name" pairs, used to name payers that arrive with only a VPA. */
@Entity(tableName = "vpa_name_cache")
data class VpaNameEntity(
    @PrimaryKey val vpa: String,
    val name: String,
    val updatedAt: Long,
)

/** Row shape for the today-summary query. */
data class SummaryRow(
    val totalPaise: Long,
    val count: Int,
)

fun BigDecimal.toPaise(): Long = setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()

fun paiseToRupees(paise: Long): BigDecimal = BigDecimal.valueOf(paise, 2)

fun PaymentEntity.toDomain() = Payment(
    id = id,
    amount = paiseToRupees(amountPaise),
    senderName = senderName,
    senderVpa = senderVpa,
    utr = utr,
    sourceApp = SourceApp.entries.firstOrNull { it.name == sourceApp } ?: SourceApp.OTHER,
    sourceType = SourceType.entries.firstOrNull { it.name == sourceType } ?: SourceType.NOTIFICATION,
    rawText = rawText,
    timestamp = timestamp,
    announced = announced,
    sourcePackage = sourcePackage,
)

fun Payment.toEntity() = PaymentEntity(
    id = id,
    amountPaise = amount.toPaise(),
    senderName = senderName,
    senderVpa = senderVpa,
    utr = utr,
    sourceApp = sourceApp.name,
    sourceType = sourceType.name,
    rawText = rawText,
    timestamp = timestamp,
    announced = announced,
    sourcePackage = sourcePackage,
)
