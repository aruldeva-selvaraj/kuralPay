package com.kuralpay.core.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.kuralpay.core.di.ApplicationScope
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * "full" flavor only: receives incoming SMS and hands them to [SmsProcessor], which
 * ignores everything unless SMS backup is enabled and the sender is a bank ID.
 */
class SmsReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun smsProcessor(): SmsProcessor

        @ApplicationScope
        fun appScope(): CoroutineScope
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        // A long SMS arrives as several parts from the same sender; join them in order.
        val bySender = messages
            .filter { it.originatingAddress != null }
            .groupBy { it.originatingAddress!! }
            .mapValues { (_, parts) -> parts.joinToString("") { it.messageBody.orEmpty() } }
        if (bySender.isEmpty()) return

        val deps = EntryPointAccessors.fromApplication(context.applicationContext, Deps::class.java)
        val receivedAt = System.currentTimeMillis()
        val pending = goAsync()
        deps.appScope().launch {
            try {
                withTimeoutOrNull(PROCESS_TIMEOUT_MS) {
                    bySender.forEach { (sender, body) ->
                        val result = deps.smsProcessor().process(sender, body, receivedAt)
                        Log.d(TAG, "SMS from a sender: $result")
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "KuralSms"
        const val PROCESS_TIMEOUT_MS = 8_000L
    }
}
