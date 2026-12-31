package com.baseos.companion.ui.screens.alarms

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.data.api.AlarmItem
import com.baseos.companion.data.api.SosConfig
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.components.BaseOsCircleButton
import com.baseos.companion.ui.screens.alerts.GreenSwitch
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular
import com.baseos.companion.util.TimeFormat
import kotlinx.coroutines.delay
import java.util.Locale

private val DAY_LABELS = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")

@Composable
fun AlarmsSosScreen(
    uiState: AppUiState,
    onBack: () -> Unit,
    onSaveAlarm: (AlarmItem) -> Unit,
    onDeleteAlarm: (String) -> Unit,
    onUpdateSosConfig: (SosConfig) -> Unit,
    onRunSilentSosCheck: () -> Unit
) {
    val context = LocalContext.current
    var showAddAlarm by remember { mutableStateOf(false) }

    // Countdown Timer state
    var timerTotalSec by remember { mutableIntStateOf(300) } // 5m default
    var timerRemainingSec by remember { mutableIntStateOf(300) }
    var timerRunning by remember { mutableStateOf(false) }
    var showCustomTimer by remember { mutableStateOf(false) }

    LaunchedEffect(timerRunning) {
        while (timerRunning && timerRemainingSec > 0) {
            delay(1000L)
            timerRemainingSec = (timerRemainingSec - 1).coerceAtLeast(0)
            if (timerRemainingSec == 0) timerRunning = false
        }
    }

    val sos = uiState.settings.sosConfig
    var sosName by remember(sos.primaryName) { mutableStateOf(sos.primaryName) }
    var sosNumber by remember(sos.primaryNumber) { mutableStateOf(sos.primaryNumber) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BaseOsCircleButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                }
                Text("Alarms & SOS", style = MaterialTheme.typography.headlineSmall)
            }
            BaseOsCircleButton(onClick = { showAddAlarm = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Alarm", tint = BaseOsColors.ForestGreen, modifier = Modifier.size(22.dp))
            }
        }

        // Alarms CRUD Card
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Handset Alarms", style = MaterialTheme.typography.titleMedium)
                Text("${uiState.settings.alarms.count { it.enabled }} active", style = MaterialTheme.typography.labelMedium.tabular(), color = BaseOsColors.ForestGreen)
            }
            Spacer(Modifier.height(8.dp))
            if (uiState.settings.alarms.isEmpty()) {
                Text("No alarms yet. Tap + to add one.", style = MaterialTheme.typography.bodySmall)
            } else {
                uiState.settings.alarms.forEachIndexed { idx, alarm ->
                    if (idx > 0) HorizontalDivider(color = BaseOsColors.BorderSubtle, modifier = Modifier.padding(vertical = 10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).clickable {
                                    TimePickerDialog(
                                        context,
                                        { _, h, m -> onSaveAlarm(alarm.copy(hour = h, minute = m)) },
                                        alarm.hour, alarm.minute, false
                                    ).show()
                                }
                            ) {
                                Text(
                                    TimeFormat.formatTime12h(alarm.hour, alarm.minute),
                                    style = MaterialTheme.typography.headlineSmall.tabular().copy(fontSize = 22.sp),
                                    color = if (alarm.enabled) BaseOsColors.InkPrimary else BaseOsColors.InkMuted
                                )
                                Text(alarm.label, style = MaterialTheme.typography.bodySmall, color = BaseOsColors.InkSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GreenSwitch(checked = alarm.enabled, onCheckedChange = { onSaveAlarm(alarm.copy(enabled = it)) })
                                IconButton(onClick = { onDeleteAlarm(alarm.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = BaseOsColors.InkMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DAY_LABELS.forEach { (dayNum, label) ->
                                val active = dayNum in alarm.repeatDays
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(if (active) BaseOsColors.ForestGreenSoft else BaseOsColors.ChipNeutral)
                                        .clickable {
                                            val nextDays = if (active) alarm.repeatDays - dayNum else (alarm.repeatDays + dayNum).sorted()
                                            onSaveAlarm(alarm.copy(repeatDays = nextDays))
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (active) BaseOsColors.ForestGreen else BaseOsColors.InkMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Countdown Timer Card
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("Countdown Timer", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Text(
                text = String.format(Locale.US, "%02d:%02d", timerRemainingSec / 60, timerRemainingSec % 60),
                style = MaterialTheme.typography.headlineLarge.tabular().copy(fontSize = 40.sp),
                color = if (timerRunning) BaseOsColors.ForestGreen else BaseOsColors.InkPrimary,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 5, 10, 25).forEach { mins ->
                    val selected = timerTotalSec == mins * 60
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) BaseOsColors.ForestGreen else BaseOsColors.ChipNeutral,
                        onClick = {
                            timerRunning = false
                            timerTotalSec = mins * 60
                            timerRemainingSec = mins * 60
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                            Text("${mins}m", style = MaterialTheme.typography.labelMedium.tabular(), color = if (selected) Color.White else BaseOsColors.InkPrimary)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = BaseOsColors.ChipNeutral,
                    onClick = { showCustomTimer = true }
                ) {
                    Text("Custom", modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { timerRunning = !timerRunning },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(if (timerRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (timerRunning) "Pause" else "Start")
                }
                OutlinedButton(
                    onClick = { timerRunning = false; timerRemainingSec = timerTotalSec },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, BaseOsColors.BorderStrong),
                    modifier = Modifier.height(46.dp)
                ) {
                    Icon(Icons.Outlined.RestartAlt, null, modifier = Modifier.size(18.dp), tint = BaseOsColors.InkPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", color = BaseOsColors.InkPrimary)
                }
            }
        }

        // SOS Setup Card (red #DC2626 strictly reserved for SOS badge)
        BaseOsCard(cornerRadius = 22.dp, borderColor = BaseOsColors.SosRed.copy(alpha = 0.25f), contentPadding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = BaseOsColors.SosRed, modifier = Modifier.size(20.dp))
                Text("SOS Safety Setup", style = MaterialTheme.typography.titleMedium, color = BaseOsColors.InkPrimary)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = sosName, onValueChange = { sosName = it.take(24) },
                label = { Text("Primary SOS contact") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = sosNumber, onValueChange = { sosNumber = it.take(20) },
                label = { Text("SOS phone number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Emergency Siren Tone", style = MaterialTheme.typography.titleSmall)
                GreenSwitch(checked = sos.sirenEnabled, onCheckedChange = { onUpdateSosConfig(sos.copy(sirenEnabled = it)) })
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onUpdateSosConfig(sos.copy(primaryName = sosName, primaryNumber = sosNumber)) },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.InkPrimary),
                    modifier = Modifier.weight(1f)
                ) { Text("Save Contact") }
                OutlinedButton(
                    onClick = onRunSilentSosCheck,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, BaseOsColors.ForestGreen),
                    modifier = Modifier.weight(1f)
                ) { Text("Silent Check", color = BaseOsColors.ForestGreen) }
            }
            sos.lastCheckMs?.let { ts ->
                Spacer(Modifier.height(6.dp))
                Text(
                    "Last check: ${if (sos.lastCheckOk == true) "OK" else "Unreachable"} (${TimeFormat.formatRelativeAgo(ts)})",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = if (sos.lastCheckOk == true) BaseOsColors.ForestGreen else BaseOsColors.AmberFg
                )
            }
        }
    }

    if (showAddAlarm) {
        var label by remember { mutableStateOf("Alarm") }
        var hour by remember { mutableIntStateOf(7) }
        var minute by remember { mutableIntStateOf(30) }
        AlertDialog(
            onDismissRequest = { showAddAlarm = false },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("New Alarm") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it.take(24) }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = {
                        TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, false).show()
                    }, shape = RoundedCornerShape(999.dp)) {
                        Text("Time: ${TimeFormat.formatTime12h(hour, minute)}", style = MaterialTheme.typography.labelLarge.tabular())
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveAlarm(AlarmItem("a-${System.currentTimeMillis()}", hour, minute, label.ifBlank { "Alarm" }, listOf(1, 2, 3, 4, 5), true))
                        showAddAlarm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddAlarm = false }) { Text("Cancel") } }
        )
    }

    if (showCustomTimer) {
        var minsInput by remember { mutableStateOf("15") }
        AlertDialog(
            onDismissRequest = { showCustomTimer = false },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Custom Timer (Minutes)") },
            text = {
                OutlinedTextField(
                    value = minsInput, onValueChange = { if (it.all(Char::isDigit)) minsInput = it.take(3) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("Minutes") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val m = minsInput.toIntOrNull()?.coerceIn(1, 180) ?: 5
                        timerRunning = false
                        timerTotalSec = m * 60
                        timerRemainingSec = m * 60
                        showCustomTimer = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { showCustomTimer = false }) { Text("Cancel") } }
        )
    }
}
