package com.kuralpay.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Persisted listener lifecycle facts, written by the listener service. */
data class ListenerHealthData(
    val connected: Boolean = false,
    val lastConnectedAt: Long? = null,
    val lastDisconnectedAt: Long? = null,
    val lastEventAt: Long? = null,
)

@Singleton
class ListenerHealthStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    val health: Flow<ListenerHealthData> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map {
            ListenerHealthData(
                connected = it[CONNECTED] ?: false,
                lastConnectedAt = it[LAST_CONNECTED],
                lastDisconnectedAt = it[LAST_DISCONNECTED],
                lastEventAt = it[LAST_EVENT],
            )
        }
        .distinctUntilChanged()

    suspend fun markConnected(now: Long) {
        dataStore.edit {
            it[CONNECTED] = true
            it[LAST_CONNECTED] = now
        }
    }

    suspend fun markDisconnected(now: Long) {
        dataStore.edit {
            it[CONNECTED] = false
            it[LAST_DISCONNECTED] = now
        }
    }

    suspend fun markEvent(now: Long) {
        dataStore.edit { it[LAST_EVENT] = now }
    }

    private companion object {
        val CONNECTED = booleanPreferencesKey("listener_connected")
        val LAST_CONNECTED = longPreferencesKey("listener_last_connected_at")
        val LAST_DISCONNECTED = longPreferencesKey("listener_last_disconnected_at")
        val LAST_EVENT = longPreferencesKey("listener_last_event_at")
    }
}
