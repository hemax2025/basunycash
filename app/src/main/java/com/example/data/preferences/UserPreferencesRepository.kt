package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "payment_tracker_prefs")

data class AppPreferences(
    val privacyConsentAccepted: Boolean = false,
    val keepAliveServiceEnabled: Boolean = true,
    val heartbeatEnabled: Boolean = true,
    val monitorIncomingOnly: Boolean = true,
    val aiParserEnabled: Boolean = true,
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val PRIVACY_CONSENT = booleanPreferencesKey("privacy_consent_accepted")
        val KEEP_ALIVE_SERVICE = booleanPreferencesKey("keep_alive_service_enabled")
        val HEARTBEAT_ENABLED = booleanPreferencesKey("heartbeat_enabled")
        val MONITOR_INCOMING_ONLY = booleanPreferencesKey("monitor_incoming_only")
        val AI_PARSER_ENABLED = booleanPreferencesKey("ai_parser_enabled")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            privacyConsentAccepted = prefs[Keys.PRIVACY_CONSENT] ?: false,
            keepAliveServiceEnabled = prefs[Keys.KEEP_ALIVE_SERVICE] ?: true,
            heartbeatEnabled = prefs[Keys.HEARTBEAT_ENABLED] ?: true,
            monitorIncomingOnly = prefs[Keys.MONITOR_INCOMING_ONLY] ?: true,
            aiParserEnabled = prefs[Keys.AI_PARSER_ENABLED] ?: true,
        )
    }

    suspend fun setPrivacyConsentAccepted(accepted: Boolean) {
        context.dataStore.edit { it[Keys.PRIVACY_CONSENT] = accepted }
    }

    suspend fun setKeepAliveEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_ALIVE_SERVICE] = enabled }
    }

    suspend fun setHeartbeatEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HEARTBEAT_ENABLED] = enabled }
    }

    suspend fun setMonitorIncomingOnly(incomingOnly: Boolean) {
        context.dataStore.edit { it[Keys.MONITOR_INCOMING_ONLY] = incomingOnly }
    }

    suspend fun setAiParserEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AI_PARSER_ENABLED] = enabled }
    }
}
