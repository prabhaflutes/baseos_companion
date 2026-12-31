package com.baseos.companion.ui.screens.contacts

import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.baseos.companion.data.api.CallLogType
import com.baseos.companion.data.api.ContactRecord
import com.baseos.companion.data.api.SpeedDialSlot
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.service.MediaExportHelper
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular
import com.baseos.companion.util.TimeFormat
import com.baseos.companion.util.VcfAndCsvUtils
import kotlinx.coroutines.launch

@Composable
fun ContactsScreen(
    uiState: AppUiState,
    onUpdateSlot: (SpeedDialSlot) -> Unit,
    onRefreshCallLog: () -> Unit,
    onSyncContactsVcf: suspend (List<ContactRecord>) -> Result<String>,
    onOpenAlerts: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editingSlot by remember { mutableStateOf<SpeedDialSlot?>(null) }
    var previewName by remember { mutableStateOf("Mum") }
    var previewNumber by remember { mutableStateOf("+919800000002") }

    fun readAndroidContacts(): List<ContactRecord> {
        val list = mutableListOf<ContactRecord>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, null
            )?.use { c ->
                while (c.moveToNext() && list.size < 250) {
                    val name = c.getString(0)?.trim().orEmpty()
                    val num = c.getString(1)?.trim().orEmpty()
                    if (num.isNotBlank()) list.add(ContactRecord(name.ifBlank { num }, num))
                }
            }
        }
        return list
    }

    fun doSync() {
        scope.launch {
            val contacts = readAndroidContacts().ifEmpty {
                uiState.settings.speedDial.filter { it.number.isNotBlank() }.map { ContactRecord(it.label, it.number) }
            }
            onSyncContactsVcf(contacts).onSuccess(onMessage).onFailure { onMessage(it.message ?: "Sync failed") }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) doSync() else onMessage("Contacts permission optional — syncing Speed Dial instead")
    }

    LaunchedEffect(Unit) { onRefreshCallLog() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Contacts & Calls", style = MaterialTheme.typography.headlineLarge, color = BaseOsColors.InkPrimary)

        // Smart Contact Sync (/contacts.vcf) + 240x240 Handset Caller-ID Preview
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("Smart Contact Sync (/contacts.vcf)", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text("Diff-based ASCII-safe VCF sync prevents duplicates & garbled bitmap glyphs.", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))

            // 240x240-ratio Handset Caller-ID Preview Box
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .background(Brush.verticalGradient(listOf(Color(0xFF0F5A2B), Color(0xFF15803D))), RoundedCornerShape(16.dp))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("INCOMING CALL", fontSize = 8.sp, color = Color(0xFFBBF7D0), letterSpacing = 0.6.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            VcfAndCsvUtils.toAsciiSafeName(previewName, 16),
                            fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center, maxLines = 2
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(VcfAndCsvUtils.normalizePhone(previewNumber), style = MaterialTheme.typography.labelSmall.tabular(), fontSize = 9.sp, color = Color(0xFFD1FAE5))
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                                doSync()
                            } else {
                                permLauncher.launch(Manifest.permission.READ_CONTACTS)
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Sync, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Sync VCF", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val list = readAndroidContacts().ifEmpty {
                                uiState.settings.speedDial.filter { it.number.isNotBlank() }.map { ContactRecord(it.label, it.number) }
                            }
                            val vcf = VcfAndCsvUtils.formatVcf(list).toByteArray(Charsets.UTF_8)
                            MediaExportHelper.saveDownloadToPhone(context, "contacts_backup.vcf", vcf)
                                .onSuccess(onMessage).onFailure { onMessage(it.message ?: "Export failed") }
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Export VCF", color = BaseOsColors.InkPrimary, maxLines = 1) }
                }
            }
        }

        // Editable Speed Dial Slots 1-9
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(vertical = 8.dp)) {
            Text("Speed Dial (Slots 1–9)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            uiState.settings.speedDial.forEachIndexed { idx, slot ->
                if (idx > 0) HorizontalDivider(color = BaseOsColors.BorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        previewName = slot.label
                        previewNumber = slot.number.ifBlank { "+91980000000${slot.slot}" }
                        editingSlot = slot
                    }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(modifier = Modifier.size(36.dp).background(if (slot.slot == 1) BaseOsColors.ChipNeutral else BaseOsColors.ForestGreenSoft, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        Text("${slot.slot}", style = MaterialTheme.typography.titleMedium.tabular(), color = if (slot.slot == 1) BaseOsColors.InkPrimary else BaseOsColors.ForestGreen)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(slot.label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(slot.number.ifBlank { if (slot.slot == 1) "Voicemail" else "Tap to assign number" }, style = MaterialTheme.typography.bodySmall.tabular(), color = BaseOsColors.InkSecondary)
                    }
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit slot ${slot.slot}", tint = BaseOsColors.InkMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Call Log (/calllog.txt) Viewer + Export CSV
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Call Log (/calllog.txt)", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = {
                    val csv = VcfAndCsvUtils.formatCallLogCsv(uiState.callLog).toByteArray(Charsets.UTF_8)
                    MediaExportHelper.saveDownloadToPhone(context, "vachika_calllog.csv", csv)
                        .onSuccess(onMessage).onFailure { onMessage(it.message ?: "Export failed") }
                }) {
                    Icon(Icons.Outlined.Download, null, modifier = Modifier.size(15.dp), tint = BaseOsColors.ForestGreen)
                    Spacer(Modifier.width(4.dp))
                    Text("Export CSV", fontSize = 12.sp, color = BaseOsColors.ForestGreen)
                }
            }
            if (uiState.callLog.isEmpty()) {
                Text("No call log entries yet.", style = MaterialTheme.typography.bodySmall)
            } else {
                uiState.callLog.forEachIndexed { idx, entry ->
                    if (idx > 0) HorizontalDivider(color = BaseOsColors.BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val (icon, tint) = when (entry.type) {
                            CallLogType.INCOMING -> Icons.AutoMirrored.Rounded.CallReceived to BaseOsColors.ForestGreen
                            CallLogType.OUTGOING -> Icons.AutoMirrored.Rounded.CallMade to BaseOsColors.InkPrimary
                            CallLogType.MISSED -> Icons.AutoMirrored.Rounded.CallMissed to BaseOsColors.AmberFg
                        }
                        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.name, style = MaterialTheme.typography.titleSmall)
                            Text("${entry.number} · ${TimeFormat.formatRelativeAgo(entry.timestampMs)}", style = MaterialTheme.typography.bodySmall.tabular(), color = BaseOsColors.InkSecondary)
                        }
                        Text(
                            if (entry.durationSec > 0) "${entry.durationSec / 60}:${(entry.durationSec % 60).toString().padStart(2, '0')}" else "Missed",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = if (entry.type == CallLogType.MISSED) BaseOsColors.AmberFg else BaseOsColors.InkSecondary
                        )
                    }
                }
            }
        }

        BaseOsCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp), onClick = onOpenAlerts) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Notifications, contentDescription = null, tint = BaseOsColors.ForestGreen)
                Column(modifier = Modifier.weight(1f)) {
                    Text("VIP Alert Filters", style = MaterialTheme.typography.titleSmall)
                    Text("Choose which contacts forward WhatsApp, Telegram, Instagram & SMS alerts", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    editingSlot?.let { slot ->
        var label by remember(slot) { mutableStateOf(slot.label) }
        var number by remember(slot) { mutableStateOf(slot.number) }
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            containerColor = BaseOsColors.SurfaceCard, shape = RoundedCornerShape(22.dp),
            title = { Text("Speed Dial Slot ${slot.slot}") },
            text = {
                Column {
                    OutlinedTextField(value = label, onValueChange = { label = it.take(12) }, label = { Text("Keypad label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = number, onValueChange = { number = it.take(20) }, label = { Text("Phone number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { onUpdateSlot(slot.copy(label = label.ifBlank { "slot ${slot.slot}" }, number = number.trim())); editingSlot = null }, colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen), shape = RoundedCornerShape(999.dp)) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingSlot = null }) { Text("Cancel") } }
        )
    }
}
