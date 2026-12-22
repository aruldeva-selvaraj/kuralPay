package com.kuralpay.core.debug

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kuralpay.R
import com.kuralpay.core.listener.NotificationFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug-only: posts a fake "payment received" notification from Kural Pay itself,
 * on [NotificationFilter.DEBUG_CHANNEL_ID]. Debug builds let the listener accept these,
 * so the whole pipeline can be tested without sending real money.
 */
@Singleton
class TestNotificationPoster @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val counter = AtomicInteger(0)

    /** Wording modelled on real UPI app notifications. Deliberately not translated. */
    private val samples = listOf(
        "₹1 received" to "Ramesh Kumar paid you ₹1.00",
        "Money received" to "Received ₹250 from SURESH S",
        "Payment received" to "You received ₹1,250.50 from Priya Lakshmi",
        "Money received" to "₹99 received from Arun via UPI. UPI Ref No 412345678901",
        // Must NOT be announced: checks that reject rules work end to end.
        "Payment successful" to "You paid ₹500 to Ramesh Kumar",
    )

    fun canPost(): Boolean {
        val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** @return false if notifications are blocked for the app. */
    @SuppressLint("MissingPermission") // Checked in canPost().
    fun post(): Boolean {
        if (!canPost()) return false
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(
                NotificationFilter.DEBUG_CHANNEL_ID,
                NotificationManagerCompat.IMPORTANCE_DEFAULT,
            )
                .setName(context.getString(R.string.debug_test_channel_name))
                .build(),
        )

        val index = counter.getAndIncrement()
        val (title, text) = samples[index % samples.size]
        val notification = NotificationCompat.Builder(context, NotificationFilter.DEBUG_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_kural)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()

        return try {
            manager.notify(NOTIFICATION_ID_BASE + index, notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    private companion object {
        const val NOTIFICATION_ID_BASE = 90_000
    }
}
