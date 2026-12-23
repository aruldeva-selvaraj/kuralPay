package com.kuralpay.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Kural Pay's on-device database.
 *
 * v1 (Phase 2): raw_samples.
 * v2 (Phase 4): payments, vpa_name_cache.
 * v3: payments.sourcePackage (for the app icon next to each payment).
 */
@Database(
    entities = [RawSampleEntity::class, PaymentEntity::class, VpaNameEntity::class],
    version = 3,
    exportSchema = true,
)
abstract class KuralDatabase : RoomDatabase() {
    abstract fun rawSampleDao(): RawSampleDao
    abstract fun paymentDao(): PaymentDao
    abstract fun vpaNameDao(): VpaNameDao

    companion object {
        const val NAME = "kural_pay.db"
    }
}

/**
 * Hand-written migrations. The SQL must match what Room generates for the entities
 * exactly (column names, types, nullability, index names), or Room fails validation on open.
 */
object KuralMigrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `payments` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`amountPaise` INTEGER NOT NULL, " +
                    "`senderName` TEXT, " +
                    "`senderVpa` TEXT, " +
                    "`utr` TEXT, " +
                    "`sourceApp` TEXT NOT NULL, " +
                    "`sourceType` TEXT NOT NULL, " +
                    "`rawText` TEXT NOT NULL, " +
                    "`timestamp` INTEGER NOT NULL, " +
                    "`announced` INTEGER NOT NULL)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_timestamp` ON `payments` (`timestamp`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_utr` ON `payments` (`utr`)")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_payments_amountPaise_timestamp` " +
                    "ON `payments` (`amountPaise`, `timestamp`)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `vpa_name_cache` (" +
                    "`vpa` TEXT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`vpa`))",
            )
        }
    }

    /** Nullable column without a default, matching Room's schema for `sourcePackage: String?`. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `payments` ADD COLUMN `sourcePackage` TEXT")
        }
    }

    val ALL = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
