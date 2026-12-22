package com.kuralpay.core.oem

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.annotation.StringRes
import com.kuralpay.R

/**
 * Phone makers whose custom Android builds kill background apps unless the user
 * whitelists them ("Autostart", "Background activity", "Never sleeping apps").
 *
 * @property stepsRes step-by-step instructions for that skin.
 * @property components their autostart/battery screens, tried in order. These are not
 *   public APIs and move between OS versions; [OemAutostart.open] falls back to App info.
 */
enum class OemBrand(@StringRes val stepsRes: Int, val components: List<Pair<String, String>>) {
    XIAOMI(
        R.string.autostart_steps_xiaomi,
        listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
        ),
    ),
    OPPO(
        R.string.autostart_steps_oppo,
        listOf(
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
        ),
    ),
    VIVO(
        R.string.autostart_steps_vivo,
        listOf(
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
        ),
    ),
    SAMSUNG(
        R.string.autostart_steps_samsung,
        listOf(
            "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
            "com.samsung.android.sm" to "com.samsung.android.sm.ui.battery.BatteryActivity",
        ),
    ),
    HUAWEI(
        R.string.autostart_steps_huawei,
        listOf(
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
        ),
    ),
    OTHER(R.string.autostart_steps_generic, emptyList()),
}

object OemAutostart {

    private const val TAG = "KuralOem"

    /** Maps Build.MANUFACTURER / Build.BRAND to a skin family. Pure, unit-tested. */
    fun detect(manufacturer: String, brand: String): OemBrand {
        val ids = setOf(manufacturer.lowercase().trim(), brand.lowercase().trim())
        fun any(vararg names: String) = names.any { it in ids }
        return when {
            any("xiaomi", "redmi", "poco") -> OemBrand.XIAOMI
            any("oppo", "realme", "oneplus") -> OemBrand.OPPO
            any("vivo", "iqoo") -> OemBrand.VIVO
            any("samsung") -> OemBrand.SAMSUNG
            any("huawei", "honor") -> OemBrand.HUAWEI
            else -> OemBrand.OTHER
        }
    }

    fun current(): OemBrand = detect(Build.MANUFACTURER.orEmpty(), Build.BRAND.orEmpty())

    /** "Xiaomi", "Samsung"… for dialog titles. */
    fun deviceMakerName(): String =
        Build.MANUFACTURER.orEmpty().replaceFirstChar { it.titlecase() }.ifBlank { "Android" }

    /** Opens the maker's autostart screen if it exists, else this app's App info page. */
    fun open(context: Context, brand: OemBrand = current()) {
        val candidates = brand.components.map { (pkg, cls) -> Intent().setComponent(ComponentName(pkg, cls)) } +
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        for (intent in candidates) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (e: ActivityNotFoundException) {
                Log.d(TAG, "Not available: ${intent.component ?: intent.action}")
            } catch (e: SecurityException) {
                Log.d(TAG, "Not exported: ${intent.component}")
            }
        }
    }
}
