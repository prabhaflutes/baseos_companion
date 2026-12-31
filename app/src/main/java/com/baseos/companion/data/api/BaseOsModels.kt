package com.baseos.companion.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Verified BaseOS v4.2 key bit map from `prabhaflutes/bt_phone` (`main/baseos_config.h`).
 */
object BaseOsKeys {
    const val UP = 0
    const val DOWN = 1
    const val LEFT = 2
    const val RIGHT = 3
    const val SELECT = 4
    const val BACK = 5
    const val MENU = 6
    const val HOME = 7
    const val T9_1 = 8
    const val T9_2 = 9
    const val T9_3 = 10
    const val T9_4 = 11
    const val T9_5 = 12
    const val T9_6 = 13
    const val T9_7 = 14
    const val T9_8 = 15
    const val T9_9 = 16
    const val STAR = 17
    const val ZERO = 18
    const val HASH = 19
    const val ACTION = 20   // CALL / Dial / Redial / Answer
    const val AUX1 = 21     // Torch (default SysPrefs.aux1Action)
    const val PTT_A = 22    // LoRa PTT-A
    const val PTT_B = 23    // LoRa PTT-B
}

@Serializable
enum class CallState {
    @SerialName("idle") IDLE,
    @SerialName("incoming") INCOMING,
    @SerialName("outgoing") OUTGOING,
    @SerialName("active") ACTIVE;

    val isCallActiveOrRinging: Boolean get() = this != IDLE
}

@Serializable
data class DeviceStatus(
    val version: String = "4.2.0",
    @SerialName("device_id") val deviceId: String = "DEV-4B02",
    @SerialName("battery_pct") val batteryPct: Int = 84,
    @SerialName("sd_ready") val sdReady: Boolean = false,
    @SerialName("sd_total_mb") val sdTotalMb: Long = 0,
    @SerialName("sd_used_mb") val sdUsedMb: Long = 0,
    @SerialName("wifi_linked") val wifiLinked: Boolean = true,
    @SerialName("mirror_on") val mirrorOn: Boolean = true,
    @SerialName("bt_connected") val btConnected: Boolean = true,
    @SerialName("phone_name") val phoneName: String = "Phone",
    @SerialName("call_state") val callState: CallState = CallState.IDLE,
    @SerialName("wideband_msbc") val widebandMsbc: Boolean = true,
    @SerialName("torch_on") val torchOn: Boolean = false,
    @SerialName("sos_active") val sosActive: Boolean = false,
    @SerialName("alarms_active") val alarmsActive: Int = 2,
    @SerialName("free_heap") val freeHeap: Long = 72448,
    @SerialName("largest_block") val largestBlock: Long = 40960,
    @SerialName("total_sram") val totalSram: Long = 327680,
    @SerialName("uptime_sec") val uptimeSec: Long = 0,
    @SerialName("epoch_sec") val epochSec: Long = 0,
    @SerialName("active_partition") val activePartition: String = "app0",
    @SerialName("app1_ready") val app1Ready: Boolean = true,
    @SerialName("brightness") val brightness: Int = 80,
    @SerialName("pocket_lock") val pocketLock: Boolean = false,
    @SerialName("dark_theme") val darkTheme: Boolean = false,
    @SerialName("sleep_timeout_sec") val sleepTimeoutSec: Int = 30
)

@Serializable
data class SpeedDialSlot(
    val slot: Int,          // 1..9 (1 = voice default, 2..9 synced to NVS)
    val label: String,
    val number: String = ""
) {
    companion object {
        fun defaults(): List<SpeedDialSlot> = listOf(
            SpeedDialSlot(1, "voice", ""),
            SpeedDialSlot(2, "Mum", "+919800000002"),
            SpeedDialSlot(3, "Dad", "+919800000003"),
            SpeedDialSlot(4, "Home", "+919800000004"),
            SpeedDialSlot(5, "Work", "+919800000005"),
            SpeedDialSlot(6, "slot 6", ""),
            SpeedDialSlot(7, "slot 7", ""),
            SpeedDialSlot(8, "slot 8", ""),
            SpeedDialSlot(9, "slot 9", "")
        )
    }
}

@Serializable
data class SpeedDialPayload(val slots: List<SpeedDialSlot>)

@Serializable
data class NotifyPayload(
    val id: String,
    val app: String,
    val sender: String,
    val text: String,
    val otp: String? = null,
    @SerialName("is_test") val isTest: Boolean = false,
    @SerialName("can_reply") val canReply: Boolean = false,
    val ts: Long = System.currentTimeMillis() / 1000L
)

@Serializable
data class PendingReply(val id: String, val text: String)

@Serializable
data class RepliesPollResponse(val replies: List<PendingReply> = emptyList())

@Serializable
data class SyncRequest(
    @SerialName("epoch_sec") val epochSec: Long,
    @SerialName("tz_offset_sec") val tzOffsetSec: Int
)

@Serializable
data class TextInjectRequest(val text: String, val submit: Boolean = false)

@Serializable
data class FindRequest(val action: String)

@Serializable
data class TorchRequest(val on: Boolean)

@Serializable
data class SosRequest(val active: Boolean)

@Serializable
data class RebootRequest(val confirm: Boolean = true)

@Serializable
data class FsEntry(
    val name: String,
    @SerialName("is_dir") val isDir: Boolean,
    val size: Long = 0,
    val modified: Long = 0
)

@Serializable
data class FsListResponse(
    val path: String = "/",
    @SerialName("sd_ready") val sdReady: Boolean = true,
    @SerialName("sd_total_mb") val sdTotalMb: Long = 0,
    @SerialName("sd_used_mb") val sdUsedMb: Long = 0,
    val entries: List<FsEntry> = emptyList()
)

@Serializable
data class FsPathRequest(val path: String)

@Serializable
data class FsMoveCopyRequest(val src: String, val dst: String)

@Serializable
data class SimpleOkResponse(
    val ok: Boolean = true,
    val message: String? = null,
    @SerialName("torch_on") val torchOn: Boolean? = null,
    @SerialName("sos_active") val sosActive: Boolean? = null
)

@Serializable
data class StorageBreakdown(
    val memosBytes: Long = 0,
    val appsBytes: Long = 0,
    val mapsBytes: Long = 0,
    val otherBytes: Long = 0,
    val totalBytes: Long = 0
) {
    val usedBytes: Long get() = memosBytes + appsBytes + mapsBytes + otherBytes
}

@Serializable
enum class AlertAppId(
    val wireId: String,
    val displayName: String,
    val shortBadge: String,
    val packageNames: List<String>
) {
    WHATSAPP("whatsapp", "WhatsApp", "WA", listOf("com.whatsapp", "com.whatsapp.w4b")),
    TELEGRAM("telegram", "Telegram", "TG", listOf("org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram")),
    INSTAGRAM("instagram", "Instagram", "IG", listOf("com.instagram.android")),
    SMS("sms", "SMS", "SM", listOf("com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms")),
    OTP("otp", "Bank & UPI OTPs", "₹", emptyList())
}

@Serializable
enum class FilterMode {
    ALL_CONTACTS,
    SELECTED_CONTACTS
}

@Serializable
data class AppAlertRule(
    val appId: AlertAppId,
    val enabled: Boolean = true,
    val mode: FilterMode = FilterMode.ALL_CONTACTS,
    val vipContacts: List<String> = emptyList(),
    val muteGroupChats: Boolean = true,
    val maxPerMinute: Int = 6
) {
    fun filterSummary(): String {
        return when {
            appId == AlertAppId.OTP -> "Always Allow"
            mode == FilterMode.ALL_CONTACTS -> "All Contacts"
            appId == AlertAppId.WHATSAPP && vipContacts.isNotEmpty() -> "VIP Only (${vipContacts.size})"
            vipContacts.isNotEmpty() -> "Selected (${vipContacts.size})"
            else -> "Specific Contacts"
        }
    }
}

@Serializable
data class KeywordFilterRule(
    val id: String,
    val label: String,
    val pattern: String,
    val isRegex: Boolean = false,
    val enabled: Boolean = true
) {
    companion object {
        fun defaults(): List<KeywordFilterRule> = listOf(
            KeywordFilterRule("kw-otp", "UPI / Bank OTP", """\b(otp|upi|debited|credited)\b""", isRegex = true, enabled = true),
            KeywordFilterRule("kw-delivery", "Delivery Code", """\b(delivery|pin|otp|parcel)\b""", isRegex = true, enabled = true),
            KeywordFilterRule("kw-urgent", "Urgent Keyword", "urgent", isRegex = false, enabled = true)
        )
    }
}

@Serializable
data class CapturedAlert(
    val id: String,
    val appId: AlertAppId,
    val sender: String,
    val text: String,
    val otp: String? = null,
    val timestampMs: Long,
    val isGroup: Boolean = false,
    val canReply: Boolean = false,
    val forwarded: Boolean = false,
    val blockReason: String? = null,
    val repliedWith: String? = null
)

@Serializable
data class LastHandsetLocation(
    val latitude: Double = 25.5941,
    val longitude: Double = 85.1376,
    val accuracyMeters: Float = 18f,
    val timestampMs: Long = System.currentTimeMillis() - 120_000L,
    val batteryPct: Int = 84,
    val isExample: Boolean = true,
    val deviceName: String = com.baseos.companion.BrandConfig.HANDSET_DEFAULT_NAME
)

@Serializable
data class QuietHoursConfig(
    val enabled: Boolean = true,
    val startHour: Int = 23,
    val startMinute: Int = 0,
    val endHour: Int = 7,
    val endMinute: Int = 0
)

// ---------------------------------------------------------------------
//  Remote Control Key Macros
// ---------------------------------------------------------------------

@Serializable
data class KeyMacroStep(val bit: Int, val hold: Boolean = false)

@Serializable
data class KeyMacro(
    val id: String,
    val label: String,
    val steps: List<KeyMacroStep>
) {
    companion object {
        fun defaults(): List<KeyMacro> = listOf(
            KeyMacro("call-mum", "Call Mum", listOf(KeyMacroStep(BaseOsKeys.HOME), KeyMacroStep(BaseOsKeys.T9_2, hold = true))),
            KeyMacro("alarms", "Open Alarms", listOf(KeyMacroStep(BaseOsKeys.HOME), KeyMacroStep(BaseOsKeys.MENU), KeyMacroStep(BaseOsKeys.DOWN), KeyMacroStep(BaseOsKeys.SELECT))),
            KeyMacro("lock", "Toggle Pocket Lock", listOf(KeyMacroStep(BaseOsKeys.STAR, hold = true))),
            KeyMacro("home", "Home", listOf(KeyMacroStep(BaseOsKeys.HOME)))
        )
    }
}

// ---------------------------------------------------------------------
//  Alarms, Timer & SOS
// ---------------------------------------------------------------------

@Serializable
data class AlarmItem(
    val id: String,
    val hour: Int,
    val minute: Int,
    val label: String = "Alarm",
    val repeatDays: List<Int> = listOf(1, 2, 3, 4, 5), // 1=Mon .. 7=Sun
    val enabled: Boolean = true
) {
    companion object {
        fun defaults(): List<AlarmItem> = listOf(
            AlarmItem("a1", 6, 30, "Morning Walk", listOf(1, 2, 3, 4, 5, 6), true),
            AlarmItem("a2", 9, 0, "Work Check-in", listOf(1, 2, 3, 4, 5), true)
        )
    }
}

@Serializable
data class AlarmsPayload(val alarms: List<AlarmItem>)

@Serializable
data class SosConfig(
    val primaryName: String = "Mum",
    val primaryNumber: String = "+919800000002",
    val sirenEnabled: Boolean = true,
    val lastCheckMs: Long? = null,
    val lastCheckOk: Boolean? = null
)

// ---------------------------------------------------------------------
//  Contacts Sync & Call Log
// ---------------------------------------------------------------------

@Serializable
data class ContactRecord(
    val name: String,
    val number: String
)

@Serializable
enum class CallLogType { INCOMING, OUTGOING, MISSED }

@Serializable
data class CallLogEntry(
    val id: String,
    val name: String,
    val number: String,
    val type: CallLogType,
    val timestampMs: Long,
    val durationSec: Int
)

// ---------------------------------------------------------------------
//  Voice Memos
// ---------------------------------------------------------------------

@Serializable
data class VoiceMemoMeta(
    val fileName: String,
    val path: String,
    val sizeBytes: Long,
    val durationSec: Int,
    val createdMs: Long,
    val transcript: String? = null
)

// ---------------------------------------------------------------------
//  App Store (`.bapp`)
// ---------------------------------------------------------------------

@Serializable
data class StoreAppItem(
    val id: String,
    val name: String,
    val fileName: String,
    val version: String,
    val sizeBytes: Int,
    val description: String,
    val sha256: String = "",
    val installedVersion: String? = null
) {
    val isInstalled: Boolean get() = installedVersion != null
    val hasUpdate: Boolean get() = installedVersion != null && installedVersion != version
}

// ---------------------------------------------------------------------
//  Offline Maps & Saved Places
// ---------------------------------------------------------------------

@Serializable
data class SavedMapPin(
    val id: String,
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val category: String = "Custom", // Home, Work, Custom
    val createdMs: Long = System.currentTimeMillis()
) {
    companion object {
        fun defaults(): List<SavedMapPin> = listOf(
            SavedMapPin("pin-home", "Home", 25.5941, 85.1376, "Home"),
            SavedMapPin("pin-work", "Work", 25.6093, 85.1235, "Work")
        )
    }
}

@Serializable
data class OfflineMapPack(
    val id: String,
    val name: String,
    val centerLat: Double,
    val centerLon: Double,
    val radiusKm: Double,
    val minZoom: Int,
    val maxZoom: Int,
    val tileCount: Int,
    val sizeBytes: Long,
    val file565Name: String,
    val createdMs: Long = System.currentTimeMillis(),
    val pushedToHandset: Boolean = false
)

// ---------------------------------------------------------------------
//  LoRa Field Console (865-867 MHz IN865)
// ---------------------------------------------------------------------

@Serializable
data class LoRaMessage(
    val id: String,
    val direction: String, // "TX" | "RX"
    val text: String,
    val rssiDbm: Int,
    val snrDb: Float,
    val status: String, // "ACKED" | "QUEUED" | "SENT" | "RECEIVED"
    val timestampMs: Long
)

// ---------------------------------------------------------------------
//  Settings: Wi-Fi Vault, Hardware Controls, Audio Workbench, Serial Log
// ---------------------------------------------------------------------

@Serializable
data class WifiProfile(
    val id: String,
    val ssid: String,
    val password: String,
    val captivePortalHint: Boolean = false
)

@Serializable
data class HardwareControlsState(
    val pocketLock: Boolean = false,
    val brightnessPct: Int = 80,
    val sleepTimeoutSec: Int = 30,
    val darkTheme: Boolean = false
)

@Serializable
data class AudioWorkbenchState(
    val micGainPreset: String = "Balanced", // Low, Balanced, Loud
    val speakerGainPreset: String = "Balanced",
    val ringtoneVolume: Int = 11, // 0..15
    val loopbackActive: Boolean = false,
    val lastLoopbackResult: String? = null
)

@Serializable
data class VachikaConfigBackup(
    val appVersion: String = "1.0.0",
    val exportedAtMs: Long = System.currentTimeMillis(),
    val vipRules: List<AppAlertRule> = emptyList(),
    val keywordRules: List<KeywordFilterRule> = emptyList(),
    val quickReplies: List<String> = emptyList(),
    val speedDial: List<SpeedDialSlot> = emptyList(),
    val wifiVault: List<WifiProfile> = emptyList(),
    val macros: List<KeyMacro> = emptyList(),
    val alarms: List<AlarmItem> = emptyList(),
    val sosConfig: SosConfig = SosConfig(),
    val savedPins: List<SavedMapPin> = emptyList()
)

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data object NotModified : ApiResult<Nothing>()
    data object PinRequired : ApiResult<Nothing>()
    data object EndpointUnsupported : ApiResult<Nothing>()
    data class Error(val message: String, val code: Int? = null) : ApiResult<Nothing>()
}

enum class ConnectionMode {
    DEMO,
    LIVE_CONNECTED,
    LIVE_CALL_PAUSED,
    LIVE_UNREACHABLE
}

data class FrameData(
    val seq: Long,
    val argbPixels: IntArray
)
