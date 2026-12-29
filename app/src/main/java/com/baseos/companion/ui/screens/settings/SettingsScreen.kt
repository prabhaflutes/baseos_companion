package com.baseos.companion.ui.screens.settings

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
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.baseos.companion.BrandConfig
import com.baseos.companion.data.api.LastHandsetLocation
import com.baseos.companion.data.repository.AppUiState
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
    onSoftReboot: () -> Unit
) {
    var hostInput by remember(uiState.settings.host) { mutableStateOf(uiState.settings.host) }
    var pinInput by remember(uiState.settings.mirrorPin) { mutableStateOf(uiState.settings.mirrorPin) }
    var showAdvancedIp by remember { mutableStateOf(false) }
    var showRebootConfirm by remember { mutableStateOf(false) }

    val status = uiState.status
    val usedSram = (status.totalSram - status.freeHeap).coerceAtLeast(0L)
    val usedFraction = if (status.totalSram > 0) (usedSram.toFloat() / status.totalSram.toFloat()).coerceIn(0f, 1f) else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BaseOsCircleButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = BaseOsColors.InkPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                color = BaseOsColors.InkPrimary
            )
        }

        // Demo Mode Card
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Demo Mode", style = MaterialTheme.typography.titleMedium, color = BaseOsColors.InkPrimary)
                    Text(
                        "Mock 240×240 handset & virtual SD card. Notification Listener (WhatsApp/TG/IG/OTP) stays live!",
                        style = MaterialTheme.typography.bodySmall,
                        color = BaseOsColors.InkSecondary
                    )
                }
                GreenSwitch(checked = uiState.settings.demoMode, onCheckedChange = onToggleDemoMode)
            }

            if (uiState.settings.demoMode) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = BaseOsColors.BorderSubtle)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Simulate Active Call", style = MaterialTheme.typography.titleSmall)
                        Text("Shows calm mint Wi-Fi paused banner", style = MaterialTheme.typography.bodySmall)
                    }
                    GreenSwitch(checked = uiState.demoSimCallActive, onCheckedChange = onToggleDemoCall)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Simulate SD Card", style = MaterialTheme.typography.titleSmall)
                        Text("Enables virtual 32 GB SD card in Files tab", style = MaterialTheme.typography.bodySmall)
                    }
                    GreenSwitch(checked = uiState.demoSimSdReady, onCheckedChange = onToggleDemoSd)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        onSimulateDisconnectPin(
                            LastHandsetLocation(
                                latitude = 25.5941,
                                longitude = 85.1376,
                                accuracyMeters = 12f,
                                timestampMs = System.currentTimeMillis(),
                                batteryPct = status.batteryPct,
                                isExample = false,
                                deviceName = "${BrandConfig.HANDSET_DEFAULT_NAME} (Demo)"
                            )
                        )
                    },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, BaseOsColors.BorderStrong),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Record Sample HFP Disconnect Pin", color = BaseOsColors.InkPrimary)
                }
            }
        }

        // Connection Card — 1-Tap Auto-Discover primary flow; Manual IP hidden under Advanced toggle
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("${BrandConfig.OS_NAME} Handset Connection", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Connects automatically over local Wi-Fi or your phone hotspot (no BLE or SPP stacks).",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(14.dp))

            Button(
                onClick = onAutoDiscover,
                enabled = !uiState.isDiscovering,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (uiState.isDiscovering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Scanning…", fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Auto-Discover Handset", fontWeight = FontWeight.SemiBold)
                }
            }

            if (uiState.discoveryStatus != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = uiState.discoveryStatus,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = BaseOsColors.ForestGreen
                )
            } else if (!uiState.settings.demoMode && uiState.latencyMs != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Linked · ${uiState.latencyMs} ms · JSON API: ${if (uiState.apiStatusSupported) "Ready" else "Fallback (/fb + /key)"}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = BaseOsColors.InkSecondary
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = BaseOsColors.BorderSubtle)

            // Collapsed by default — normal users never need to enter an IP address
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAdvancedIp = !showAdvancedIp }
                    .padding(top = 10.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Advanced · Manual IP",
                    style = MaterialTheme.typography.labelLarge,
                    color = BaseOsColors.InkSecondary
                )
                Icon(
                    imageVector = if (showAdvancedIp) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (showAdvancedIp) "Hide advanced settings" else "Show advanced settings",
                    tint = BaseOsColors.InkSecondary
                )
            }

            AnimatedVisibility(visible = showAdvancedIp) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    OutlinedTextField(
                        value = hostInput,
                        onValueChange = { hostInput = it },
                        label = { Text("Handset IP or hostname") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("baseos.local", "192.168.43.1", "192.168.4.1").forEach { preset ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = BaseOsColors.ChipNeutral,
                                onClick = { hostInput = preset }
                            ) {
                                Text(
                                    preset,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = BaseOsColors.InkPrimary
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text("Optional 4-digit Mirror PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            onSaveConnection(hostInput, pinInput)
                            onTestConnection()
                        },
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, BaseOsColors.ForestGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save & Connect", color = BaseOsColors.ForestGreen, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Diagnostics & Free SRAM Card
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("Device Diagnostics", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            DiagRow("Firmware", "${BrandConfig.OS_NAME} v${status.version}")
            DiagRow("Device ID", status.deviceId)
            DiagRow("Battery", if (status.batteryPct >= 0) "${status.batteryPct}%" else "USB / Unknown")
            DiagRow("SD Card", if (status.sdReady) "Ready (${status.sdTotalMb} MB)" else "No SD attached")
            DiagRow("HFP Audio", if (status.widebandMsbc) "16 kHz mSBC HD" else "8 kHz CVSD")

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Free Internal SRAM", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${TimeFormat.formatBytes(status.freeHeap)} free",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = BaseOsColors.ForestGreen
                )
            }
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(BaseOsColors.ChipNeutral)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(usedFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(BaseOsColors.ForestGreen)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Used ${TimeFormat.formatBytes(usedSram)} / ${TimeFormat.formatBytes(status.totalSram)} · Largest block ${TimeFormat.formatBytes(status.largestBlock)}",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = BaseOsColors.InkSecondary
            )

            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = { showRebootConfirm = true },
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, BaseOsColors.BorderStrong),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp), tint = BaseOsColors.InkPrimary)
                Spacer(Modifier.size(6.dp))
                Text("Soft Reboot Handset", color = BaseOsColors.InkPrimary)
            }
        }
    }

    if (showRebootConfirm) {
        AlertDialog(
            onDismissRequest = { showRebootConfirm = false },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Soft Reboot ${BrandConfig.OS_NAME}?") },
            text = { Text("This briefly drops Bluetooth HFP & Wi-Fi while the ESP32 restarts (~3 seconds).") },
            confirmButton = {
                Button(
                    onClick = {
                        showRebootConfirm = false
                        onSoftReboot()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.InkPrimary),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Reboot") }
            },
            dismissButton = {
                TextButton(onClick = { showRebootConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = BaseOsColors.InkSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium.tabular().copy(fontWeight = FontWeight.Medium), color = BaseOsColors.InkPrimary)
    }
}
