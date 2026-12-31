package com.baseos.companion.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.baseos.companion.BrandConfig
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.ui.screens.alerts.GreenSwitch
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular

/**
 * Clean tap-to-connect bottom sheet opened by tapping the Home status pill.
 * Zero forced IP popups — manual IP entry is strictly tucked inside the collapsed Advanced section.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionBottomSheet(
    uiState: AppUiState,
    onDismiss: () -> Unit,
    onAutoDiscover: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onReconnect: () -> Unit,
    onPushWifiShortcut: () -> Unit,
    onSaveAndConnectManual: (host: String, pin: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAdvanced by remember { mutableStateOf(false) }
    var hostInput by remember(uiState.settings.host) { mutableStateOf(uiState.settings.host) }
    var pinInput by remember(uiState.settings.mirrorPin) { mutableStateOf(uiState.settings.mirrorPin) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BaseOsColors.BgWarm,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${BrandConfig.OS_NAME} Connection", style = MaterialTheme.typography.headlineSmall)
                ConnectionStatusPill(mode = uiState.connectionMode, version = uiState.status.version)
            }

            // 1-Tap Auto-Discover CTA
            Button(
                onClick = onAutoDiscover,
                enabled = !uiState.isDiscovering,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (uiState.isDiscovering) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Scanning Wi-Fi / Hotspot…", fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Auto-Discover Handset", fontWeight = FontWeight.SemiBold)
                }
            }

            if (uiState.discoveryStatus != null) {
                Text(
                    text = uiState.discoveryStatus,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = BaseOsColors.ForestGreen
                )
            }

            // Quick Actions Row
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onReconnect,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, BaseOsColors.BorderStrong),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = BaseOsColors.InkPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text("Reconnect", color = BaseOsColors.InkPrimary, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onPushWifiShortcut()
                    },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, BaseOsColors.BorderStrong),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp), tint = BaseOsColors.InkPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text("Push Wi-Fi", color = BaseOsColors.InkPrimary, maxLines = 1)
                }
            }

            // Quick Demo / Live switch
            BaseOsCard(cornerRadius = 18.dp, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), elevation = 1.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Demo Mode", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (uiState.settings.demoMode) "Simulated handset · live notifications" else "Connected to real Wi-Fi handset",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    GreenSwitch(checked = uiState.settings.demoMode, onCheckedChange = onToggleDemoMode)
                }
            }

            // Collapsed Advanced · Manual IP section
            BaseOsCard(cornerRadius = 18.dp, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), elevation = 0.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAdvanced = !showAdvanced },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Advanced · Manual IP", style = MaterialTheme.typography.labelLarge, color = BaseOsColors.InkSecondary)
                    Icon(
                        imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = BaseOsColors.InkSecondary
                    )
                }
                AnimatedVisibility(visible = showAdvanced) {
                    Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = BaseOsColors.BorderSubtle)
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = { hostInput = it },
                            label = { Text("Handset IP or hostname") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("baseos.local", "192.168.43.1", "192.168.4.1").forEach { preset ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = BaseOsColors.ChipNeutral,
                                    onClick = { hostInput = preset }
                                ) {
                                    Text(preset, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall.tabular())
                                }
                            }
                        }
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
                            label = { Text("Optional 4-digit Mirror PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onSaveAndConnectManual(hostInput, pinInput)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.InkPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Connect Manually") }
                    }
                }
            }
        }
    }
}
