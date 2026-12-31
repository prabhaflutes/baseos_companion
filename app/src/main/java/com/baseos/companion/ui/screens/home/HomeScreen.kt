package com.baseos.companion.ui.screens.home

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.BrandConfig
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.components.BaseOsCircleButton
import com.baseos.companion.ui.components.CallActiveBanner
import com.baseos.companion.ui.components.ConnectionStatusPill
import com.baseos.companion.ui.components.HandsetIllustration
import com.baseos.companion.ui.components.MirrorCanvas
import com.baseos.companion.ui.components.NoSdBadge
import com.baseos.companion.ui.components.SdRequiredChip
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular

/**
 * Complete Vachika Home Dashboard — ZERO dead or stubbed cards; every tile opens a working module.
 */
@Composable
fun HomeScreen(
    uiState: AppUiState,
    mirrorBitmap: Bitmap?,
    onOpenConnectionSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenFind: () -> Unit,
    onOpenRemote: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenAlerts: () -> Unit,
    onToggleForwardAlerts: (Boolean) -> Unit,
    onOpenVoiceMemos: () -> Unit,
    onOpenLoRa: () -> Unit,
    onOpenAppStore: () -> Unit,
    onOpenOfflineMaps: () -> Unit
) {
    val status = uiState.status
    val activeAlarms = uiState.settings.alarms.count { it.enabled }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header Bar (tappable status pill opens Connection Bottom Sheet)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = BrandConfig.APP_NAME,
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 27.sp),
                    color = BaseOsColors.InkPrimary,
                    maxLines = 1
                )
                ConnectionStatusPill(
                    mode = uiState.connectionMode,
                    version = status.version,
                    onClick = onOpenConnectionSheet
                )
            }
            BaseOsCircleButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = BaseOsColors.InkPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        // Calm mint banner when Wi-Fi pauses during HFP call
        CallActiveBanner(visible = uiState.isCallBannerVisible)

        // Hero Device Status Card
        BaseOsCard(cornerRadius = 22.dp, elevation = 3.dp, contentPadding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                HandsetIllustration(sosActive = status.sosActive)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            status.sosActive -> "SOS Active"
                            status.callState.isCallActiveOrRinging -> "In HFP Call"
                            status.btConnected -> "BT Calls Ready"
                            else -> "BT Waiting"
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp),
                        color = if (status.sosActive) BaseOsColors.SosRed else BaseOsColors.ForestGreen,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (status.batteryPct >= 0) "Battery ${status.batteryPct}%" else "USB Powered",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = BaseOsColors.InkPrimary
                    )
                    Text(
                        text = if (uiState.isCallBannerVisible) "Wi-Fi Paused (Call)" else if (status.wifiLinked) "Wi-Fi Linked" else "Wi-Fi Idle",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BaseOsColors.InkSecondary
                    )
                    if (!status.sdReady) {
                        Spacer(Modifier.height(6.dp))
                        NoSdBadge()
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onSyncNow,
                            enabled = !uiState.isSyncing,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            if (uiState.isSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text("Sync Now", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenFind,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, BaseOsColors.BorderStrong),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Find", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = BaseOsColors.InkPrimary, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Live Screen Mirror Preview Card
        BaseOsCard(cornerRadius = 22.dp, elevation = 2.5.dp, contentPadding = PaddingValues(14.dp), onClick = onOpenRemote) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MirrorCanvas(bitmap = mirrorBitmap, bezelPadding = 3.dp, cornerRadius = 14.dp, modifier = Modifier.size(104.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live Screen Mirror", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (uiState.mirrorPaused) "Mirror paused" else "View and control",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BaseOsColors.InkSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onOpenRemote,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.InkPrimary, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("Open Remote →", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), maxLines = 1)
                    }
                }
            }
        }

        // Row 1: Speed Dial | Alarms & SOS
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GridTileCard(
                icon = Icons.Outlined.Phone,
                title = "Speed Dial",
                subtitle = "Slots 1–9 · Call log",
                modifier = Modifier.weight(1f),
                onClick = onOpenContacts
            )
            GridTileCard(
                icon = Icons.Outlined.Notifications,
                title = "Alarms & SOS",
                subtitle = "$activeAlarms active",
                showSosDot = activeAlarms > 0 || status.sosActive,
                modifier = Modifier.weight(1f),
                onClick = onOpenAlarms
            )
        }

        // Row 2: OTP & Alerts | Voice Memos
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BaseOsCard(
                cornerRadius = 20.dp,
                elevation = 2.dp,
                contentPadding = PaddingValues(15.dp),
                modifier = Modifier.weight(1f).heightIn(min = 108.dp),
                onClick = onOpenAlerts
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = BaseOsColors.InkPrimary, modifier = Modifier.size(22.dp))
                    Switch(
                        checked = uiState.settings.forwardAlerts,
                        onCheckedChange = onToggleForwardAlerts,
                        modifier = Modifier.scale(0.8f),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = BaseOsColors.ForestGreen,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = BaseOsColors.SwitchOffTrack,
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("OTP & Alerts", style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), maxLines = 1)
                Text("Forward to handset", style = MaterialTheme.typography.bodySmall, color = BaseOsColors.InkSecondary, maxLines = 1)
            }

            GridTileCard(
                icon = Icons.Outlined.Mic,
                title = "Voice Memos",
                subtitle = if (status.sdReady) "${uiState.voiceMemos.size.coerceAtLeast(2)} recordings" else "SD Storage",
                showSdRequired = !status.sdReady,
                modifier = Modifier.weight(1f),
                onClick = onOpenVoiceMemos
            )
        }

        // Row 3: LoRa Field Console | App Store
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GridTileCard(
                icon = Icons.Rounded.CellTower,
                title = "LoRa Messenger",
                subtitle = "865–867 MHz",
                modifier = Modifier.weight(1f),
                onClick = onOpenLoRa
            )
            GridTileCard(
                icon = Icons.Outlined.Inventory2,
                title = "App Store",
                subtitle = "Get .bapp apps",
                showSdRequired = !status.sdReady,
                modifier = Modifier.weight(1f),
                onClick = onOpenAppStore
            )
        }

        // Offline Maps Studio Wide Feature Card
        BaseOsCard(
            cornerRadius = 20.dp,
            elevation = 2.dp,
            contentPadding = PaddingValues(16.dp),
            onClick = onOpenOfflineMaps
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(BaseOsColors.ForestGreenSoft, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Map, contentDescription = null, tint = BaseOsColors.ForestGreen, modifier = Modifier.size(24.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Offline Maps", style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold))
                    Text(
                        "${uiState.settings.offlinePacks.size} offline packs · ${uiState.settings.savedPins.size} pins · .565 converter",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = BaseOsColors.InkSecondary,
                        maxLines = 1
                    )
                }
                Text("Open →", style = MaterialTheme.typography.labelLarge, color = BaseOsColors.ForestGreen)
            }
        }
    }
}

@Composable
private fun GridTileCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    showSosDot: Boolean = false,
    showSdRequired: Boolean = false,
    onClick: () -> Unit
) {
    BaseOsCard(
        cornerRadius = 20.dp,
        elevation = 2.dp,
        contentPadding = PaddingValues(15.dp),
        modifier = modifier.heightIn(min = 108.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = BaseOsColors.InkPrimary, modifier = Modifier.size(22.dp))
            when {
                showSosDot -> Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(BaseOsColors.SosRed))
                showSdRequired -> SdRequiredChip()
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
            color = BaseOsColors.InkPrimary,
            maxLines = 1
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = BaseOsColors.InkSecondary,
            maxLines = 1
        )
    }
}
