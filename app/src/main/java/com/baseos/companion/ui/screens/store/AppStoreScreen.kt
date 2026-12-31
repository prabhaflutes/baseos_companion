package com.baseos.companion.ui.screens.store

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.SdCardAlert
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.data.api.StoreAppItem
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.components.BaseOsCircleButton
import com.baseos.companion.ui.components.NoSdBadge
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular
import com.baseos.companion.util.TimeFormat

@Composable
fun AppStoreScreen(
    uiState: AppUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onInstall: (StoreAppItem) -> Unit,
    onUninstall: (StoreAppItem) -> Unit,
    onEnableDemoSd: () -> Unit
) {
    LaunchedEffect(uiState.status.sdReady) { onRefresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BaseOsCircleButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("App Store", style = MaterialTheme.typography.headlineSmall)
                    Text("Zero-reboot .bapp apps · SHA-256 verified", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (!uiState.status.sdReady) NoSdBadge()
        }

        if (!uiState.status.sdReady) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = BaseOsColors.AmberBg,
                border = BorderStroke(1.dp, BaseOsColors.AmberBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.SdCardAlert, null, tint = BaseOsColors.AmberFg)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("SD Card Required", style = MaterialTheme.typography.titleSmall, color = BaseOsColors.AmberFg)
                        Text("Insert a microSD card (or enable Demo SD) to install `.bapp` mini-apps into `/apps/`.", style = MaterialTheme.typography.bodySmall)
                    }
                    if (uiState.settings.demoMode) {
                        Button(
                            onClick = onEnableDemoSd,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) { Text("Enable", fontSize = 12.sp) }
                    }
                }
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(uiState.storeApps, key = { it.id }) { app ->
                BaseOsCard(cornerRadius = 20.dp, contentPadding = PaddingValues(15.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier.size(46.dp).background(Color(0xFFEEF2FF), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Inventory2, null, tint = Color(0xFF4F46E5), modifier = Modifier.size(24.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(app.name, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp))
                                if (app.isInstalled) {
                                    Surface(shape = RoundedCornerShape(999.dp), color = if (app.hasUpdate) BaseOsColors.AmberBg else BaseOsColors.ForestGreenSoft) {
                                        Text(
                                            if (app.hasUpdate) "Update" else "Installed",
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (app.hasUpdate) BaseOsColors.AmberFg else BaseOsColors.ForestGreen
                                        )
                                    }
                                }
                            }
                            Text(app.description, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            Spacer(Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.VerifiedUser, null, modifier = Modifier.size(12.dp), tint = BaseOsColors.ForestGreen)
                                Text(
                                    "v${app.version} · ${TimeFormat.formatBytes(app.sizeBytes.toLong())} · ${app.fileName}",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = BaseOsColors.InkMuted
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when {
                            !app.isInstalled -> Button(
                                onClick = { onInstall(app) },
                                enabled = uiState.status.sdReady,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp)
                            ) { Text("Install", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                            app.hasUpdate -> {
                                Button(
                                    onClick = { onInstall(app) },
                                    enabled = uiState.status.sdReady,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                    modifier = Modifier.height(36.dp)
                                ) { Text("Update to v${app.version}", fontSize = 13.sp) }
                                OutlinedButton(
                                    onClick = { onUninstall(app) },
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(36.dp)
                                ) { Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(16.dp), tint = BaseOsColors.CallEndMuted) }
                            }
                            else -> OutlinedButton(
                                onClick = { onUninstall(app) },
                                enabled = uiState.status.sdReady,
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp)
                            ) { Text("Uninstall", fontSize = 13.sp, color = BaseOsColors.CallEndMuted) }
                        }
                    }
                }
            }
        }
    }
}
