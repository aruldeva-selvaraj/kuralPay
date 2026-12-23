package com.kuralpay.core.listener

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.core.app.NotificationManagerCompat

/** Helpers for the "Notification access" special permission. */
object NotificationAccess {

    private const val TAG = "KuralAccess"

    fun isGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /**
     * Opens the system screen where the user enables Kural Pay's listener.
     * On Android 11+ it tries the per-app detail page first, which some OEM builds lack.
     */
    fun openSettings(context: Context) {
        val component = ComponentName(context, KuralNotificationListener::class.java)
        val intents = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString()),
                )
            }
            add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in intents) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No activity for ${intent.action}", e)
            }
        }
    }

    /**
     * True when Android may grey out the notification-access switch as a "Restricted setting".
     * Android 13+ does this for apps installed from a file (WhatsApp, browser, Files app)
     * instead of an app store; the user must first tap App info › ⋮ › "Allow restricted
     * settings". Play Store installs are never restricted.
     */
    fun mayBeRestricted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val installer = try {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
        return installer != PLAY_STORE_PACKAGE
    }

    /** Opens Kural Pay's own App info page (where "Allow restricted settings" lives). */
    fun openAppInfo(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No App info screen", e)
        }
    }

    private const val PLAY_STORE_PACKAGE = "com.android.vending"

    /** Asks the system to re-bind the listener after it was disconnected. */
    fun requestRebind(context: Context) {
        try {
            NotificationListenerService.requestRebind(
                ComponentName(context, KuralNotificationListener::class.java),
            )
        } catch (e: RuntimeException) {
            // Thrown when access isn't granted; nothing to rebind.
            Log.w(TAG, "requestRebind failed", e)
        }
    }
}
