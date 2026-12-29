package com.baseos.companion.ui.screens.alerts

import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.baseos.companion.data.api.AppAlertRule
import com.baseos.companion.data.api.FilterMode
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.theme.BaseOsColors

/**
 * Contact Filter Bottom Sheet matching PDF Page 4 (`All Contacts`, `Selected Contacts` with green border,
 * VIP contact editor, `Mute Group Chats`, and `Done`).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContactFilterSheet(
    rule: AppAlertRule,
    onDismiss: () -> Unit,
    onSave: (AppAlertRule) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var mode by remember(rule) { mutableStateOf(rule.mode) }
    var muteGroups by remember(rule) { mutableStateOf(rule.muteGroupChats) }
    var vipList by remember(rule) { mutableStateOf(rule.vipContacts) }
    var manualName by remember { mutableStateOf("") }

    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.query(uri, arrayOf(ContactsContract.Contacts.DISPLAY_NAME), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val name = c.getString(0)?.trim()
                        if (!name.isNullOrEmpty() && name !in vipList) {
                            vipList = vipList + name
                        }
                    }
                }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) contactPicker.launch(null)
    }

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
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = rule.appId.displayName,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp),
                color = BaseOsColors.InkPrimary
            )

            // Option 1: All Contacts
            FilterRadioCard(
                selected = mode == FilterMode.ALL_CONTACTS,
                title = "All Contacts",
                subtitle = "Every personal chat",
                onClick = { mode = FilterMode.ALL_CONTACTS }
            )

            // Option 2: Selected Contacts (forest green border when active)
            FilterRadioCard(
                selected = mode == FilterMode.SELECTED_CONTACTS,
                title = "Selected Contacts",
                subtitle = "VIP list, ${vipList.size} ${if (vipList.size == 1) "person" else "people"}",
                onClick = { mode = FilterMode.SELECTED_CONTACTS }
            )

            // VIP Editor (shown when Selected Contacts is chosen)
            if (mode == FilterMode.SELECTED_CONTACTS) {
                BaseOsCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp), elevation = 0.dp) {
                    if (vipList.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            vipList.forEach { name ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = BaseOsColors.ForestGreenSoft,
                                    border = BorderStroke(1.dp, BaseOsColors.MintBannerBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(name, style = MaterialTheme.typography.labelMedium, color = BaseOsColors.ForestGreen)
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove $name",
                                            tint = BaseOsColors.ForestGreen,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable { vipList = vipList.filterNot { it == name } }
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manualName,
                            onValueChange = { manualName = it.take(30) },
                            placeholder = { Text("Add VIP name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val clean = manualName.trim()
                                if (clean.isNotEmpty() && clean !in vipList) {
                                    vipList = vipList + clean
                                    manualName = ""
                                }
                            }
                        ) {
                            Text("Add", color = BaseOsColors.ForestGreen, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = BaseOsColors.ChipNeutral,
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                                contactPicker.launch(null)
                            } else {
                                permLauncher.launch(Manifest.permission.READ_CONTACTS)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp), tint = BaseOsColors.InkPrimary)
                            Text("Pick from Phone Contacts", style = MaterialTheme.typography.labelMedium, color = BaseOsColors.InkPrimary)
                        }
                    }
                }
            }

            // Mute Group Chats
            BaseOsCard(cornerRadius = 18.dp, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), elevation = 1.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Mute Group Chats",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        color = BaseOsColors.InkPrimary
                    )
                    GreenSwitch(checked = muteGroups, onCheckedChange = { muteGroups = it })
                }
            }

            Spacer(Modifier.height(4.dp))

            // Done Button
            Button(
                onClick = {
                    onSave(rule.copy(mode = mode, muteGroupChats = muteGroups, vipContacts = vipList))
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun FilterRadioCard(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    BaseOsCard(
        cornerRadius = 18.dp,
        borderColor = if (selected) BaseOsColors.ForestGreen else BaseOsColors.BorderSubtle,
        elevation = if (selected) 2.dp else 1.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (selected) 6.5.dp else 2.dp,
                        color = if (selected) BaseOsColors.ForestGreen else BaseOsColors.InkMuted,
                        shape = CircleShape
                    )
                    .background(Color.White)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                    color = BaseOsColors.InkPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = BaseOsColors.InkSecondary
                )
            }
        }
    }
}
