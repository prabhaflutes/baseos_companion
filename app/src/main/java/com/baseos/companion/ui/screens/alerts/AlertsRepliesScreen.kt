package com.baseos.companion.ui.screens.alerts

import android.app.TimePickerDialog
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.baseos.companion.BrandConfig
import com.baseos.companion.data.api.AlertAppId
import com.baseos.companion.data.api.AppAlertRule
import com.baseos.companion.data.api.CapturedAlert
import com.baseos.companion.data.api.KeywordFilterRule
import com.baseos.companion.data.api.QuietHoursConfig
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.service.BaseOsNotificationListener
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.components.BaseOsCircleButton
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular
import com.baseos.companion.util.TimeFormat

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertsRepliesScreen(
    uiState: AppUiState,
    onBack: () -> Unit,
    onToggleForward: (Boolean) -> Unit,
    onToggleAutoPause: (Boolean) -> Unit,
    onToggleDedup: (Boolean) -> Unit,
    onUpdateRule: (AppAlertRule) -> Unit,
    onAddKeywordRule: (KeywordFilterRule) -> Unit,
    onUpdateKeywordRule: (KeywordFilterRule) -> Unit,
    onRemoveKeywordRule: (String) -> Unit,
    onAddQuickReply: (String) -> Unit,
    onRemoveQuickReply: (String) -> Unit,
    onToggleCustomT9: (Boolean) -> Unit,
    onUpdateQuietHours: (QuietHoursConfig) -> Unit,
    onSendTestMessage: () -> Unit,
    onQuickReplyToAlert: (alertId: String, text: String) -> Unit,
    onResendAlert: (CapturedAlert) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var listenerEnabled by remember { mutableStateOf(BaseOsNotificationListener.isAccessEnabled(context)) }
    var editingRule by remember { mutableStateOf<AppAlertRule?>(null) }
    var showAddReply by remember { mutableStateOf(false) }
    var showAddKeyword by remember { mutableStateOf(false) }
    var showRelayLog by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerEnabled = BaseOsNotificationListener.isAccessEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val settings = uiState.settings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BaseOsCircleButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = BaseOsColors.InkPrimary, modifier = Modifier.size(20.dp))
            }
            Text("Alerts & Replies", style = MaterialTheme.typography.headlineSmall)
        }

        if (!listenerEnabled) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = BaseOsColors.AmberBg,
                border = BorderStroke(1.dp, BaseOsColors.AmberBorder),
                onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = BaseOsColors.AmberFg)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable Notification Access", style = MaterialTheme.typography.titleSmall, color = BaseOsColors.AmberFg)
                        Text(
                            "Tap to let ${BrandConfig.APP_NAME} capture WhatsApp, Telegram, Instagram, SMS & OTPs live — even in Demo Mode.",
                            style = MaterialTheme.typography.bodySmall, color = BaseOsColors.InkPrimary
                        )
                    }
                }
            }
        }

        // Master Toggles Card (with Duplicate Message Deduplication)
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(0.dp)) {
            ToggleRow("Forward to Handset", settings.forwardAlerts, onToggleForward)
            HorizontalDivider(color = BaseOsColors.BorderSubtle)
            ToggleRow("Auto-Pause During HFP Call", settings.autoPauseOnCall, onToggleAutoPause)
            HorizontalDivider(color = BaseOsColors.BorderSubtle)
            ToggleRow("Suppress Duplicate Re-Posts", settings.dedupAlerts, onToggleDedup)
        }

        // Messaging Apps Card (now includes SMS + per-app rate limit chip)
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(vertical = 12.dp)) {
            Text("Messaging Apps", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Spacer(Modifier.height(4.dp))
            settings.rules.forEachIndexed { idx, rule ->
                if (idx > 0) HorizontalDivider(color = BaseOsColors.BorderSubtle, modifier = Modifier.padding(horizontal = 16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { editingRule = rule }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(40.dp).background(BaseOsColors.ChipNeutral, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Text(rule.appId.shortBadge, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.appId.displayName, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
                        Spacer(Modifier.height(4.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(shape = RoundedCornerShape(999.dp), color = BaseOsColors.ChipNeutral, onClick = { editingRule = rule }) {
                                Text("${rule.filterSummary()} ▾", modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall)
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = BaseOsColors.ForestGreenSoft,
                                onClick = {
                                    val next = when (rule.maxPerMinute) {
                                        3 -> 6
                                        6 -> 12
                                        12 -> 0
                                        else -> 3
                                    }
                                    onUpdateRule(rule.copy(maxPerMinute = next))
                                }
                            ) {
                                Text(
                                    if (rule.maxPerMinute == 0) "No cap" else "${rule.maxPerMinute}/min",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = BaseOsColors.ForestGreen
                                )
                            }
                            if (rule.appId == AlertAppId.WHATSAPP) {
                                Text("Groups: ${if (rule.muteGroupChats) "OFF" else "ON"}", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = BaseOsColors.InkSecondary)
                            }
                        }
                    }
                    GreenSwitch(checked = rule.enabled, onCheckedChange = { onUpdateRule(rule.copy(enabled = it)) })
                }
            }
        }

        // Custom Keyword & Regex Filter Rules Card
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Keyword & Regex Rules", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                TextButton(onClick = { showAddKeyword = true }) {
                    Text("+ Add", color = BaseOsColors.ForestGreen, fontWeight = FontWeight.SemiBold)
                }
            }
            settings.keywordRules.forEachIndexed { idx, kw ->
                if (idx > 0) HorizontalDivider(color = BaseOsColors.BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${kw.label}${if (kw.isRegex) " · regex" else ""}", style = MaterialTheme.typography.titleSmall)
                        Text(kw.pattern, style = MaterialTheme.typography.bodySmall, color = BaseOsColors.InkSecondary, maxLines = 1)
                    }
                    GreenSwitch(checked = kw.enabled, onCheckedChange = { onUpdateKeywordRule(kw.copy(enabled = it)) })
                    Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = BaseOsColors.InkMuted, modifier = Modifier.size(16.dp).clickable { onRemoveKeywordRule(kw.id) })
                }
            }
        }

        // Handset Quick Replies Card
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("Handset Quick Replies", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                settings.quickReplies.forEach { reply ->
                    Surface(shape = RoundedCornerShape(999.dp), color = BaseOsColors.SurfaceCard, border = BorderStroke(1.dp, BaseOsColors.BorderSubtle)) {
                        Row(modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(reply, style = MaterialTheme.typography.labelMedium)
                            Icon(Icons.Rounded.Close, contentDescription = "Remove $reply", tint = BaseOsColors.InkMuted, modifier = Modifier.size(14.dp).clickable { onRemoveQuickReply(reply) })
                        }
                    }
                }
                Surface(shape = RoundedCornerShape(999.dp), color = BaseOsColors.ForestGreenSoft, border = BorderStroke(1.dp, BaseOsColors.MintBannerBorder), onClick = { showAddReply = true }) {
                    Text("+ Add Reply", modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = BaseOsColors.ForestGreen)
                }
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = BaseOsColors.BorderSubtle)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Allow Custom T9 Reply", style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
                GreenSwitch(checked = settings.allowCustomT9Reply, onCheckedChange = onToggleCustomT9)
            }
        }

        // Quiet Hours Card
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.clickable {
                    TimePickerDialog(context, { _, h, m ->
                        val next = settings.quietHours.copy(startHour = h, startMinute = m)
                        onUpdateQuietHours(next)
                        TimePickerDialog(context, { _, eh, em -> onUpdateQuietHours(next.copy(endHour = eh, endMinute = em)) }, settings.quietHours.endHour, settings.quietHours.endMinute, false).show()
                    }, settings.quietHours.startHour, settings.quietHours.startMinute, false).show()
                }) {
                    Text("Quiet Hours", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text("${TimeFormat.formatTime12h(settings.quietHours.startHour, settings.quietHours.startMinute)} – ${TimeFormat.formatTime12h(settings.quietHours.endHour, settings.quietHours.endMinute)}", style = MaterialTheme.typography.bodySmall.tabular())
                }
                GreenSwitch(checked = settings.quietHours.enabled, onCheckedChange = { onUpdateQuietHours(settings.quietHours.copy(enabled = it)) })
            }
        }

        Button(
            onClick = onSendTestMessage,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Text("Send Test Message to Handset", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
        }

        // Collapsible Relay Activity Log (Forwarded vs Blocked + Resend + RemoteInput)
        if (uiState.capturedAlerts.isNotEmpty()) {
            BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth().clickable { showRelayLog = !showRelayLog }, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Relay Activity Log (${uiState.capturedAlerts.size})", style = MaterialTheme.typography.titleSmall)
                    Icon(if (showRelayLog) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = BaseOsColors.InkSecondary)
                }
                AnimatedVisibility(visible = showRelayLog) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        uiState.capturedAlerts.take(8).forEachIndexed { idx, alert ->
                            if (idx > 0) HorizontalDivider(color = BaseOsColors.BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${alert.appId.shortBadge} · ${alert.sender}", style = MaterialTheme.typography.titleSmall)
                                    Surface(shape = RoundedCornerShape(999.dp), color = if (alert.forwarded) BaseOsColors.ForestGreenSoft else BaseOsColors.AmberBg) {
                                        Text(
                                            if (alert.forwarded) "Forwarded" else (alert.blockReason ?: "Blocked"),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (alert.forwarded) BaseOsColors.ForestGreen else BaseOsColors.AmberFg
                                        )
                                    }
                                }
                                if (alert.otp != null) {
                                    Text("OTP: ${alert.otp}", style = MaterialTheme.typography.labelMedium.tabular().copy(fontWeight = FontWeight.Bold), color = BaseOsColors.ForestGreen)
                                }
                                Text(alert.text, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(TimeFormat.formatRelativeAgo(alert.timestampMs), style = MaterialTheme.typography.labelSmall.tabular(), color = BaseOsColors.InkMuted)
                                    if (!alert.forwarded) {
                                        Text("· Resend", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = BaseOsColors.ForestGreen, modifier = Modifier.clickable { onResendAlert(alert) })
                                    }
                                }
                                if (alert.repliedWith != null) {
                                    Text("Replied: \"${alert.repliedWith}\"", style = MaterialTheme.typography.labelSmall, color = BaseOsColors.ForestGreen)
                                } else if (alert.canReply) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        settings.quickReplies.take(3).forEach { qr ->
                                            Surface(shape = RoundedCornerShape(999.dp), color = BaseOsColors.ChipNeutral, onClick = { onQuickReplyToAlert(alert.id, qr) }) {
                                                Text("↩ $qr", modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingRule?.let { rule ->
        ContactFilterSheet(rule = rule, onDismiss = { editingRule = null }, onSave = { onUpdateRule(it); editingRule = null })
    }

    if (showAddReply) {
        var newReply by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddReply = false },
            containerColor = BaseOsColors.SurfaceCard, shape = RoundedCornerShape(22.dp),
            title = { Text("Add Quick Reply") },
            text = { OutlinedTextField(value = newReply, onValueChange = { newReply = it.take(40) }, label = { Text("Reply text") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(onClick = { onAddQuickReply(newReply); showAddReply = false }, enabled = newReply.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen), shape = RoundedCornerShape(999.dp)) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddReply = false }) { Text("Cancel") } }
        )
    }

    if (showAddKeyword) {
        var label by remember { mutableStateOf("") }
        var pattern by remember { mutableStateOf("") }
        var isRegex by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddKeyword = false },
            containerColor = BaseOsColors.SurfaceCard, shape = RoundedCornerShape(22.dp),
            title = { Text("Add Keyword / Regex Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it.take(24) }, label = { Text("Rule label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = pattern, onValueChange = { pattern = it.take(80) }, label = { Text("Keyword or Regex") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isRegex, onCheckedChange = { isRegex = it }, colors = CheckboxDefaults.colors(checkedColor = BaseOsColors.ForestGreen))
                        Text("Treat pattern as Regex", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddKeywordRule(KeywordFilterRule("kw-${System.currentTimeMillis()}", label.ifBlank { "Rule" }, pattern.trim(), isRegex, true))
                        showAddKeyword = false
                    },
                    enabled = pattern.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddKeyword = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = BaseOsColors.InkPrimary)
        GreenSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun GreenSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Switch(
        checked = checked, onCheckedChange = onCheckedChange, modifier = modifier.scale(0.9f),
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White, checkedTrackColor = BaseOsColors.ForestGreen,
            uncheckedThumbColor = Color.White, uncheckedTrackColor = BaseOsColors.SwitchOffTrack,
            uncheckedBorderColor = Color.Transparent
        )
    )
}
