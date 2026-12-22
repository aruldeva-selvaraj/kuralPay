package com.kuralpay.core.sms

import android.util.Log
import com.kuralpay.BuildConfig
import com.kuralpay.core.announcer.Announcer
import com.kuralpay.core.listener.NotificationTextExtractor
import com.kuralpay.core.parser.ParseResult
import com.kuralpay.core.parser.PaymentParser
import com.kuralpay.data.db.RawSampleDao
import com.kuralpay.data.db.RawSampleEntity
import com.kuralpay.data.prefs.SettingsRepository
import com.kuralpay.data.repo.PaymentRepository
import com.kuralpay.data.repo.RecordResult
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.SourceType
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

enum class SmsResult {
    /** SMS backup is off in Settings (or this build has no SMS support). */
    DISABLED,

    /** Not a bank sender ID: personal or unknown sender, ignored without reading the text. */
    NOT_BANK_SENDER,

    /** Bank SMS that isn't an incoming payment (debit, OTP, offer...). */
    NOT_PAYMENT,

    /** New payment: saved and sent to the announcer. */
    NEW,

    /** Same payment already known (usually from the UPI app's notification). */
    DUPLICATE,
}

/**
 * Bank-SMS pipeline: sender check -> parse -> dedup + save -> announce.
 * Lives in main so it's unit-testable; only the "full" flavor's SmsReceiver calls it.
 */
@Singleton
class SmsProcessor @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val parser: PaymentParser,
    private val paymentRepository: PaymentRepository,
    private val announcer: Announcer,
    private val rawSampleDao: RawSampleDao,
) {

    /** @param force process even when SMS backup is off (Debug screen simulation). */
    suspend fun process(sender: String, body: String, receivedAt: Long, force: Boolean = false): SmsResult {
        val settings = settingsRepository.settings.first()
        if (!force && !(BuildConfig.SMS_SUPPORTED && settings.smsBackupEnabled)) return SmsResult.DISABLED

        // Checked BEFORE reading the body: personal messages are never parsed or stored.
        if (!parser.isBankSender(sender)) return SmsResult.NOT_BANK_SENDER

        val text = NotificationTextExtractor.normalize(body)
        if (settings.logOnlyMode) {
            rawSampleDao.insertAndTrim(
                RawSampleEntity(
                    packageName = PaymentParser.SMS_KEY,
                    channelId = sender,
                    category = null,
                    title = null,
                    text = text,
                    postedAt = receivedAt,
                ),
            )
        }

        val result = parser.parse(PaymentParser.SMS_KEY, text)
        if (BuildConfig.DEBUG) Log.d(TAG, "SMS parse: $result")
        if (result !is ParseResult.Credit) return SmsResult.NOT_PAYMENT

        val payment = result.payment.toPayment(
            sourceApp = SourceApp.BANK_SMS,
            sourceType = SourceType.SMS,
            rawText = text,
            timestamp = receivedAt,
        )
        return when (val record = paymentRepository.record(payment)) {
            is RecordResult.New -> {
                announcer.announce(record.payment)
                SmsResult.NEW
            }
            is RecordResult.Duplicate -> SmsResult.DUPLICATE
        }
    }

    private companion object {
        const val TAG = "KuralSms"
    }
}
