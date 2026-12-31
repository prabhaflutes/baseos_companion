package com.baseos.companion.ui.screens.lora

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.components.BaseOsCircleButton
import com.baseos.companion.ui.components.CallActiveBanner
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular
import com.baseos.companion.util.TimeFormat

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoRaMessengerScreen(
    uiState: AppUiState,
    onBack: () -> Unit,
    onSend: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val queuedCount = uiState.loraMessages.count { it.status == "QUEUED" }
    val maxBytes = 120

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BaseOsCircleButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("LoRa Console", style = MaterialTheme.typography.headlineSmall)
                    Text("E22-900M22S · IN865 off-grid", style = MaterialTheme.typography.bodySmall)
                }
            }
            Surface(shape = RoundedCornerShape(999.dp), color = BaseOsColors.ForestGreenSoft, border = BorderStroke(1.dp, BaseOsColors.MintBannerBorder)) {
                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.CellTower, null, modifier = Modifier.size(14.dp), tint = BaseOsColors.ForestGreen)
                    Text("866.2 MHz", style = MaterialTheme.typography.labelSmall.tabular().copy(fontWeight = FontWeight.SemiBold), color = BaseOsColors.ForestGreen)
                }
            }
        }

        CallActiveBanner(visible = uiState.isCallBannerVisible)

        if (queuedCount > 0) {
            Surface(shape = RoundedCornerShape(14.dp), color = BaseOsColors.AmberBg, border = BorderStroke(1.dp, BaseOsColors.AmberBorder), modifier = Modifier.fillMaxWidth()) {
                Text(
                    "$queuedCount packet(s) queued — will transmit once HFP call ends.",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = BaseOsColors.AmberFg
                )
            }
        }

        // RSSI / SNR Signal History Strip
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            val latest = uiState.loraMessages.lastOrNull()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Signal History", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (latest != null) "${latest.rssiDbm} dBm · SNR ${latest.snrDb} dB" else "No packets",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = BaseOsColors.ForestGreen
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                uiState.loraMessages.takeLast(12).forEach { msg ->
                    // Map RSSI (-120..-60) into bar height 0.2..1.0
                    val norm = ((msg.rssiDbm + 120f) / 60f).coerceIn(0.2f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(norm)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(if (msg.direction == "TX") BaseOsColors.ForestGreen else Color(0xFF0284C7))
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("■ TX", fontSize = 11.sp, color = BaseOsColors.ForestGreen)
                Text("■ RX", fontSize = 11.sp, color = Color(0xFF0284C7))
            }
        }

        // Canned Check-in Beacons
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("Quick Check-in Beacons", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Reached safely", "Call me", "Send GPS pin", "Need help").forEach { beacon ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (beacon == "Need help") BaseOsColors.AmberBg else BaseOsColors.ForestGreenSoft,
                        border = BorderStroke(1.dp, if (beacon == "Need help") BaseOsColors.AmberBorder else BaseOsColors.MintBannerBorder),
                        onClick = { onSend(beacon) }
                    ) {
                        Text(
                            beacon,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (beacon == "Need help") BaseOsColors.AmberFg else BaseOsColors.ForestGreen
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.toByteArray(Charsets.UTF_8).size <= maxBytes) draft = it },
                label = { Text("Short packet message") },
                supportingText = {
                    Text(
                        "${draft.toByteArray(Charsets.UTF_8).size} / $maxBytes bytes",
                        style = MaterialTheme.typography.labelSmall.tabular()
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    onSend(draft)
                    draft = ""
                },
                enabled = draft.isNotBlank(),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (uiState.isCallBannerVisible) "Queue Packet" else "Transmit Packet")
            }
        }

        // Delivery ACK Log
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("Packet & ACK Log", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            uiState.loraMessages.reversed().forEachIndexed { idx, msg ->
                if (idx > 0) HorizontalDivider(color = BaseOsColors.BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${msg.direction} · ${TimeFormat.formatRelativeAgo(msg.timestampMs)}",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = BaseOsColors.InkSecondary
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = when (msg.status) {
                                "ACKED", "RECEIVED" -> BaseOsColors.ForestGreenSoft
                                "QUEUED" -> BaseOsColors.AmberBg
                                else -> BaseOsColors.ChipNeutral
                            }
                        ) {
                            Text(
                                msg.status,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = when (msg.status) {
                                    "ACKED", "RECEIVED" -> BaseOsColors.ForestGreen
                                    "QUEUED" -> BaseOsColors.AmberFg
                                    else -> BaseOsColors.InkPrimary
                                }
                            )
                        }
                    }
                    Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = BaseOsColors.InkPrimary)
                    Text("${msg.rssiDbm} dBm · SNR ${msg.snrDb} dB", style = MaterialTheme.typography.labelSmall.tabular(), color = BaseOsColors.InkMuted)
                }
            }
        }
    }
}
