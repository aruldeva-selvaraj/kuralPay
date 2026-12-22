package com.kuralpay.core.listener

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.kuralpay.core.di.ApplicationScope
import com.kuralpay.core.di.IoDispatcher
import com.kuralpay.data.prefs.ListenerHealthStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Receives every notification posted on the device once the user grants
 * notification access, and hands allowlisted ones to [NotificationProcessor].
 *
 * The system binds this service itself; it keeps running while the app's UI is closed.
 * Work runs on the app-wide scope so it isn't cancelled if this instance is unbound.
 */
@AndroidEntryPoint
class KuralNotificationListener : NotificationListenerService() {

    @Inject lateinit var processor: NotificationProcessor
    @Inject lateinit var healthStore: ListenerHealthStore
    @Inject lateinit var liveState: ListenerLiveState

    @Inject @field:ApplicationScope
    lateinit var appScope: CoroutineScope

    @Inject @field:IoDispatcher
    lateinit var ioDispatcher: CoroutineDispatcher

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "Listener connected")
        liveState.set(true)
        appScope.launch(ioDispatcher) { healthStore.markConnected(System.currentTimeMillis()) }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.w(TAG, "Listener disconnected; requesting rebind")
        liveState.set(false)
        appScope.launch(ioDispatcher) { healthStore.markDisconnected(System.currentTimeMillis()) }
        NotificationAccess.requestRebind(this)
    }

    override fun onDestroy() {
        liveState.set(false)
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        // Copy the data on the binder thread (cheap); do the real work off it.
        val snapshot = try {
            SnapshotFactory.from(sbn)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not read notification from ${sbn.packageName}", e)
            return
        }
        appScope.launch(ioDispatcher) {
            try {
                processor.process(snapshot)
            } catch (e: Exception) {
                // Never let one bad notification take down the listener.
                Log.e(TAG, "Failed to process notification from ${snapshot.packageName}", e)
            }
        }
    }

    private companion object {
        const val TAG = "KuralListener"
    }
}
