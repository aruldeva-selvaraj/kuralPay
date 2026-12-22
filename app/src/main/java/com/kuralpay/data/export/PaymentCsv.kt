package com.kuralpay.data.export

import android.content.Context
import android.net.Uri
import com.kuralpay.core.di.IoDispatcher
import com.kuralpay.data.repo.PaymentRepository
import com.kuralpay.domain.HistoryFilter
import com.kuralpay.domain.Payment
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.Writer
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/** Pure CSV formatting (RFC 4180), unit-tested. */
object PaymentCsv {

    val HEADER = listOf("Date", "Time", "Amount (INR)", "Sender", "UPI ID", "UPI Ref (UTR)", "App", "Source", "Announced")

    fun write(payments: List<Payment>, out: Writer, timeZone: TimeZone = TimeZone.getDefault()) {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { this.timeZone = timeZone }
        val time = SimpleDateFormat("HH:mm:ss", Locale.ROOT).apply { this.timeZone = timeZone }
        out.write("﻿") // BOM so Excel opens Tamil/Hindi names as UTF-8
        out.write(HEADER.joinToString(",") { escape(it) })
        out.write("\r\n")
        for (p in payments) {
            val at = Date(p.timestamp)
            val row = listOf(
                date.format(at),
                time.format(at),
                p.amount.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                p.senderName.orEmpty(),
                p.senderVpa.orEmpty(),
                p.utr.orEmpty(),
                p.sourceApp.displayName,
                p.sourceType.name,
                if (p.announced) "yes" else "no",
            )
            out.write(row.joinToString(",") { escape(it) })
            out.write("\r\n")
        }
    }

    /**
     * Quotes fields containing comma, quote or newline. Fields starting with = + - @
     * (sender names come from notifications) get a leading apostrophe so spreadsheets
     * don't execute them as formulas.
     */
    fun escape(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in "=+-@\t\r") "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else {
            safe
        }
    }
}

/** Writes the payments matching a History filter to a user-chosen document. */
@Singleton
class PaymentCsvExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: PaymentRepository,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    /** @return number of payments written. */
    suspend fun export(uri: Uri, filter: HistoryFilter): Int = withContext(io) {
        val payments = repository.historyList(filter)
        val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("Cannot open $uri for writing")
        stream.bufferedWriter(Charsets.UTF_8).use { PaymentCsv.write(payments, it) }
        payments.size
    }
}
