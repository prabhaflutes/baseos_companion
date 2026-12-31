package com.baseos.companion.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.baseos.companion.data.api.AlarmItem
import com.baseos.companion.data.api.AlertAppId
import com.baseos.companion.data.api.AppAlertRule
import com.baseos.companion.data.api.AudioWorkbenchState
import com.baseos.companion.data.api.FilterMode
import com.baseos.companion.data.api.HardwareControlsState
import com.baseos.companion.data.api.KeyMacro
import com.baseos.companion.data.api.KeywordFilterRule
import com.baseos.companion.data.api.LastHandsetLocation
import com.baseos.companion.data.api.OfflineMapPack
import com.baseos.companion.data.api.QuietHoursConfig
import com.baseos.companion.data.api.SavedMapPin
import com.baseos.companion.data.api.SosConfig
import com.baseos.companion.data.api.SpeedDialSlot
import com.baseos.companion.data.api.VachikaConfigBackup
import com.baseos.companion.data.api.WifiProfile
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
    val dedupAlerts: Boolean = true,
    val quickReplies: List<String> = listOf("Ok", "Call me", "On my way", "Busy, talk later"),
    val quietHours: QuietHoursConfig = QuietHoursConfig(),
    val rules: List<AppAlertRule> = defaultRules(),
    val keywordRules: List<KeywordFilterRule> = KeywordFilterRule.defaults(),
    val speedDial: List<SpeedDialSlot> = SpeedDialSlot.defaults(),
    val macros: List<KeyMacro> = KeyMacro.defaults(),
    val alarms: List<AlarmItem> = AlarmItem.defaults(),
    val sosConfig: SosConfig = SosConfig(),
    val wifiVault: List<WifiProfile> = defaultWifiVault(),
    val hardwareControls: HardwareControlsState = HardwareControlsState(),
    val audioConfig: AudioWorkbenchState = AudioWorkbenchState(),
    val savedPins: List<SavedMapPin> = SavedMapPin.defaults(),
    val offlinePacks: List<OfflineMapPack> = emptyList(),
    val memoTranscripts: Map<String, String> = emptyMap(),
    val lastLocation: LastHandsetLocation = LastHandsetLocation()
) {
    companion object {
        fun defaultRules(): List<AppAlertRule> = listOf(
            AppAlertRule(AlertAppId.WHATSAPP, true, FilterMode.SELECTED_CONTACTS, listOf("Mum", "Dad", "Home", "Rohan"), true, 6),
            AppAlertRule(AlertAppId.TELEGRAM, true, FilterMode.ALL_CONTACTS, emptyList(), true, 6),
            AppAlertRule(AlertAppId.INSTAGRAM, false, FilterMode.SELECTED_CONTACTS, emptyList(), true, 4),
            AppAlertRule(AlertAppId.SMS, true, FilterMode.ALL_CONTACTS, emptyList(), false, 6),
            AppAlertRule(AlertAppId.OTP, true, FilterMode.ALL_CONTACTS, emptyList(), false, 15)
        )

        fun defaultWifiVault(): List<WifiProfile> = listOf(
            WifiProfile("wifi-hotspot", "Phone Hotspot", "", captivePortalHint = false),
            WifiProfile("wifi-home", "Home Wi-Fi", "", captivePortalHint = false)
        )
    }
}

class CompanionPreferences(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    private object Keys {
        val HOST = stringPreferencesKey("host")
        val PIN = stringPreferencesKey("mirror_pin")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val FORWARD_ALERTS = booleanPreferencesKey("forward_alerts")
        val AUTO_PAUSE_CALL = booleanPreferencesKey("auto_pause_call")
        val ALLOW_T9_REPLY = booleanPreferencesKey("allow_t9_reply")
        val DEDUP_ALERTS = booleanPreferencesKey("dedup_alerts")
        val QUICK_REPLIES = stringPreferencesKey("quick_replies_json")
        val QUIET_HOURS = stringPreferencesKey("quiet_hours_json")
        val RULES = stringPreferencesKey("alert_rules_json")
        val KEYWORD_RULES = stringPreferencesKey("keyword_rules_json")
        val SPEED_DIAL = stringPreferencesKey("speed_dial_json")
        val MACROS = stringPreferencesKey("macros_json")
        val ALARMS = stringPreferencesKey("alarms_json")
        val SOS_CONFIG = stringPreferencesKey("sos_config_json")
        val WIFI_VAULT = stringPreferencesKey("wifi_vault_json")
        val HARDWARE = stringPreferencesKey("hardware_json")
        val AUDIO = stringPreferencesKey("audio_json")
        val SAVED_PINS = stringPreferencesKey("saved_pins_json")
        val OFFLINE_PACKS = stringPreferencesKey("offline_packs_json")
        val MEMO_TRANSCRIPTS = stringPreferencesKey("memo_transcripts_json")
        val LAST_LOCATION = stringPreferencesKey("last_location_json")
    }

    val settingsFlow: Flow<StoredSettings> = context.baseOsDataStore.data.map { p ->
        // Ensure newly added SMS rule always exists when upgrading from Phase 1 DataStore
        val storedRules: List<AppAlertRule> = p[Keys.RULES]?.let { decodeOrNull(it) } ?: StoredSettings.defaultRules()
        val mergedRules = if (storedRules.any { it.appId == AlertAppId.SMS }) {
            storedRules
        } else {
            storedRules.toMutableList().apply {
                val otpIdx = indexOfFirst { it.appId == AlertAppId.OTP }.takeIf { it >= 0 } ?: size
                add(otpIdx, AppAlertRule(AlertAppId.SMS, true, FilterMode.ALL_CONTACTS, emptyList(), false, 6))
            }
        }
        StoredSettings(
            host = p[Keys.HOST] ?: "baseos.local",
            mirrorPin = p[Keys.PIN] ?: "",
            demoMode = p[Keys.DEMO_MODE] ?: true,
            forwardAlerts = p[Keys.FORWARD_ALERTS] ?: true,
            autoPauseOnCall = p[Keys.AUTO_PAUSE_CALL] ?: true,
            allowCustomT9Reply = p[Keys.ALLOW_T9_REPLY] ?: true,
            dedupAlerts = p[Keys.DEDUP_ALERTS] ?: true,
            quickReplies = p[Keys.QUICK_REPLIES]?.let { decodeOrNull(it) }
                ?: listOf("Ok", "Call me", "On my way", "Busy, talk later"),
            quietHours = p[Keys.QUIET_HOURS]?.let { decodeOrNull(it) } ?: QuietHoursConfig(),
            rules = mergedRules,
            keywordRules = p[Keys.KEYWORD_RULES]?.let { decodeOrNull(it) } ?: KeywordFilterRule.defaults(),
            speedDial = p[Keys.SPEED_DIAL]?.let { decodeOrNull(it) } ?: SpeedDialSlot.defaults(),
            macros = p[Keys.MACROS]?.let { decodeOrNull(it) } ?: KeyMacro.defaults(),
            alarms = p[Keys.ALARMS]?.let { decodeOrNull(it) } ?: AlarmItem.defaults(),
            sosConfig = p[Keys.SOS_CONFIG]?.let { decodeOrNull(it) } ?: SosConfig(),
            wifiVault = p[Keys.WIFI_VAULT]?.let { decodeOrNull(it) } ?: StoredSettings.defaultWifiVault(),
            hardwareControls = p[Keys.HARDWARE]?.let { decodeOrNull(it) } ?: HardwareControlsState(),
            audioConfig = p[Keys.AUDIO]?.let { decodeOrNull(it) } ?: AudioWorkbenchState(),
            savedPins = p[Keys.SAVED_PINS]?.let { decodeOrNull(it) } ?: SavedMapPin.defaults(),
            offlinePacks = p[Keys.OFFLINE_PACKS]?.let { decodeOrNull(it) } ?: emptyList(),
            memoTranscripts = p[Keys.MEMO_TRANSCRIPTS]?.let { decodeOrNull(it) } ?: emptyMap(),
            lastLocation = p[Keys.LAST_LOCATION]?.let { decodeOrNull(it) } ?: LastHandsetLocation()
        )
    }

    suspend fun setHost(host: String) = editString(Keys.HOST, host.trim())
    suspend fun setMirrorPin(pin: String) = editString(Keys.PIN, pin.trim().take(4))
    suspend fun setDemoMode(enabled: Boolean) { context.baseOsDataStore.edit { it[Keys.DEMO_MODE] = enabled } }
    suspend fun setForwardAlerts(enabled: Boolean) { context.baseOsDataStore.edit { it[Keys.FORWARD_ALERTS] = enabled } }
    suspend fun setAutoPauseOnCall(enabled: Boolean) { context.baseOsDataStore.edit { it[Keys.AUTO_PAUSE_CALL] = enabled } }
    suspend fun setAllowCustomT9Reply(enabled: Boolean) { context.baseOsDataStore.edit { it[Keys.ALLOW_T9_REPLY] = enabled } }
    suspend fun setDedupAlerts(enabled: Boolean) { context.baseOsDataStore.edit { it[Keys.DEDUP_ALERTS] = enabled } }
    suspend fun setQuickReplies(replies: List<String>) = editString(Keys.QUICK_REPLIES, json.encodeToString(replies))
    suspend fun setQuietHours(config: QuietHoursConfig) = editString(Keys.QUIET_HOURS, json.encodeToString(config))
    suspend fun setRules(rules: List<AppAlertRule>) = editString(Keys.RULES, json.encodeToString(rules))
    suspend fun setKeywordRules(rules: List<KeywordFilterRule>) = editString(Keys.KEYWORD_RULES, json.encodeToString(rules))
    suspend fun setSpeedDial(slots: List<SpeedDialSlot>) = editString(Keys.SPEED_DIAL, json.encodeToString(slots))
    suspend fun setMacros(macros: List<KeyMacro>) = editString(Keys.MACROS, json.encodeToString(macros))
    suspend fun setAlarms(alarms: List<AlarmItem>) = editString(Keys.ALARMS, json.encodeToString(alarms))
    suspend fun setSosConfig(cfg: SosConfig) = editString(Keys.SOS_CONFIG, json.encodeToString(cfg))
    suspend fun setWifiVault(profiles: List<WifiProfile>) = editString(Keys.WIFI_VAULT, json.encodeToString(profiles))
    suspend fun setHardwareControls(hw: HardwareControlsState) = editString(Keys.HARDWARE, json.encodeToString(hw))
    suspend fun setAudioConfig(audio: AudioWorkbenchState) = editString(Keys.AUDIO, json.encodeToString(audio))
    suspend fun setSavedPins(pins: List<SavedMapPin>) = editString(Keys.SAVED_PINS, json.encodeToString(pins))
    suspend fun setOfflinePacks(packs: List<OfflineMapPack>) = editString(Keys.OFFLINE_PACKS, json.encodeToString(packs))
    suspend fun setMemoTranscripts(map: Map<String, String>) = editString(Keys.MEMO_TRANSCRIPTS, json.encodeToString(map))
    suspend fun setLastLocation(loc: LastHandsetLocation) = editString(Keys.LAST_LOCATION, json.encodeToString(loc))

    fun exportBackupJson(settings: StoredSettings): String {
        val backup = VachikaConfigBackup(
            vipRules = settings.rules,
            keywordRules = settings.keywordRules,
            quickReplies = settings.quickReplies,
            speedDial = settings.speedDial,
            wifiVault = settings.wifiVault,
            macros = settings.macros,
            alarms = settings.alarms,
            sosConfig = settings.sosConfig,
            savedPins = settings.savedPins
        )
        return json.encodeToString(backup)
    }

    suspend fun importBackupJson(raw: String): Result<Unit> = runCatching {
        val b = json.decodeFromString<VachikaConfigBackup>(raw)
        context.baseOsDataStore.edit { p ->
            if (b.vipRules.isNotEmpty()) p[Keys.RULES] = json.encodeToString(b.vipRules)
            if (b.keywordRules.isNotEmpty()) p[Keys.KEYWORD_RULES] = json.encodeToString(b.keywordRules)
            if (b.quickReplies.isNotEmpty()) p[Keys.QUICK_REPLIES] = json.encodeToString(b.quickReplies)
            if (b.speedDial.isNotEmpty()) p[Keys.SPEED_DIAL] = json.encodeToString(b.speedDial)
            if (b.wifiVault.isNotEmpty()) p[Keys.WIFI_VAULT] = json.encodeToString(b.wifiVault)
            if (b.macros.isNotEmpty()) p[Keys.MACROS] = json.encodeToString(b.macros)
            if (b.alarms.isNotEmpty()) p[Keys.ALARMS] = json.encodeToString(b.alarms)
            p[Keys.SOS_CONFIG] = json.encodeToString(b.sosConfig)
            if (b.savedPins.isNotEmpty()) p[Keys.SAVED_PINS] = json.encodeToString(b.savedPins)
        }
    }

    private suspend fun editString(key: Preferences.Key<String>, value: String) {
        context.baseOsDataStore.edit { it[key] = value }
    }

    private inline fun <reified T> decodeOrNull(raw: String): T? =
        runCatching { json.decodeFromString<T>(raw) }.getOrNull()
}
