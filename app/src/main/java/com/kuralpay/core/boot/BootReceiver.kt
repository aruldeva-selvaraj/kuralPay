package com.kuralpay.core.boot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.kuralpay.core.announcer.Announcer
import com.kuralpay.core.di.ApplicationScope
import com.kuralpay.core.listener.NotificationAccess
import com.kuralpay.core.status.StatusNotifier
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * After a reboot or an app update: ask the system to (re)bind the listener, warm up
 * text-to-speech so the first announcement isn't delayed, and restore the status notification.
 *
 * Uses a Hilt EntryPoint rather than @AndroidEntryPoint: field injection in receivers relies
 * on calling the abstract super.onReceive(), which Kotlin rejects.
 */
class BootReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun announcer(): Announcer
        fun statusNotifier(): StatusNotifier

        @ApplicationScope
        fun appScope(): CoroutineScope
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        Log.i(TAG, "Received ${intent.action}")
        val deps = EntryPointAccessors.fromApplication(context.applicationContext, Deps::class.java)

        NotificationAccess.requestRebind(context)
        deps.statusNotifier().start()

        val pending = goAsync()
        deps.appScope().launch {
            try {
                withTimeoutOrNull(WARMUP_TIMEOUT_MS) { deps.announcer().checkVoice() }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "KuralBoot"
        const val WARMUP_TIMEOUT_MS = 8_000L // stay well inside the ~10 s broadcast limit
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON", // some OEMs' fast boot
        )
    }
}
