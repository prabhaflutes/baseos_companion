package com.baseos.companion.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.BrandConfig
import com.baseos.companion.data.api.AudioWorkbenchState
import com.baseos.companion.data.api.HardwareControlsState
import com.baseos.companion.data.api.LastHandsetLocation
import com.baseos.companion.data.api.WifiProfile
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.service.MediaExportHelper
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.components.BaseOsCircleButton
import com.baseos.companion.ui.screens.alerts.GreenSwitch
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular
import com.baseos.companion.util.TimeFormat

@Composable
fun SettingsScreen(
    uiState: AppUiState,
    onBack: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onToggleDemoCall: (Boolean) -> Unit,
    onToggleDemoSd: (Boolean) -> Unit,
    onSimulateDisconnectPin: (LastHandsetLocation) -> Unit,
    onAutoDiscover: () -> Unit,
    onSaveConnection: (host: String, pin: String) -> Unit,
    onTestConnection: () -> Unit,
    onUpdateHardware: (HardwareControlsState) -> Unit,
    onSaveWifi: (WifiProfile) -> Unit,
    onDeleteWifi: (String) -> Unit,
    onPushWifi: (WifiProfile) -> Unit,
    onUpdateAudio: (AudioWorkbenchState) -> Unit,
    onRunLoopback: () -> Unit,
    onStageOtaUri: (android.net.Uri) -> Unit,
    onRefreshLogs: () -> Unit,
    onSoftReboot: () -> Unit,
    onFactoryReset: () -> Unit,
    onExportBackupJson: () -> String,
    onImportBackupJson: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var hostInput by remember(uiState.settings.host) { mutableStateOf(uiState.settings.host) }
    var pinInput by remember(uiState.settings.mirrorPin) { mutableStateOf(uiState.settings.mirrorPin) }
    var showAdvancedIp by remember { mutableStateOf(false) }
    var showAddWifi by remember { mutableStateOf(false) }
    var showRebootConfirm by remember { mutableStateOf(false) }
    var factoryResetStep by remember { mutableStateOf(0) } // 0=hidden, 1=warn, 2=final confirm
    var showLogs by remember { mutableStateOf(false) }

    val otaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onStageOtaUri(uri)
    }

    val backupImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            if (raw != null) onImportBackupJson(raw)
        }.onFailure { onMessage("Could not read backup JSON") }
    }

    val status = uiState.status
    val hw = uiState.settings.hardwareControls
    val audio = uiState.settings.audioConfig
    val usedSram = (status.totalSram - status.freeHeap).coerceAtLeast(0L)
    val usedFraction = if (status.totalSram > 0) (usedSram.toFloat() / status.totalSram.toFloat()).coerceIn(0f, 1f) else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BaseOsCircleButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
            }
            Text("Settings & Hub", style = MaterialTheme.typography.headlineSmall)
        }

        // Demo Mode Card
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Demo Mode", style = MaterialTheme.typography.titleMedium)
                    Text("Mock 240×240 handset & virtual SD card. Notification Listener stays live!", style = MaterialTheme.typography.bodySmall)
                }
                GreenSwitch(checked = uiState.settings.demoMode, onCheckedChange = onToggleDemoMode)
            }
            if (uiState.settings.demoMode) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = BaseOsColors.BorderSubtle)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Simulate Active Call", style = MaterialTheme.typography.titleSmall)
                        Text("Shows calm mint banner & queues LoRa packets", style = MaterialTheme.typography.bodySmall)
                    }
                    GreenSwitch(checked = uiState.demoSimCallActive, onCheckedChange = onToggleDemoCall)
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Simulate SD Card", style = MaterialTheme.typography.titleSmall)
                        Text("Mounts 32 GB virtual SD for Files, Memos & Maps", style = MaterialTheme.typography.bodySmall)
                    }
                    GreenSwitch(checked = uiState.demoSimSdReady, onCheckedChange = onToggleDemoSd)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        onSimulateDisconnectPin(
                            LastHandsetLocation(25.5941, 85.1376, 12f, System.currentTimeMillis(), status.batteryPct, false, "${BrandConfig.HANDSET_DEFAULT_NAME} (Demo)")
                        )
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Record Sample HFP Disconnect Pin", color = BaseOsColors.InkPrimary) }
            }
        }

        // Connection Card (1-Tap Auto-Discover + Collapsed Advanced Manual IP)
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("${BrandConfig.OS_NAME} Handset Connection", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text("Local Wi-Fi or Phone Hotspot HTTP (no BLE/SPP stacks).", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onAutoDiscover, enabled = !uiState.isDiscovering,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (uiState.isDiscovering) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Scanning…", fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Auto-Discover Handset", fontWeight = FontWeight.SemiBold)
                }
            }
            if (uiState.discoveryStatus != null) {
                Spacer(Modifier.height(6.dp))
                Text(uiState.discoveryStatus, style = MaterialTheme.typography.bodySmall.tabular(), color = BaseOsColors.ForestGreen)
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = BaseOsColors.BorderSubtle)
            Row(modifier = Modifier.fillMaxWidth().clickable { showAdvancedIp = !showAdvancedIp }.padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Advanced · Manual IP", style = MaterialTheme.typography.labelLarge, color = BaseOsColors.InkSecondary)
                Icon(if (showAdvancedIp) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = BaseOsColors.InkSecondary)
            }
            AnimatedVisibility(visible = showAdvancedIp) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = hostInput, onValueChange = { hostInput = it }, label = { Text("Handset IP or hostname") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = pinInput, onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text("Optional 4-digit Mirror PIN") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { onSaveConnection(hostInput, pinInput); onTestConnection() }, shape = RoundedCornerShape(999.dp), border = BorderStroke(1.dp, BaseOsColors.ForestGreen), modifier = Modifier.fillMaxWidth()) {
                        Text("Save & Connect", color = BaseOsColors.ForestGreen)
                    }
                }
            }
        }

        // Quick Hardware Controls
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("Quick Hardware Controls", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Pocket Lock", style = MaterialTheme.typography.titleSmall)
                GreenSwitch(hw.pocketLock, { onUpdateHardware(hw.copy(pocketLock = it)) })
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${BrandConfig.OS_NAME} Dark Theme", style = MaterialTheme.typography.titleSmall)
                GreenSwitch(hw.darkTheme, { onUpdateHardware(hw.copy(darkTheme = it)) })
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Display Brightness", style = MaterialTheme.typography.titleSmall)
                Text("${hw.brightnessPct}%", style = MaterialTheme.typography.labelLarge.tabular(), color = BaseOsColors.ForestGreen)
            }
            Slider(
                value = hw.brightnessPct.toFloat(),
                onValueChange = { onUpdateHardware(hw.copy(brightnessPct = it.toInt())) },
                valueRange = 10f..100f,
                colors = SliderDefaults.colors(thumbColor = BaseOsColors.ForestGreen, activeTrackColor = BaseOsColors.ForestGreen)
            )
            Text("Screen Sleep Timeout", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15 to "15s", 30 to "30s", 60 to "1m", 120 to "2m").forEach { (sec, label) ->
                    val selected = hw.sleepTimeoutSec == sec
                    Surface(shape = RoundedCornerShape(999.dp), color = if (selected) BaseOsColors.ForestGreen else BaseOsColors.ChipNeutral, onClick = { onUpdateHardware(hw.copy(sleepTimeoutSec = sec)) }) {
                        Text(label, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall.tabular(), color = if (selected) Color.White else BaseOsColors.InkPrimary)
                    }
                }
            }
        }

        // Wi-Fi Profile Vault
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Wifi, null, tint = BaseOsColors.ForestGreen, modifier = Modifier.size(20.dp))
                    Text("Wi-Fi Profile Vault", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = { showAddWifi = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Add, "Add Wi-Fi", tint = BaseOsColors.ForestGreen)
                }
            }
            Text("Pushing a profile auto-syncs IST (UTC+5:30) time on connect.", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            uiState.settings.wifiVault.forEachIndexed { idx, prof ->
                if (idx > 0) HorizontalDivider(color = BaseOsColors.BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(prof.ssid, style = MaterialTheme.typography.titleSmall)
                        if (prof.captivePortalHint) {
                            Text("Captive portal — sign in via browser after join", style = MaterialTheme.typography.labelSmall, color = BaseOsColors.AmberFg)
                        }
                    }
                    OutlinedButton(onClick = { onPushWifi(prof) }, shape = RoundedCornerShape(999.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), modifier = Modifier.height(32.dp)) {
                        Text("Push", fontSize = 12.sp, color = BaseOsColors.ForestGreen)
                    }
                    IconButton(onClick = { onDeleteWifi(prof.id) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(16.dp), tint = BaseOsColors.InkMuted)
                    }
                }
            }
        }

        // Call & Audio Workbench
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.GraphicEq, null, tint = BaseOsColors.ForestGreen, modifier = Modifier.size(20.dp))
                Text("Call & Audio Workbench", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            Text("Mic Gain Preset", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Low", "Balanced", "Loud").forEach { p ->
                    val sel = audio.micGainPreset == p
                    Surface(shape = RoundedCornerShape(999.dp), color = if (sel) BaseOsColors.ForestGreen else BaseOsColors.ChipNeutral, onClick = { onUpdateAudio(audio.copy(micGainPreset = p)) }) {
                        Text(p, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = if (sel) Color.White else BaseOsColors.InkPrimary)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Ringtone Volume", style = MaterialTheme.typography.titleSmall)
                Text("${audio.ringtoneVolume} / 15", style = MaterialTheme.typography.labelLarge.tabular(), color = BaseOsColors.ForestGreen)
            }
            Slider(
                value = audio.ringtoneVolume.toFloat(),
                onValueChange = { onUpdateAudio(audio.copy(ringtoneVolume = it.toInt())) },
                valueRange = 0f..15f,
                colors = SliderDefaults.colors(thumbColor = BaseOsColors.ForestGreen, activeTrackColor = BaseOsColors.ForestGreen)
            )
            Button(
                onClick = onRunLoopback, enabled = !audio.loopbackActive,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.InkPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (audio.loopbackActive) "Running Loopback Test…" else "1-Tap Audio Loopback Test")
            }
            audio.lastLoopbackResult?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall.tabular(), color = BaseOsColors.ForestGreen)
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = BaseOsColors.BorderSubtle)
            Spacer(Modifier.height(8.dp))
            Text("HFP Reconnect Diagnostics", style = MaterialTheme.typography.titleSmall)
            CheckLine("Classic HFP link ready (${if (status.widebandMsbc) "16 kHz mSBC" else "8 kHz CVSD"})", status.btConnected)
            CheckLine("Zero BLE/SPP contention active", true)
            CheckLine("Audio auto-yields Wi-Fi during calls", uiState.settings.autoPauseOnCall)
        }

        // Safe Firmware, Partitions, Diagnostics & OTA Hub
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("Firmware & Diagnostics Hub", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            DiagRow("Firmware", "${BrandConfig.OS_NAME} v${status.version}")
            DiagRow("Device ID", status.deviceId)
            DiagRow("Active Partition", "${status.activePartition} (app1 ${if (status.app1Ready) "Ready" else "N/A"})")
            DiagRow("SD Card", if (status.sdReady) "Ready (${status.sdTotalMb} MB)" else "No SD attached")

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Free Internal SRAM", style = MaterialTheme.typography.titleSmall)
                Text("${TimeFormat.formatBytes(status.freeHeap)} free", style = MaterialTheme.typography.labelLarge.tabular(), color = BaseOsColors.ForestGreen)
            }
            Spacer(Modifier.height(5.dp))
            Box(modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(999.dp)).background(BaseOsColors.ChipNeutral)) {
                Box(modifier = Modifier.fillMaxWidth(usedFraction).fillMaxHeight().clip(RoundedCornerShape(999.dp)).background(BaseOsColors.ForestGreen))
            }
            Text("Used ${TimeFormat.formatBytes(usedSram)} / ${TimeFormat.formatBytes(status.totalSram)} · Largest ${TimeFormat.formatBytes(status.largestBlock)}", style = MaterialTheme.typography.bodySmall.tabular(), color = BaseOsColors.InkSecondary)

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = BaseOsColors.BorderSubtle)
            Spacer(Modifier.height(10.dp))

            // OTA .bin Firmware Staging (checks 0x160000 app1 cap!)
            Text("OTA .bin Staging (app1 cap: 1.37 MB / 0x160000)", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = { otaPicker.launch(arrayOf("*/*")) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.SystemUpdate, null, modifier = Modifier.size(18.dp), tint = BaseOsColors.ForestGreen)
                Spacer(Modifier.width(6.dp))
                Text("Select Firmware .bin", color = BaseOsColors.ForestGreen)
            }
            uiState.otaUploadProgress?.let { p ->
                Spacer(Modifier.height(6.dp))
                Text(uiState.otaUploadLabel ?: "Staging…", style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)), color = BaseOsColors.ForestGreen)
            }
            uiState.otaCheckResult?.let { chk ->
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (chk.safeForOta) BaseOsColors.ForestGreenSoft else BaseOsColors.AmberBg,
                    border = BorderStroke(1.dp, if (chk.safeForOta) BaseOsColors.MintBannerBorder else BaseOsColors.AmberBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(chk.reason, style = MaterialTheme.typography.bodySmall, color = if (chk.safeForOta) BaseOsColors.ForestGreen else BaseOsColors.AmberFg)
                        Text("SHA-256: ${chk.sha256.take(18)}…", style = MaterialTheme.typography.labelSmall.tabular(), color = BaseOsColors.InkMuted)
                        if (chk.needsUsbOtgGuide) {
                            Text(
                                "USB-OTG Guide: Connect DevKit V1 via OTG, flash merged .bin at offset 0x0 (115200 baud) using ESP Web Flasher / esptool.",
                                style = MaterialTheme.typography.labelSmall,
                                color = BaseOsColors.InkPrimary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showRebootConfirm = true }, shape = RoundedCornerShape(999.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.RestartAlt, null, modifier = Modifier.size(16.dp), tint = BaseOsColors.InkPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Soft Reboot", fontSize = 12.sp, color = BaseOsColors.InkPrimary, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { factoryResetStep = 1 },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, BaseOsColors.CallEndMuted.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f)
                ) { Text("Reset NVS", fontSize = 12.sp, color = BaseOsColors.CallEndMuted, maxLines = 1) }
            }

            Spacer(Modifier.height(10.dp))
            // Ring-buffer Serial Log Viewer & Exporter
            Row(modifier = Modifier.fillMaxWidth().clickable { showLogs = !showLogs }.padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Serial Log Ring-Buffer (${uiState.serialLogs.size} lines)", style = MaterialTheme.typography.titleSmall)
                Icon(if (showLogs) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
            }
            AnimatedVisibility(visible = showLogs) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF1A1A18)).verticalScroll(rememberScrollState()).padding(10.dp)
                    ) {
                        Text(uiState.serialLogs.joinToString("\n"), fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color(0xFFD1FAE5))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRefreshLogs, shape = RoundedCornerShape(999.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), modifier = Modifier.height(34.dp)) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Poll", fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = {
                            val txt = uiState.serialLogs.joinToString("\n")
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Vachika Logs", txt))
                            onMessage("Copied logs to clipboard")
                        }, shape = RoundedCornerShape(999.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), modifier = Modifier.height(34.dp)) {
                            Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", fontSize = 12.sp)
                        }
                        OutlinedButton(onClick = {
                            val bytes = uiState.serialLogs.joinToString("\n").toByteArray(Charsets.UTF_8)
                            runCatching { MediaExportHelper.shareFile(context, "vachika_serial_log.txt", bytes) }
                        }, shape = RoundedCornerShape(999.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), modifier = Modifier.height(34.dp)) {
                            Icon(Icons.Outlined.Share, null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Backup & Restore Vachika App Config JSON
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("Backup & Restore ${BrandConfig.APP_NAME} Config", style = MaterialTheme.typography.titleMedium)
            Text("Exports VIP lists, Quick Replies, Speed Dial, Wi-Fi Vault, Macros, Alarms & Map Pins as JSON.", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val json = onExportBackupJson().toByteArray(Charsets.UTF_8)
                        MediaExportHelper.saveDownloadToPhone(context, "vachika_config_backup.json", json)
                            .onSuccess(onMessage).onFailure { onMessage(it.message ?: "Export failed") }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Backup, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Export JSON", fontSize = 12.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { backupImportPicker.launch(arrayOf("application/json", "*/*")) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Restore, null, modifier = Modifier.size(16.dp), tint = BaseOsColors.InkPrimary)
                    Spacer(Modifier.width(5.dp))
                    Text("Import JSON", fontSize = 12.sp, color = BaseOsColors.InkPrimary, maxLines = 1)
                }
            }
        }
    }

    if (showAddWifi) {
        var ssid by remember { mutableStateOf("") }
        var pass by remember { mutableStateOf("") }
        var captive by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddWifi = false },
            containerColor = BaseOsColors.SurfaceCard, shape = RoundedCornerShape(22.dp),
            title = { Text("Add Wi-Fi Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = ssid, onValueChange = { ssid = it.take(32) }, label = { Text("SSID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = pass, onValueChange = { pass = it.take(63) }, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = captive, onCheckedChange = { captive = it }, colors = CheckboxDefaults.colors(checkedColor = BaseOsColors.ForestGreen))
                        Text("Captive portal network", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onSaveWifi(WifiProfile("wifi-${System.currentTimeMillis()}", ssid.trim(), pass, captive)); showAddWifi = false }, enabled = ssid.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen), shape = RoundedCornerShape(999.dp)) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddWifi = false }) { Text("Cancel") } }
        )
    }

    if (showRebootConfirm) {
        AlertDialog(
            onDismissRequest = { showRebootConfirm = false },
            containerColor = BaseOsColors.SurfaceCard, shape = RoundedCornerShape(22.dp),
            title = { Text("Soft Reboot ${BrandConfig.OS_NAME}?") },
            text = { Text("Briefly drops Bluetooth HFP & Wi-Fi while the ESP32 restarts (~3 seconds).") },
            confirmButton = {
                Button(onClick = { showRebootConfirm = false; onSoftReboot() }, colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.InkPrimary), shape = RoundedCornerShape(999.dp)) { Text("Reboot") }
            },
            dismissButton = { TextButton(onClick = { showRebootConfirm = false }) { Text("Cancel") } }
        )
    }

    // 2-step Factory Reset NVS guard
    if (factoryResetStep == 1) {
        AlertDialog(
            onDismissRequest = { factoryResetStep = 0 },
            containerColor = BaseOsColors.SurfaceCard, shape = RoundedCornerShape(22.dp),
            title = { Text("Factory Reset Handset NVS?") },
            text = { Text("Step 1 of 2: This erases saved Wi-Fi networks, Speed Dial slots, Alarms, and Mirror PIN on the ESP32.") },
            confirmButton = {
                Button(onClick = { factoryResetStep = 2 }, colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.CallEndMuted), shape = RoundedCornerShape(999.dp)) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { factoryResetStep = 0 }) { Text("Cancel") } }
        )
    } else if (factoryResetStep == 2) {
        AlertDialog(
            onDismissRequest = { factoryResetStep = 0 },
            containerColor = BaseOsColors.SurfaceCard, shape = RoundedCornerShape(22.dp),
            title = { Text("Confirm Permanent Reset") },
            text = { Text("Step 2 of 2: Are you sure you want to wipe NVS and restart ${BrandConfig.OS_NAME}?") },
            confirmButton = {
                Button(onClick = { factoryResetStep = 0; onFactoryReset() }, colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.CallEndMuted), shape = RoundedCornerShape(999.dp)) { Text("Wipe & Reboot") }
            },
            dismissButton = { TextButton(onClick = { factoryResetStep = 0 }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = BaseOsColors.InkSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium.tabular().copy(fontWeight = FontWeight.Medium), color = BaseOsColors.InkPrimary)
    }
}

@Composable
private fun CheckLine(text: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 2.dp)) {
        Icon(Icons.Rounded.CheckCircle, null, tint = if (ok) BaseOsColors.ForestGreen else BaseOsColors.AmberFg, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = BaseOsColors.InkPrimary)
    }
}
