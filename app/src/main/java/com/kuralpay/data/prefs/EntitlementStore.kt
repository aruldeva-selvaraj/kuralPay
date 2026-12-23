package com.kuralpay.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import com.kuralpay.core.billing.Entitlement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Caches the last purchase state Play confirmed, in the same private DataStore as the settings
 * (excluded from backup). Lets announcements keep working when Play can't be reached.
 */
@Singleton
class EntitlementStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val entitlement: Flow<Entitlement?> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            val verifiedAt = prefs[VERIFIED_AT] ?: return@map null
            Entitlement(
                pro = prefs[PRO] ?: false,
                lifetime = prefs[LIFETIME] ?: false,
                pending = prefs[PENDING] ?: false,
                verifiedAt = verifiedAt,
            )
        }

    suspend fun save(value: Entitlement) {
        dataStore.edit {
            it[PRO] = value.pro
            it[LIFETIME] = value.lifetime
            it[PENDING] = value.pending
            it[VERIFIED_AT] = value.verifiedAt
        }
    }

    private companion object {
        val PRO = booleanPreferencesKey("pro_active")
        val LIFETIME = booleanPreferencesKey("pro_lifetime")
        val PENDING = booleanPreferencesKey("pro_pending")
        val VERIFIED_AT = longPreferencesKey("pro_verified_at")
    }
}
