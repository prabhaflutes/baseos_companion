package com.baseos.companion.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.baseos.companion.data.api.AlertAppId
import com.baseos.companion.data.api.AppAlertRule
import com.baseos.companion.data.api.FilterMode
import com.baseos.companion.data.api.LastHandsetLocation
import com.baseos.companion.data.api.QuietHoursConfig
import com.baseos.companion.data.api.SpeedDialSlot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.baseOsDataStore: DataStore<Preferences> by preferencesDataStore(name = "baseos_companion_prefs")

data class StoredSettings(
    val host: String = "baseos.local",
    val mirrorPin: String = "",
    val demoMode: Boolean = true,
    val forwardAlerts: Boolean = true,
    val autoPauseOnCall: Boolean = true,
    val allowCustomT9Reply: Boolean = true,
    val quickReplies: List<String> = listOf("Ok", "Call me", "On my way", "Busy, talk later"),
    val quietHours: QuietHoursConfig = QuietHoursConfig(),
    val rules: List<AppAlertRule> = defaultRules(),
    val speedDial: List<SpeedDialSlot> = SpeedDialSlot.defaults(),
    val lastLocation: LastHandsetLocation = LastHandsetLocation()
) {
    companion object {
        fun defaultRules(): List<AppAlertRule> = listOf(
            AppAlertRule(
                appId = AlertAppId.WHATSAPP,
                enabled = true,
                mode = FilterMode.SELECTED_CONTACTS,
                vipContacts = listOf("Mum", "Dad", "Home", "Rohan"),
                muteGroupChats = true
            ),
            AppAlertRule(
                appId = AlertAppId.TELEGRAM,
                enabled = true,
                mode = FilterMode.ALL_CONTACTS,
                vipContacts = emptyList(),
                muteGroupChats = true
            ),
            AppAlertRule(
                appId = AlertAppId.INSTAGRAM,
                enabled = false,
                mode = FilterMode.SELECTED_CONTACTS,
                vipContacts = emptyList(),
                muteGroupChats = true
            ),
            AppAlertRule(
                appId = AlertAppId.OTP,
                enabled = true,
                mode = FilterMode.ALL_CONTACTS,
                vipContacts = emptyList(),
                muteGroupChats = false
            )
        )
    }
}

class CompanionPreferences(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object Keys {
        val HOST = stringPreferencesKey("host")
        val PIN = stringPreferencesKey("mirror_pin")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val FORWARD_ALERTS = booleanPreferencesKey("forward_alerts")
        val AUTO_PAUSE_CALL = booleanPreferencesKey("auto_pause_call")
        val ALLOW_T9_REPLY = booleanPreferencesKey("allow_t9_reply")
        val QUICK_REPLIES = stringPreferencesKey("quick_replies_json")
        val QUIET_HOURS = stringPreferencesKey("quiet_hours_json")
        val RULES = stringPreferencesKey("alert_rules_json")
        val SPEED_DIAL = stringPreferencesKey("speed_dial_json")
        val LAST_LOCATION = stringPreferencesKey("last_location_json")
    }

    val settingsFlow: Flow<StoredSettings> = context.baseOsDataStore.data.map { p ->
        StoredSettings(
            host = p[Keys.HOST] ?: "baseos.local",
            mirrorPin = p[Keys.PIN] ?: "",
            demoMode = p[Keys.DEMO_MODE] ?: true,
            forwardAlerts = p[Keys.FORWARD_ALERTS] ?: true,
            autoPauseOnCall = p[Keys.AUTO_PAUSE_CALL] ?: true,
            allowCustomT9Reply = p[Keys.ALLOW_T9_REPLY] ?: true,
            quickReplies = p[Keys.QUICK_REPLIES]?.let { decodeOrNull(it) }
                ?: listOf("Ok", "Call me", "On my way", "Busy, talk later"),
            quietHours = p[Keys.QUIET_HOURS]?.let { decodeOrNull(it) } ?: QuietHoursConfig(),
            rules = p[Keys.RULES]?.let { decodeOrNull(it) } ?: StoredSettings.defaultRules(),
            speedDial = p[Keys.SPEED_DIAL]?.let { decodeOrNull(it) } ?: SpeedDialSlot.defaults(),
            lastLocation = p[Keys.LAST_LOCATION]?.let { decodeOrNull(it) } ?: LastHandsetLocation()
        )
    }

    suspend fun setHost(host: String) {
        context.baseOsDataStore.edit { it[Keys.HOST] = host.trim() }
    }

    suspend fun setMirrorPin(pin: String) {
        context.baseOsDataStore.edit { it[Keys.PIN] = pin.trim().take(4) }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.baseOsDataStore.edit { it[Keys.DEMO_MODE] = enabled }
    }

    suspend fun setForwardAlerts(enabled: Boolean) {
        context.baseOsDataStore.edit { it[Keys.FORWARD_ALERTS] = enabled }
    }

    suspend fun setAutoPauseOnCall(enabled: Boolean) {
        context.baseOsDataStore.edit { it[Keys.AUTO_PAUSE_CALL] = enabled }
    }

    suspend fun setAllowCustomT9Reply(enabled: Boolean) {
        context.baseOsDataStore.edit { it[Keys.ALLOW_T9_REPLY] = enabled }
    }

    suspend fun setQuickReplies(replies: List<String>) {
        context.baseOsDataStore.edit { it[Keys.QUICK_REPLIES] = json.encodeToString(replies) }
    }

    suspend fun setQuietHours(config: QuietHoursConfig) {
        context.baseOsDataStore.edit { it[Keys.QUIET_HOURS] = json.encodeToString(config) }
    }

    suspend fun setRules(rules: List<AppAlertRule>) {
        context.baseOsDataStore.edit { it[Keys.RULES] = json.encodeToString(rules) }
    }

    suspend fun setSpeedDial(slots: List<SpeedDialSlot>) {
        context.baseOsDataStore.edit { it[Keys.SPEED_DIAL] = json.encodeToString(slots) }
    }

    suspend fun setLastLocation(loc: LastHandsetLocation) {
        context.baseOsDataStore.edit { it[Keys.LAST_LOCATION] = json.encodeToString(loc) }
    }

    private inline fun <reified T> decodeOrNull(raw: String): T? =
        runCatching { json.decodeFromString<T>(raw) }.getOrNull()
}
