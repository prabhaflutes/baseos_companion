package com.baseos.companion.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import com.baseos.companion.BrandConfig
import com.baseos.companion.data.api.AlertAppId
import com.baseos.companion.data.api.ApiResult
import com.baseos.companion.data.api.AppAlertRule
import com.baseos.companion.data.api.BaseOsApiClient
import com.baseos.companion.data.api.BaseOsKeys
import com.baseos.companion.data.api.CallState
import com.baseos.companion.data.api.CapturedAlert
import com.baseos.companion.data.api.ConnectionMode
import com.baseos.companion.data.api.DeviceStatus
import com.baseos.companion.data.api.FsEntry
import com.baseos.companion.data.api.LastHandsetLocation
import com.baseos.companion.data.api.NotifyPayload
import com.baseos.companion.data.api.QuietHoursConfig
import com.baseos.companion.data.api.SpeedDialSlot
import com.baseos.companion.data.api.StorageBreakdown
import com.baseos.companion.data.api.SyncRequest
import com.baseos.companion.data.demo.DemoHandsetEngine
import com.baseos.companion.data.local.CompanionPreferences
import com.baseos.companion.data.local.StoredSettings
import com.baseos.companion.service.ReplyActionCache
import com.baseos.companion.util.HandsetDiscovery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.TimeZone

data class FsUiState(
    val currentPath: String = "/",
    val entries: List<FsEntry> = emptyList(),
    val sdReady: Boolean = false,
    val totalMb: Long = 0,
    val usedMb: Long = 0,
    val breakdown: StorageBreakdown = StorageBreakdown(),
    val isLoading: Boolean = false,
    val uploadProgress: Float? = null,
    val uploadLabel: String? = null,
    val apiUnsupported: Boolean = false,
    val error: String? = null,
    val clipboardSrcPath: String? = null,
    val clipboardIsCut: Boolean = false
)

data class AppUiState(
    val settings: StoredSettings = StoredSettings(),
    val status: DeviceStatus = DeviceStatus(),
    val connectionMode: ConnectionMode = ConnectionMode.DEMO,
    val latencyMs: Long? = null,
    val pinPromptVisible: Boolean = false,
    val pinErrorMessage: String? = null,
    val apiStatusSupported: Boolean = true,
    val lastSyncMs: Long? = null,
    val isSyncing: Boolean = false,
    val capturedAlerts: List<CapturedAlert> = emptyList(),
    val fs: FsUiState = FsUiState(),
    val demoSimCallActive: Boolean = false,
    val demoSimSdReady: Boolean = false,
    val isDiscovering: Boolean = false,
    val discoveryStatus: String? = null
) {
    val isCallBannerVisible: Boolean
        get() = settings.autoPauseOnCall &&
            (status.callState.isCallActiveOrRinging || connectionMode == ConnectionMode.LIVE_CALL_PAUSED)
}

class BaseOsRepository(private val appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val api = BaseOsApiClient()
    val prefs = CompanionPreferences(appContext)
    val demo = DemoHandsetEngine()

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private val _mirrorBitmap = MutableStateFlow<Bitmap?>(null)
    val mirrorBitmap: StateFlow<Bitmap?> = _mirrorBitmap.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var lastFrameSeq = 0L
    private var mirrorActiveCount = 0
    private var cachedBitmap: Bitmap = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
    private var failStreak = 0

    init {
        scope.launch {
            prefs.settingsFlow.collect { stored ->
                _state.update { current ->
                    val mode = when {
                        stored.demoMode -> ConnectionMode.DEMO
                        current.connectionMode == ConnectionMode.DEMO -> ConnectionMode.LIVE_UNREACHABLE
                        else -> current.connectionMode
                    }
                    current.copy(settings = stored, connectionMode = mode)
                }
                if (stored.demoMode) {
                    refreshDemoSnapshot()
                }
            }
        }
        startMirrorLoop()
        startStatusLoop()
        refreshDemoSnapshot()
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    fun setMirrorActive(active: Boolean) {
        mirrorActiveCount = (mirrorActiveCount + if (active) 1 else -1).coerceAtLeast(0)
    }

    private fun refreshDemoSnapshot() {
        val status = demo.getStatus()
        val frame = demo.renderFrame()
        cachedBitmap = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888).also {
            it.setPixels(frame.argbPixels, 0, 240, 0, 0, 240, 240)
        }
        _mirrorBitmap.value = cachedBitmap
        _state.update {
            it.copy(
                status = status,
                connectionMode = ConnectionMode.DEMO,
                latencyMs = 4L,
                demoSimSdReady = status.sdReady,
                demoSimCallActive = status.callState.isCallActiveOrRinging
            )
        }
        refreshDirectory(_state.value.fs.currentPath)
    }

    private fun startMirrorLoop() {
        scope.launch {
            while (isActive) {
                val cur = _state.value
                if (cur.settings.demoMode) {
                    val frame = demo.renderFrame()
                    val bmp = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
                    bmp.setPixels(frame.argbPixels, 0, 240, 0, 0, 240, 240)
                    cachedBitmap = bmp
                    _mirrorBitmap.value = bmp
                    delay(if (mirrorActiveCount > 0) 260L else 1000L)
                    continue
                }

                // Pause live Wi-Fi mirror when HFP call is active (for clear audio)
                if (cur.settings.autoPauseOnCall && cur.status.callState.isCallActiveOrRinging) {
                    _state.update { it.copy(connectionMode = ConnectionMode.LIVE_CALL_PAUSED) }
                    delay(1200L)
                    continue
                }

                if (mirrorActiveCount == 0 && _mirrorBitmap.value != null) {
                    delay(900L)
                    continue
                }

                when (val res = api.fetchFrame(cur.settings.host, cur.settings.mirrorPin, lastFrameSeq)) {
                    is ApiResult.Success -> {
                        failStreak = 0
                        lastFrameSeq = res.data.seq
                        val bmp = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
                        bmp.setPixels(res.data.argbPixels, 0, 240, 0, 0, 240, 240)
                        cachedBitmap = bmp
                        _mirrorBitmap.value = bmp
                        _state.update { it.copy(connectionMode = ConnectionMode.LIVE_CONNECTED) }
                        delay(if (mirrorActiveCount > 0) 110L else 1200L)
                    }
                    is ApiResult.NotModified -> {
                        failStreak = 0
                        _state.update { it.copy(connectionMode = ConnectionMode.LIVE_CONNECTED) }
                        delay(if (mirrorActiveCount > 0) 180L else 1200L)
                    }
                    is ApiResult.PinRequired -> {
                        _state.update {
                            it.copy(
                                pinPromptVisible = true,
                                pinErrorMessage = "${BrandConfig.OS_NAME} requires your 4-digit Mirror PIN."
                            )
                        }
                        delay(1500L)
                    }
                    else -> {
                        failStreak++
                        if (failStreak >= 2) {
                            _state.update { it.copy(connectionMode = ConnectionMode.LIVE_UNREACHABLE) }
                        }
                        delay(1500L)
                    }
                }
            }
        }
    }

    private fun startStatusLoop() {
        scope.launch {
            while (isActive) {
                val cur = _state.value
                if (!cur.settings.demoMode) {
                    when (val res = api.getStatus(cur.settings.host, cur.settings.mirrorPin)) {
                        is ApiResult.Success -> {
                            _state.update {
                                it.copy(
                                    status = res.data,
                                    apiStatusSupported = true,
                                    connectionMode = if (it.settings.autoPauseOnCall && res.data.callState.isCallActiveOrRinging) {
                                        ConnectionMode.LIVE_CALL_PAUSED
                                    } else {
                                        ConnectionMode.LIVE_CONNECTED
                                    }
                                )
                            }
                            pollRepliesIfLive()
                        }
                        is ApiResult.EndpointUnsupported -> {
                            // Unmodified v4.2 firmware: gracefully fall back to `/` probe
                            val ping = api.pingRoot(cur.settings.host)
                            _state.update {
                                it.copy(
                                    apiStatusSupported = false,
                                    latencyMs = (ping as? ApiResult.Success)?.data,
                                    connectionMode = if (ping is ApiResult.Success) ConnectionMode.LIVE_CONNECTED else ConnectionMode.LIVE_UNREACHABLE
                                )
                            }
                        }
                        is ApiResult.PinRequired -> {
                            _state.update { it.copy(pinPromptVisible = true) }
                        }
                        is ApiResult.Error -> {
                            _state.update { it.copy(connectionMode = ConnectionMode.LIVE_UNREACHABLE) }
                        }
                        else -> Unit
                    }
                }
                delay(4000L)
            }
        }
    }

    private suspend fun pollRepliesIfLive() {
        val cur = _state.value
        if (cur.settings.demoMode) return
        val res = api.pollReplies(cur.settings.host, cur.settings.mirrorPin)
        if (res is ApiResult.Success) {
            res.data.replies.forEach { reply ->
                sendDirectReplyToPhone(reply.id, reply.text)
            }
        }
    }

    // -----------------------------------------------------------------
    //  Settings, Connection & Demo Simulation
    // -----------------------------------------------------------------

    fun setDemoMode(enabled: Boolean) {
        scope.launch {
            prefs.setDemoMode(enabled)
            if (enabled) {
                refreshDemoSnapshot()
                emitMessage("Demo Mode enabled — Notification Listener stays live")
            } else {
                lastFrameSeq = 0L
                testConnection(autoDisableDemo = false)
            }
        }
    }

    fun setDemoSimulatedCall(active: Boolean) {
        demo.setSimulatedCallState(if (active) CallState.ACTIVE else CallState.IDLE)
        refreshDemoSnapshot()
    }

    fun setDemoSimulatedSd(ready: Boolean) {
        demo.setSdReady(ready)
        refreshDemoSnapshot()
        emitMessage(if (ready) "Demo SD card mounted (32 GB)" else "Demo SD card removed (No SD state)")
    }

    fun updateHostAndPin(host: String, pin: String) {
        scope.launch {
            prefs.setHost(host)
            prefs.setMirrorPin(pin)
        }
    }

    fun dismissPinPrompt() {
        _state.update { it.copy(pinPromptVisible = false, pinErrorMessage = null) }
    }

    fun submitPin(pin: String) {
        scope.launch {
            prefs.setMirrorPin(pin)
            _state.update { it.copy(pinPromptVisible = false, pinErrorMessage = null) }
            lastFrameSeq = 0L
            testConnection(autoDisableDemo = false)
        }
    }

    fun autoDiscoverHandset() {
        if (_state.value.isDiscovering) return
        scope.launch {
            _state.update { it.copy(isDiscovering = true, discoveryStatus = "Searching local Wi-Fi / hotspot…") }
            val found = HandsetDiscovery.discover(appContext) { step ->
                _state.update { it.copy(discoveryStatus = step) }
            }
            if (found != null) {
                prefs.setHost(found.host)
                val statusRes = api.getStatus(found.host, _state.value.settings.mirrorPin)
                when (statusRes) {
                    is ApiResult.Success -> _state.update {
                        it.copy(
                            status = statusRes.data,
                            apiStatusSupported = true,
                            connectionMode = ConnectionMode.LIVE_CONNECTED
                        )
                    }
                    is ApiResult.EndpointUnsupported -> _state.update {
                        it.copy(apiStatusSupported = false, connectionMode = ConnectionMode.LIVE_CONNECTED)
                    }
                    is ApiResult.PinRequired -> _state.update { it.copy(pinPromptVisible = true) }
                    else -> Unit
                }
                prefs.setDemoMode(false)
                lastFrameSeq = 0L
                _state.update {
                    it.copy(
                        isDiscovering = false,
                        latencyMs = found.latencyMs,
                        discoveryStatus = "Found ${BrandConfig.OS_NAME} handset via ${found.source} (${found.latencyMs} ms)"
                    )
                }
                emitMessage("Connected to ${BrandConfig.OS_NAME} handset (${found.latencyMs} ms)")
            } else {
                _state.update {
                    it.copy(
                        isDiscovering = false,
                        discoveryStatus = "No handset found on current Wi-Fi / hotspot"
                    )
                }
                emitMessage("No ${BrandConfig.OS_NAME} handset found — check Wi-Fi or stay in Demo Mode")
            }
        }
    }

    fun testConnection(autoDisableDemo: Boolean = true) {
        scope.launch {
            val host = _state.value.settings.host
            val pin = _state.value.settings.mirrorPin
            when (val ping = api.pingRoot(host)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            latencyMs = ping.data,
                            connectionMode = ConnectionMode.LIVE_CONNECTED,
                            discoveryStatus = "Connected (${ping.data} ms)"
                        )
                    }
                    val statusRes = api.getStatus(host, pin)
                    if (statusRes is ApiResult.Success) {
                        _state.update { it.copy(status = statusRes.data, apiStatusSupported = true) }
                    } else if (statusRes is ApiResult.EndpointUnsupported) {
                        _state.update { it.copy(apiStatusSupported = false) }
                    } else if (statusRes is ApiResult.PinRequired) {
                        _state.update { it.copy(pinPromptVisible = true) }
                    }
                    if (autoDisableDemo && _state.value.settings.demoMode) {
                        prefs.setDemoMode(false)
                    }
                    emitMessage("Connected to ${BrandConfig.OS_NAME} handset (${ping.data} ms)")
                }
                is ApiResult.Error -> {
                    emitMessage("Could not reach handset: ${ping.message}")
                }
                else -> Unit
            }
        }
    }

    fun syncNow() {
        scope.launch {
            _state.update { it.copy(isSyncing = true) }
            val cur = _state.value
            val epoch = System.currentTimeMillis() / 1000L
            val tzOffset = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 1000
            if (cur.settings.demoMode) {
                delay(450L)
                demo.showToast("Synced", "Time & rules updated")
                refreshDemoSnapshot()
                _state.update { it.copy(isSyncing = false, lastSyncMs = System.currentTimeMillis()) }
                emitMessage("Demo handset synced")
            } else {
                when (val res = api.syncTime(cur.settings.host, cur.settings.mirrorPin, SyncRequest(epoch, tzOffset))) {
                    is ApiResult.Success -> {
                        api.saveSpeedDial(cur.settings.host, cur.settings.mirrorPin, cur.settings.speedDial)
                        _state.update { it.copy(isSyncing = false, lastSyncMs = System.currentTimeMillis()) }
                        emitMessage("Synced with ${BrandConfig.OS_NAME}")
                    }
                    is ApiResult.EndpointUnsupported -> {
                        _state.update { it.copy(isSyncing = false, lastSyncMs = System.currentTimeMillis()) }
                        emitMessage("Mirror ready (upgrade firmware for /api/sync)")
                    }
                    is ApiResult.PinRequired -> {
                        _state.update { it.copy(isSyncing = false, pinPromptVisible = true) }
                    }
                    is ApiResult.Error -> {
                        _state.update { it.copy(isSyncing = false) }
                        emitMessage("Sync failed: ${res.message}")
                    }
                    else -> _state.update { it.copy(isSyncing = false) }
                }
            }
        }
    }

    fun softReboot() {
        scope.launch {
            val cur = _state.value
            if (cur.settings.demoMode) {
                demo.showToast("Rebooting...", "Simulated soft reset")
                refreshDemoSnapshot()
                emitMessage("Simulated soft reboot complete")
            } else {
                when (val res = api.softReboot(cur.settings.host, cur.settings.mirrorPin)) {
                    is ApiResult.Success -> emitMessage("${BrandConfig.OS_NAME} is rebooting...")
                    is ApiResult.EndpointUnsupported -> emitMessage("/api/reboot not present on current firmware")
                    is ApiResult.PinRequired -> _state.update { it.copy(pinPromptVisible = true) }
                    is ApiResult.Error -> emitMessage("Reboot failed: ${res.message}")
                    else -> Unit
                }
            }
        }
    }

    // -----------------------------------------------------------------
    //  Remote Control Actions
    // -----------------------------------------------------------------

    fun sendKey(bit: Int, hold: Boolean = false) {
        scope.launch {
            val cur = _state.value
            if (cur.settings.demoMode) {
                demo.handleKey(bit, hold)
                refreshDemoSnapshot()
            } else {
                val res = api.sendKey(cur.settings.host, cur.settings.mirrorPin, bit, hold)
                if (res is ApiResult.PinRequired) _state.update { it.copy(pinPromptVisible = true) }
                else if (res is ApiResult.Error) emitMessage("Key failed: ${res.message}")
            }
        }
    }

    fun injectText(text: String, submit: Boolean) {
        if (text.isBlank()) return
        scope.launch {
            val cur = _state.value
            if (cur.settings.demoMode) {
                demo.injectText(text, submit)
                refreshDemoSnapshot()
                emitMessage("Text injected into demo handset")
            } else {
                when (val res = api.injectText(cur.settings.host, cur.settings.mirrorPin, text, submit)) {
                    is ApiResult.Success -> emitMessage("Sent text to handset")
                    is ApiResult.EndpointUnsupported -> emitMessage("/api/text requires firmware companion update")
                    is ApiResult.PinRequired -> _state.update { it.copy(pinPromptVisible = true) }
                    is ApiResult.Error -> emitMessage("Text send failed: ${res.message}")
                    else -> Unit
                }
            }
        }
    }

    fun toggleTorch() {
        scope.launch {
            val cur = _state.value
            val next = !cur.status.torchOn
            if (cur.settings.demoMode) {
                demo.setTorch(next)
                refreshDemoSnapshot()
            } else {
                val res = api.setTorch(cur.settings.host, cur.settings.mirrorPin, next)
                if (res is ApiResult.EndpointUnsupported) {
                    // Graceful fallback to hardware AUX1 key on unmodified v4.2
                    api.sendKey(cur.settings.host, cur.settings.mirrorPin, BaseOsKeys.AUX1)
                    _state.update { it.copy(status = it.status.copy(torchOn = next)) }
                } else if (res is ApiResult.Success) {
                    _state.update { it.copy(status = it.status.copy(torchOn = res.data.torchOn ?: next)) }
                } else if (res is ApiResult.PinRequired) {
                    _state.update { it.copy(pinPromptVisible = true) }
                }
            }
        }
    }

    fun triggerSos(active: Boolean = true) {
        scope.launch {
            val cur = _state.value
            if (cur.settings.demoMode) {
                demo.setSos(active)
                refreshDemoSnapshot()
                emitMessage(if (active) "SOS siren triggered (Demo)" else "SOS cancelled")
            } else {
                when (val res = api.setSos(cur.settings.host, cur.settings.mirrorPin, active)) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(status = it.status.copy(sosActive = active)) }
                        emitMessage(if (active) "SOS alert sent to handset" else "SOS cancelled")
                    }
                    is ApiResult.EndpointUnsupported -> {
                        emitMessage("SOS triggered locally (/api/sos not on firmware)")
                        _state.update { it.copy(status = it.status.copy(sosActive = active)) }
                    }
                    is ApiResult.PinRequired -> _state.update { it.copy(pinPromptVisible = true) }
                    is ApiResult.Error -> emitMessage("SOS failed: ${res.message}")
                    else -> Unit
                }
            }
        }
    }

    fun findAction(action: String) {
        scope.launch {
            val cur = _state.value
            if (cur.settings.demoMode) {
                demo.triggerFind(action)
                refreshDemoSnapshot()
                emitMessage(if (action == "ring") "Demo handset is ringing over Wi-Fi" else "Demo handset screen flashed")
            } else {
                when (val res = api.findHandset(cur.settings.host, cur.settings.mirrorPin, action)) {
                    is ApiResult.Success -> emitMessage(if (action == "ring") "Ringing handset..." else "Flashing handset screen...")
                    is ApiResult.EndpointUnsupported -> emitMessage("Handset wake sent (/api/find pending firmware update)")
                    is ApiResult.PinRequired -> _state.update { it.copy(pinPromptVisible = true) }
                    is ApiResult.Error -> emitMessage("Find failed: ${res.message}")
                    else -> Unit
                }
            }
        }
    }

    // -----------------------------------------------------------------
    //  Find Handset Location Recording
    // -----------------------------------------------------------------

    fun saveLastLocation(location: LastHandsetLocation) {
        scope.launch { prefs.setLastLocation(location) }
    }

    // -----------------------------------------------------------------
    //  Alerts, Rules & RemoteInput Direct Reply
    // -----------------------------------------------------------------

    fun setForwardAlerts(enabled: Boolean) = scope.launch { prefs.setForwardAlerts(enabled) }
    fun setAutoPauseOnCall(enabled: Boolean) = scope.launch { prefs.setAutoPauseOnCall(enabled) }
    fun setAllowCustomT9Reply(enabled: Boolean) = scope.launch { prefs.setAllowCustomT9Reply(enabled) }
    fun setQuietHours(config: QuietHoursConfig) = scope.launch { prefs.setQuietHours(config) }

    fun updateRule(updated: AppAlertRule) {
        scope.launch {
            val next = _state.value.settings.rules.map { if (it.appId == updated.appId) updated else it }
            prefs.setRules(next)
        }
    }

    fun addQuickReply(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        scope.launch {
            val list = _state.value.settings.quickReplies.toMutableList()
            if (clean !in list) {
                list.add(clean)
                prefs.setQuickReplies(list)
            }
        }
    }

    fun removeQuickReply(text: String) {
        scope.launch {
            val list = _state.value.settings.quickReplies.filterNot { it == text }
            prefs.setQuickReplies(list)
        }
    }

    fun sendTestAlert() {
        val sample = CapturedAlert(
            id = "test-${System.currentTimeMillis()}",
            appId = AlertAppId.WHATSAPP,
            sender = "${BrandConfig.APP_NAME} Test",
            text = "Test message delivered to handset",
            timestampMs = System.currentTimeMillis(),
            canReply = false,
            forwarded = true
        )
        _state.update { it.copy(capturedAlerts = (listOf(sample) + it.capturedAlerts).take(25)) }
        scope.launch {
            val cur = _state.value
            if (cur.settings.demoMode) {
                demo.showToast("Test Message", "Hello from ${BrandConfig.APP_NAME}!")
                refreshDemoSnapshot()
                emitMessage("Test message sent to demo handset")
            } else {
                val payload = NotifyPayload(
                    id = sample.id,
                    app = "test",
                    sender = BrandConfig.APP_NAME,
                    text = "Hello from ${BrandConfig.APP_NAME}!",
                    isTest = true,
                    canReply = false
                )
                when (val res = api.sendNotification(cur.settings.host, cur.settings.mirrorPin, payload)) {
                    is ApiResult.Success -> emitMessage("Test message delivered to handset")
                    is ApiResult.EndpointUnsupported -> emitMessage("/api/notify pending firmware update")
                    is ApiResult.PinRequired -> _state.update { it.copy(pinPromptVisible = true) }
                    is ApiResult.Error -> emitMessage("Send failed: ${res.message}")
                    else -> Unit
                }
            }
        }
    }

    fun onIncomingNotification(alert: CapturedAlert, shouldForward: Boolean) {
        val forwarded = shouldForward && _state.value.settings.forwardAlerts &&
            !(_state.value.settings.autoPauseOnCall && _state.value.status.callState.isCallActiveOrRinging)
        val storedAlert = alert.copy(forwarded = forwarded)
        _state.update { cur ->
            val deduped = cur.capturedAlerts.filterNot { it.id == storedAlert.id }
            cur.copy(capturedAlerts = (listOf(storedAlert) + deduped).take(25))
        }
        if (!forwarded) return

        scope.launch {
            val cur = _state.value
            if (cur.settings.demoMode) {
                val title = if (alert.otp != null) "OTP · ${alert.otp}" else "${alert.appId.shortBadge} · ${alert.sender}"
                demo.showToast(title, alert.text)
                refreshDemoSnapshot()
            } else {
                api.sendNotification(
                    cur.settings.host,
                    cur.settings.mirrorPin,
                    NotifyPayload(
                        id = alert.id,
                        app = alert.appId.wireId,
                        sender = alert.sender,
                        text = alert.text,
                        otp = alert.otp,
                        canReply = alert.canReply
                    )
                )
            }
        }
    }

    fun sendDirectReplyToPhone(alertId: String, replyText: String): Boolean {
        val ok = ReplyActionCache.sendReply(appContext, alertId, replyText)
        _state.update { cur ->
            cur.copy(
                capturedAlerts = cur.capturedAlerts.map {
                    if (it.id == alertId) it.copy(repliedWith = if (ok) replyText else "Reply expired") else it
                }
            )
        }
        emitMessage(if (ok) "Replied \"$replyText\" via RemoteInput" else "Reply action unavailable for this alert")
        return ok
    }

    // -----------------------------------------------------------------
    //  Speed Dial (Slots 1–9)
    // -----------------------------------------------------------------

    fun updateSpeedDialSlot(slot: SpeedDialSlot) {
        scope.launch {
            val next = _state.value.settings.speedDial.map { if (it.slot == slot.slot) slot else it }
            prefs.setSpeedDial(next)
            if (!_state.value.settings.demoMode) {
                api.saveSpeedDial(_state.value.settings.host, _state.value.settings.mirrorPin, next)
            }
            emitMessage("Saved speed dial slot ${slot.slot}")
        }
    }

    // -----------------------------------------------------------------
    //  Wireless SD Card File Manager (`Files` Tab)
    // -----------------------------------------------------------------

    fun refreshDirectory(path: String = _state.value.fs.currentPath) {
        val norm = BaseOsApiClient.normalizeSdPath(path)
        scope.launch {
            _state.update { it.copy(fs = it.fs.copy(currentPath = norm, isLoading = true, error = null)) }
            val cur = _state.value
            if (cur.settings.demoMode) {
                val res = demo.fsList(norm)
                val breakdown = demo.storageBreakdown()
                _state.update {
                    it.copy(
                        fs = it.fs.copy(
                            currentPath = res.path,
                            entries = res.entries,
                            sdReady = res.sdReady,
                            totalMb = res.sdTotalMb,
                            usedMb = res.sdUsedMb,
                            breakdown = breakdown,
                            isLoading = false,
                            apiUnsupported = false,
                            error = null
                        )
                    )
                }
            } else {
                when (val res = api.listFiles(cur.settings.host, cur.settings.mirrorPin, norm)) {
                    is ApiResult.Success -> {
                        val entries = res.data.entries
                        val totalBytes = res.data.sdTotalMb * 1024L * 1024L
                        val usedBytes = res.data.sdUsedMb * 1024L * 1024L
                        _state.update {
                            it.copy(
                                status = it.status.copy(
                                    sdReady = res.data.sdReady,
                                    sdTotalMb = res.data.sdTotalMb,
                                    sdUsedMb = res.data.sdUsedMb
                                ),
                                fs = it.fs.copy(
                                    currentPath = res.data.path,
                                    entries = entries.sortedWith(compareByDescending<FsEntry> { e -> e.isDir }.thenBy { e -> e.name.lowercase() }),
                                    sdReady = res.data.sdReady,
                                    totalMb = res.data.sdTotalMb,
                                    usedMb = res.data.sdUsedMb,
                                    breakdown = StorageBreakdown(otherBytes = usedBytes, totalBytes = totalBytes),
                                    isLoading = false,
                                    apiUnsupported = false
                                )
                            )
                        }
                    }
                    is ApiResult.EndpointUnsupported -> {
                        _state.update {
                            it.copy(
                                fs = it.fs.copy(
                                    isLoading = false,
                                    apiUnsupported = true,
                                    sdReady = it.status.sdReady,
                                    error = "Firmware update needed for /api/fs/*. You can still install .bapp/.bin via /upload."
                                )
                            )
                        }
                    }
                    is ApiResult.PinRequired -> {
                        _state.update { it.copy(pinPromptVisible = true, fs = it.fs.copy(isLoading = false)) }
                    }
                    is ApiResult.Error -> {
                        _state.update { it.copy(fs = it.fs.copy(isLoading = false, error = res.message)) }
                    }
                    else -> _state.update { it.copy(fs = it.fs.copy(isLoading = false)) }
                }
            }
        }
    }

    fun uploadUris(uris: List<Uri>, targetDir: String = _state.value.fs.currentPath) {
        if (uris.isEmpty()) return
        scope.launch {
            uris.forEachIndexed { idx, uri ->
                val meta = queryFileMeta(uri)
                _state.update {
                    it.copy(
                        fs = it.fs.copy(
                            uploadProgress = 0.05f,
                            uploadLabel = "Uploading ${meta.name} (${idx + 1}/${uris.size})"
                        )
                    )
                }
                val cur = _state.value
                if (cur.settings.demoMode) {
                    val bytes = withContext(Dispatchers.IO) {
                        appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    }
                    if (bytes == null) {
                        emitMessage("Could not read ${meta.name}")
                    } else {
                        for (step in listOf(0.25f, 0.65f, 0.92f, 1.0f)) {
                            _state.update { it.copy(fs = it.fs.copy(uploadProgress = step)) }
                            delay(80L)
                        }
                        demo.fsUpload(targetDir, meta.name, bytes)
                            .onSuccess { emitMessage(it) }
                            .onFailure { emitMessage(it.message ?: "Upload failed") }
                    }
                } else {
                    val res = api.uploadFile(
                        host = cur.settings.host,
                        pin = cur.settings.mirrorPin,
                        targetDir = targetDir,
                        fileName = meta.name,
                        totalBytes = meta.size,
                        openStream = { appContext.contentResolver.openInputStream(uri) },
                        onProgress = { prog ->
                            _state.update { it.copy(fs = it.fs.copy(uploadProgress = prog)) }
                        }
                    )
                    when (res) {
                        is ApiResult.Success -> emitMessage(res.data)
                        is ApiResult.PinRequired -> _state.update { it.copy(pinPromptVisible = true) }
                        is ApiResult.EndpointUnsupported -> emitMessage("Endpoint unavailable — upgrade ${BrandConfig.OS_NAME} firmware for arbitrary uploads")
                        is ApiResult.Error -> emitMessage("Upload failed: ${res.message}")
                        else -> Unit
                    }
                }
            }
            _state.update { it.copy(fs = it.fs.copy(uploadProgress = null, uploadLabel = null)) }
            refreshDirectory(targetDir)
        }
    }

    fun createFolder(name: String) {
        val clean = name.trim().replace('/', '_').replace('\\', '_')
        if (clean.isEmpty()) return
        val base = _state.value.fs.currentPath
        val target = if (base == "/") "/$clean" else "$base/$clean"
        scope.launch {
            if (_state.value.settings.demoMode) {
                demo.fsMkdir(target)
                    .onSuccess { emitMessage("Created folder $clean") }
                    .onFailure { emitMessage(it.message ?: "Could not create folder") }
            } else {
                when (val res = api.createFolder(_state.value.settings.host, _state.value.settings.mirrorPin, target)) {
                    is ApiResult.Success -> emitMessage("Created folder $clean")
                    is ApiResult.PinRequired -> _state.update { it.copy(pinPromptVisible = true) }
                    is ApiResult.Error -> emitMessage("Create failed: ${res.message}")
                    else -> emitMessage("Operation not supported on current firmware")
                }
            }
            refreshDirectory(base)
        }
    }

    fun renameEntry(oldPath: String, newName: String) {
        val clean = newName.trim().replace('/', '_').replace('\\', '_')
        if (clean.isEmpty()) return
        val parent = oldPath.substringBeforeLast('/', "").ifEmpty { "/" }
        val newPath = if (parent == "/") "/$clean" else "$parent/$clean"
        scope.launch {
            if (_state.value.settings.demoMode) {
                demo.fsRename(oldPath, newPath)
                    .onSuccess { emitMessage("Renamed to $clean") }
                    .onFailure { emitMessage(it.message ?: "Rename failed") }
            } else {
                when (val res = api.renameFile(_state.value.settings.host, _state.value.settings.mirrorPin, oldPath, newPath)) {
                    is ApiResult.Success -> emitMessage("Renamed to $clean")
                    is ApiResult.PinRequired -> _state.update { it.copy(pinPromptVisible = true) }
                    is ApiResult.Error -> emitMessage("Rename failed: ${res.message}")
                    else -> emitMessage("Operation not supported on current firmware")
                }
            }
            refreshDirectory(_state.value.fs.currentPath)
        }
    }

    fun setClipboard(srcPath: String, isCut: Boolean) {
        _state.update { it.copy(fs = it.fs.copy(clipboardSrcPath = srcPath, clipboardIsCut = isCut)) }
        val name = srcPath.substringAfterLast('/')
        emitMessage(if (isCut) "Ready to move \"$name\" — open folder & paste" else "Copied \"$name\" — open folder & paste")
    }

    fun clearClipboard() {
        _state.update { it.copy(fs = it.fs.copy(clipboardSrcPath = null, clipboardIsCut = false)) }
    }

    fun pasteClipboardHere() {
        val curFs = _state.value.fs
        val src = curFs.clipboardSrcPath ?: return
        val name = src.substringAfterLast('/')
        val dstDir = curFs.currentPath
        val dst = if (dstDir == "/") "/$name" else "$dstDir/$name"
        val isCut = curFs.clipboardIsCut

        scope.launch {
            if (_state.value.settings.demoMode) {
                val res = if (isCut) demo.fsRename(src, dst) else demo.fsCopy(src, dst)
                res.onSuccess { emitMessage(if (isCut) "Moved $name" else "Copied $name") }
                    .onFailure { emitMessage(it.message ?: "Paste failed") }
            } else {
                val res = if (isCut) {
                    api.renameFile(_state.value.settings.host, _state.value.settings.mirrorPin, src, dst)
                } else {
                    api.copyFile(_state.value.settings.host, _state.value.settings.mirrorPin, src, dst)
                }
                when (res) {
                    is ApiResult.Success -> emitMessage(if (isCut) "Moved $name" else "Copied $name")
                    is ApiResult.PinRequired -> _state.update { it.copy(pinPromptVisible = true) }
                    is ApiResult.Error -> emitMessage("Paste failed: ${res.message}")
                    else -> emitMessage("Operation not supported on current firmware")
                }
            }
            clearClipboard()
            refreshDirectory(dstDir)
        }
    }

    fun deleteEntry(path: String) {
        scope.launch {
            if (_state.value.settings.demoMode) {
                demo.fsDelete(path)
                    .onSuccess { emitMessage("Deleted ${path.substringAfterLast('/')}") }
                    .onFailure { emitMessage(it.message ?: "Delete failed") }
            } else {
                when (val res = api.deleteFile(_state.value.settings.host, _state.value.settings.mirrorPin, path)) {
                    is ApiResult.Success -> emitMessage("Deleted ${path.substringAfterLast('/')}")
                    is ApiResult.PinRequired -> _state.update { it.copy(pinPromptVisible = true) }
                    is ApiResult.Error -> emitMessage("Delete failed: ${res.message}")
                    else -> emitMessage("Operation not supported on current firmware")
                }
            }
            refreshDirectory(_state.value.fs.currentPath)
        }
    }

    suspend fun fetchFileBytes(path: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        if (_state.value.settings.demoMode) {
            demo.fsDownload(path)
        } else {
            val out = ByteArrayOutputStream()
            when (val res = api.downloadFile(_state.value.settings.host, _state.value.settings.mirrorPin, path, out)) {
                is ApiResult.Success -> Result.success(out.toByteArray())
                is ApiResult.PinRequired -> {
                    _state.update { it.copy(pinPromptVisible = true) }
                    Result.failure(IllegalStateException("Mirror PIN required"))
                }
                is ApiResult.EndpointUnsupported -> Result.failure(IllegalStateException("/api/fs/download not available on firmware"))
                is ApiResult.Error -> Result.failure(IllegalStateException(res.message))
                else -> Result.failure(IllegalStateException("Download failed"))
            }
        }
    }

    suspend fun streamFileTo(path: String, out: OutputStream): Result<Long> = withContext(Dispatchers.IO) {
        if (_state.value.settings.demoMode) {
            demo.fsDownload(path).map { bytes ->
                out.write(bytes)
                out.flush()
                bytes.size.toLong()
            }
        } else {
            when (val res = api.downloadFile(_state.value.settings.host, _state.value.settings.mirrorPin, path, out)) {
                is ApiResult.Success -> Result.success(res.data)
                is ApiResult.PinRequired -> {
                    _state.update { it.copy(pinPromptVisible = true) }
                    Result.failure(IllegalStateException("Mirror PIN required"))
                }
                is ApiResult.EndpointUnsupported -> Result.failure(IllegalStateException("/api/fs/download not available"))
                is ApiResult.Error -> Result.failure(IllegalStateException(res.message))
                else -> Result.failure(IllegalStateException("Download failed"))
            }
        }
    }

    private data class UriMeta(val name: String, val size: Long)

    private fun queryFileMeta(uri: Uri): UriMeta {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "upload.bin"
        var size = -1L
        runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (nIdx >= 0 && !c.isNull(nIdx)) name = c.getString(nIdx)
                        if (sIdx >= 0 && !c.isNull(sIdx)) size = c.getLong(sIdx)
                    }
                }
        }
        return UriMeta(name, size)
    }
}
