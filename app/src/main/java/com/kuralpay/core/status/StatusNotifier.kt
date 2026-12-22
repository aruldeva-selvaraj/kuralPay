package com.kuralpay.core.status

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kuralpay.R
import com.kuralpay.app.MainActivity
import com.kuralpay.core.di.ApplicationScope
import com.kuralpay.core.listener.ListenerHealthMonitor
import com.kuralpay.core.listener.ListenerStatus
import com.kuralpay.data.prefs.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Optional low-priority "Kural Pay is listening" notification (Settings > Reliability).
 *
 * It makes the listener's state visible at a glance: if the OS kills Kural Pay, the text
 * changes to "Stopped listening — tap to fix". It's a plain ongoing notification, not a
 * foreground service: the system already keeps the bound listener alive, and a foreground
 * service would need a special-use type declaration on Android 14+.
 */
@Singleton
class StatusNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val healthMonitor: ListenerHealthMonitor,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val started = AtomicBoolean(false)
    private val manager = NotificationManagerCompat.from(context)

    /** Starts mirroring settings + listener health into the notification. Idempotent. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            combine(
                settingsRepository.settings.map { it.statusNotificationEnabled }.distinctUntilChanged(),
                healthMonitor.health.map { it.status }.distinctUntilChanged(),
            ) { enabled, status -> enabled to status }
                .collect { (enabled, status) -> if (enabled) show(status) else hide() }
        }
    }

    @SuppressLint("MissingPermission") // Checked in canPost().
    private fun show(status: ListenerStatus) {
        if (!canPost()) return
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_MIN)
                .setName(context.getString(R.string.status_channel_name))
                .setShowBadge(false)
                .build(),
        )
        val text = when (status) {
            ListenerStatus.ACTIVE -> R.string.status_listening
            ListenerStatus.DISCONNECTED -> R.string.status_stopped
            ListenerStatus.NO_PERMISSION -> R.string.status_no_access
        }
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_kural)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openApp)
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // Permission revoked between check and post.
        }
    }

    private fun hide() = manager.cancel(NOTIFICATION_ID)

    fun canPost(): Boolean {
        val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permissionOk && manager.areNotificationsEnabled()
    }

    private companion object {
        const val CHANNEL_ID = "kural_status"
        const val NOTIFICATION_ID = 1
    }
}
