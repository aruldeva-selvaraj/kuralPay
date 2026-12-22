package com.kuralpay.core.listener

import android.content.Context
import com.kuralpay.data.prefs.ListenerHealthData
import com.kuralpay.data.prefs.ListenerHealthStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

enum class ListenerStatus {
    /** Access granted and the system has bound our listener. */
    ACTIVE,

    /** Access granted but the listener isn't bound (killed by the OS or OEM battery manager). */
    DISCONNECTED,

    /** The user hasn't granted notification access. */
    NO_PERMISSION,
}

data class ListenerHealth(
    val status: ListenerStatus,
    val lastConnectedAt: Long? = null,
    val lastEventAt: Long? = null,
) {
    companion object {
        fun resolve(permissionGranted: Boolean, liveConnected: Boolean, data: ListenerHealthData): ListenerHealth =
            ListenerHealth(
                status = when {
                    !permissionGranted -> ListenerStatus.NO_PERMISSION
                    liveConnected -> ListenerStatus.ACTIVE
                    else -> ListenerStatus.DISCONNECTED
                },
                lastConnectedAt = data.lastConnectedAt,
                lastEventAt = data.lastEventAt,
            )
    }
}

/**
 * Combines the notification-access permission (which can only be polled, so call
 * [refresh] on resume), the live in-process connection flag, and persisted timestamps.
 */
@Singleton
class ListenerHealthMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
    store: ListenerHealthStore,
    private val liveState: ListenerLiveState,
) {
    private val permissionGranted = MutableStateFlow(NotificationAccess.isGranted(context))

    val health: Flow<ListenerHealth> =
        combine(permissionGranted, liveState.connected, store.health) { granted, live, data ->
            ListenerHealth.resolve(granted, live, data)
        }

    /** Re-polls the permission and, if access is on but we're not bound, nudges the system to rebind. */
    fun refresh() {
        val granted = NotificationAccess.isGranted(context)
        permissionGranted.value = granted
        if (granted && !liveState.connected.value) reconnect()
    }

    fun reconnect() {
        NotificationAccess.requestRebind(context)
    }
}
