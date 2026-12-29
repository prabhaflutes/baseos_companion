package com.baseos.companion.ui.screens.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.baseos.companion.data.api.SpeedDialSlot
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular

@Composable
fun ContactsScreen(
    uiState: AppUiState,
    onUpdateSlot: (SpeedDialSlot) -> Unit,
    onOpenAlerts: () -> Unit
) {
    var editingSlot by remember { mutableStateOf<SpeedDialSlot?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Contacts & Speed Dial",
            style = MaterialTheme.typography.headlineLarge,
            color = BaseOsColors.InkPrimary
        )
        Text(
            text = "Hold keys 2–9 on the handset or Remote Control to dial instantly. Labels stay synced with your keypad.",
            style = MaterialTheme.typography.bodyMedium
        )

        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(vertical = 8.dp)) {
            uiState.settings.speedDial.forEachIndexed { idx, slot ->
                if (idx > 0) {
                    HorizontalDivider(color = BaseOsColors.BorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingSlot = slot }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(
                                if (slot.slot == 1) BaseOsColors.ChipNeutral else BaseOsColors.ForestGreenSoft,
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${slot.slot}",
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = if (slot.slot == 1) BaseOsColors.InkPrimary else BaseOsColors.ForestGreen
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(slot.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            text = slot.number.ifBlank { if (slot.slot == 1) "Voicemail" else "Tap to assign number" },
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = BaseOsColors.InkSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit slot ${slot.slot}",
                        tint = BaseOsColors.InkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Shortcut to VIP Alerts filters
        BaseOsCard(
            cornerRadius = 20.dp,
            contentPadding = PaddingValues(16.dp),
            onClick = onOpenAlerts
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Outlined.Notifications, contentDescription = null, tint = BaseOsColors.ForestGreen)
                Column(modifier = Modifier.weight(1f)) {
                    Text("VIP Alert Filters", style = MaterialTheme.typography.titleSmall)
                    Text("Choose which contacts forward WhatsApp, Telegram & Instagram alerts", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    editingSlot?.let { slot ->
        var label by remember(slot) { mutableStateOf(slot.label) }
        var number by remember(slot) { mutableStateOf(slot.number) }
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Speed Dial Slot ${slot.slot}") },
            text = {
                Column {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it.take(12) },
                        label = { Text("Keypad label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = number,
                        onValueChange = { number = it.take(20) },
                        label = { Text("Phone number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSlot(slot.copy(label = label.ifBlank { "slot ${slot.slot}" }, number = number.trim()))
                        editingSlot = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingSlot = null }) { Text("Cancel") }
            }
        )
    }
}
