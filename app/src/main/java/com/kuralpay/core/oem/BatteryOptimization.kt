package com.kuralpay.core.oem

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import com.kuralpay.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Android's own battery optimization ("Doze" exemption). */
object BatteryOptimization {

    fun isIgnoring(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * Sends the user to turn off battery optimization for Kural Pay.
     *
     * - "full" flavor: the one-tap system dialog (needs REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).
     * - "play" flavor: that permission is Play-restricted, so it isn't declared; the user is sent
     *   to the battery-optimization list instead, which needs no permission.
     * Both fall back to Kural Pay's App info page.
     */
    @SuppressLint("BatteryLife")
    fun request(context: Context) {
        val appDetails = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        )
        val intents = buildList {
            if (BuildConfig.BATTERY_EXEMPTION_DIALOG) {
                add(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
            }
            add(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            add(appDetails)
        }
        for (intent in intents) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (e: ActivityNotFoundException) {
                Log.w("KuralBattery", "No activity for ${intent.action}", e)
            } catch (e: SecurityException) {
                Log.w("KuralBattery", "Not allowed: ${intent.action}", e)
            }
        }
    }
}

/** Pollable system state that can't be observed directly; call [refresh] on resume. */
@Singleton
class SystemChecks @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val _batteryUnrestricted = MutableStateFlow(BatteryOptimization.isIgnoring(context))
    val batteryUnrestricted: StateFlow<Boolean> = _batteryUnrestricted.asStateFlow()

    fun refresh() {
        _batteryUnrestricted.value = BatteryOptimization.isIgnoring(context)
    }
}
