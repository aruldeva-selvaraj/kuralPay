package com.kuralpay.core.listener

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory "is the listener bound right now" flag, set by [KuralNotificationListener].
 *
 * The listener runs in the app's own process, so this is the ground truth for the
 * current process. A persisted flag would go stale after a reboot or process death
 * and claim "listening" when nothing is.
 */
@Singleton
class ListenerLiveState @Inject constructor() {
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    fun set(connected: Boolean) {
        _connected.value = connected
    }
}
