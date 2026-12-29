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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Inventory2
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
import androidx.compose.material3.Surface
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

@Composable
fun HomeScreen(
    uiState: AppUiState,
    mirrorBitmap: Bitmap?,
    onOpenSettings: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenFind: () -> Unit,
    onOpenRemote: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenAlerts: () -> Unit,
    onToggleForwardAlerts: (Boolean) -> Unit,
    onOpenFiles: (initialSubfolder: String) -> Unit
) {
    val status = uiState.status
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = com.baseos.companion.BrandConfig.APP_NAME,
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 27.sp),
                    color = BaseOsColors.InkPrimary,
                    maxLines = 1
                )
                ConnectionStatusPill(mode = uiState.connectionMode, version = status.version)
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
        BaseOsCard(
            cornerRadius = 22.dp,
            elevation = 3.dp,
            contentPadding = PaddingValues(18.dp)
        ) {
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BaseOsColors.ForestGreen,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            if (uiState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    "Sync Now",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    maxLines = 1
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenFind,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, BaseOsColors.BorderStrong),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text(
                                "Find",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = BaseOsColors.InkPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Live Screen Mirror Preview Card
        BaseOsCard(
            cornerRadius = 22.dp,
            elevation = 2.5.dp,
            contentPadding = PaddingValues(14.dp),
            onClick = onOpenRemote
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MirrorCanvas(
                    bitmap = mirrorBitmap,
                    bezelPadding = 3.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.size(104.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live Screen Mirror",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = BaseOsColors.InkPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "View and control",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BaseOsColors.InkSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onOpenRemote,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BaseOsColors.InkPrimary,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(
                            text = "Open Remote →",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
                        )
                    }
                }
            }
        }

        // 2 x 3 Feature Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GridTileCard(
                icon = Icons.Outlined.Phone,
                title = "Speed Dial",
                subtitle = "Slots 2–9",
                modifier = Modifier.weight(1f),
                onClick = onOpenContacts
            )
            GridTileCard(
                icon = Icons.Outlined.Notifications,
                title = "Alarms & SOS",
                subtitle = "${status.alarmsActive} active",
                showSosDot = status.alarmsActive > 0 || status.sosActive,
                modifier = Modifier.weight(1f),
                onClick = onOpenRemote
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // OTP & Alerts card with inline toggle
            BaseOsCard(
                cornerRadius = 20.dp,
                elevation = 2.dp,
                contentPadding = PaddingValues(15.dp),
                modifier = Modifier.weight(1f),
                onClick = onOpenAlerts
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = null,
                        tint = BaseOsColors.InkPrimary,
                        modifier = Modifier.size(22.dp)
                    )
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
                Text(
                    text = "OTP & Alerts",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = BaseOsColors.InkPrimary
                )
                Text(
                    text = "Forward to handset",
                    style = MaterialTheme.typography.bodySmall,
                    color = BaseOsColors.InkSecondary
                )
            }

            GridTileCard(
                icon = Icons.Outlined.Mic,
                title = "Voice Memos",
                subtitle = if (status.sdReady) "Tap to browse" else "SD Storage",
                showSdRequired = !status.sdReady,
                modifier = Modifier.weight(1f),
                onClick = { onOpenFiles("/memos") }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BaseOsCard(
                cornerRadius = 20.dp,
                elevation = 1.dp,
                contentPadding = PaddingValues(15.dp),
                modifier = Modifier.weight(1f),
                containerColor = BaseOsColors.SurfaceCard.copy(alpha = 0.88f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CellTower,
                        contentDescription = null,
                        tint = BaseOsColors.InkSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "LoRa Messenger",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp),
                            color = BaseOsColors.InkPrimary
                        )
                        Text(
                            text = "Soon · 866 MHz",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = BaseOsColors.InkMuted
                        )
                    }
                }
            }

            BaseOsCard(
                cornerRadius = 20.dp,
                elevation = 2.dp,
                contentPadding = PaddingValues(15.dp),
                modifier = Modifier.weight(1f),
                onClick = { onOpenFiles("/apps") }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        tint = BaseOsColors.InkPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "App Store",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                            color = BaseOsColors.InkPrimary
                        )
                        Text(
                            text = "Get .bapp apps",
                            style = MaterialTheme.typography.bodySmall,
                            color = BaseOsColors.InkSecondary
                        )
                    }
                }
                if (!status.sdReady) {
                    Spacer(Modifier.height(6.dp))
                    SdRequiredChip()
                }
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
        modifier = modifier,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = BaseOsColors.InkPrimary,
                modifier = Modifier.size(22.dp)
            )
            when {
                showSosDot -> Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(BaseOsColors.SosRed)
                )
                showSdRequired -> SdRequiredChip()
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = BaseOsColors.InkPrimary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = BaseOsColors.InkSecondary
        )
    }
}
