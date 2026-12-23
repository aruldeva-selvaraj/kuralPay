package com.kuralpay.core.billing

import android.content.Context
import android.content.pm.PackageManager
import com.kuralpay.BuildConfig
import com.kuralpay.core.time.TimeSource
import com.kuralpay.data.prefs.EntitlementStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Trial / Pro state for the announcer and the UI. */
@Singleton
class AccessRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: EntitlementStore,
    private val time: TimeSource,
) {
    /**
     * The trial starts when the app is first installed on the phone. Updates and "Clear data"
     * keep this time; only uninstalling (which also deletes all payment history) resets it.
     */
    private val trialStart: Long by lazy {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
        } catch (e: PackageManager.NameNotFoundException) {
            time.now()
        }
    }

    val access: Flow<AccessState> =
        if (paywallEnabled) {
            store.entitlement.map { AccessPolicy.state(time.now(), trialStart, it) }
        } else {
            flowOf(AccessState.Unlimited)
        }

    suspend fun current(): AccessState = access.first()

    companion object {
        /**
         * Only Play release builds are sold. Debug builds (different package name, not on Play)
         * and the sideloaded "full" flavor are never locked.
         */
        val paywallEnabled: Boolean = BuildConfig.PAYWALL && !BuildConfig.DEBUG
    }
}
