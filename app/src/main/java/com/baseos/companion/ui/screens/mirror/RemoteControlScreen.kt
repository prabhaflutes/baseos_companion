package com.baseos.companion.ui.screens.mirror

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.data.api.BaseOsKeys
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.service.ScreenshotSaver
import com.baseos.companion.ui.components.BaseOsCircleButton
import com.baseos.companion.ui.components.CallActiveBanner
import com.baseos.companion.ui.components.DpadArrowTarget
import com.baseos.companion.ui.components.HoldForSosButton
import com.baseos.companion.ui.components.MirrorCanvas
import com.baseos.companion.ui.components.TactileKeyButton
import com.baseos.companion.ui.theme.BaseOsColors
import kotlinx.coroutines.launch

@Composable
fun RemoteControlScreen(
    uiState: AppUiState,
    mirrorBitmap: Bitmap?,
    onBack: () -> Unit,
    onMirrorVisibilityChanged: (Boolean) -> Unit,
    onSendKey: (bit: Int, hold: Boolean) -> Unit,
    onInjectText: (text: String, submit: Boolean) -> Unit,
    onToggleTorch: () -> Unit,
    onTriggerSos: (Boolean) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showTextDialog by remember { mutableStateOf(false) }
    var savingShot by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onMirrorVisibilityChanged(true)
        onDispose { onMirrorVisibilityChanged(false) }
    }

    val slots = remember(uiState.settings.speedDial) {
        uiState.settings.speedDial.associateBy { it.slot }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                BaseOsCircleButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = BaseOsColors.InkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "Remote Control",
                    style = MaterialTheme.typography.headlineSmall,
                    color = BaseOsColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BaseOsCircleButton(
                    onClick = {
                        if (savingShot) return@BaseOsCircleButton
                        val bmp = mirrorBitmap
                        if (bmp == null) {
                            onMessage("No frame ready to capture yet")
                        } else {
                            savingShot = true
                            scope.launch {
                                ScreenshotSaver.saveMirrorScreenshot(context, bmp)
                                    .onSuccess(onMessage)
                                    .onFailure { onMessage("Screenshot failed: ${it.message}") }
                                savingShot = false
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = "Screenshot",
                        tint = BaseOsColors.InkPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                BaseOsCircleButton(onClick = { showTextDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.TextFields,
                        contentDescription = "Text Injector",
                        tint = BaseOsColors.InkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        CallActiveBanner(visible = uiState.isCallBannerVisible)
        Spacer(Modifier.height(10.dp))

        // Live 240x240 Mirror Bezel
        MirrorCanvas(
            bitmap = mirrorBitmap,
            bezelPadding = 8.dp,
            cornerRadius = 22.dp,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(1f),
            overlayContent = {
                if (uiState.isCallBannerVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xD60F5A2B)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Call Active",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Wi-Fi Mirror paused\nfor clear audio",
                                color = Color(0xFFD1FAE5),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }
        )

        Spacer(Modifier.height(16.dp))

        // Soft Keys Row: MENU / CALL / END (muted #7C3A2D) / BACK
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TactileKeyButton(
                label = "MENU",
                cornerRadius = 999.dp,
                height = 42.dp,
                modifier = Modifier.weight(1f),
                onTap = { onSendKey(BaseOsKeys.MENU, false) },
                onHold = { onSendKey(BaseOsKeys.MENU, true) }
            )
            TactileKeyButton(
                label = "CALL",
                cornerRadius = 999.dp,
                height = 42.dp,
                containerColor = BaseOsColors.ForestGreen,
                contentColor = Color.White,
                borderColor = BaseOsColors.ForestGreen,
                modifier = Modifier.weight(1f),
                onTap = { onSendKey(BaseOsKeys.ACTION, false) },
                onHold = { onSendKey(BaseOsKeys.ACTION, true) }
            )
            TactileKeyButton(
                label = "END",
                cornerRadius = 999.dp,
                height = 42.dp,
                containerColor = BaseOsColors.CallEndMuted,
                contentColor = Color.White,
                borderColor = BaseOsColors.CallEndMuted,
                modifier = Modifier.weight(1f),
                onTap = { onSendKey(BaseOsKeys.BACK, false) },
                onHold = { onSendKey(BaseOsKeys.HOME, false) }
            )
            TactileKeyButton(
                label = "BACK",
                cornerRadius = 999.dp,
                height = 42.dp,
                modifier = Modifier.weight(1f),
                onTap = { onSendKey(BaseOsKeys.BACK, false) },
                onHold = { onSendKey(BaseOsKeys.BACK, true) }
            )
        }

        Spacer(Modifier.height(16.dp))

        // Circular D-Pad Wheel
        Surface(
            modifier = Modifier
                .size(144.dp)
                .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.1f)),
            shape = CircleShape,
            color = BaseOsColors.SurfaceCard,
            border = BorderStroke(1.dp, BaseOsColors.BorderSubtle)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                DpadArrowTarget(
                    symbol = "▲",
                    onTap = { onSendKey(BaseOsKeys.UP, false) },
                    onHold = { onSendKey(BaseOsKeys.UP, true) },
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp)
                )
                DpadArrowTarget(
                    symbol = "▼",
                    onTap = { onSendKey(BaseOsKeys.DOWN, false) },
                    onHold = { onSendKey(BaseOsKeys.DOWN, true) },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
                )
                DpadArrowTarget(
                    symbol = "◀",
                    onTap = { onSendKey(BaseOsKeys.LEFT, false) },
                    onHold = { onSendKey(BaseOsKeys.LEFT, true) },
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp)
                )
                DpadArrowTarget(
                    symbol = "▶",
                    onTap = { onSendKey(BaseOsKeys.RIGHT, false) },
                    onHold = { onSendKey(BaseOsKeys.RIGHT, true) },
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)
                )
                TactileKeyButton(
                    label = "OK",
                    height = 58.dp,
                    cornerRadius = 999.dp,
                    containerColor = BaseOsColors.InkPrimary,
                    contentColor = Color.White,
                    borderColor = BaseOsColors.InkPrimary,
                    onTap = { onSendKey(BaseOsKeys.SELECT, false) },
                    onHold = { onSendKey(BaseOsKeys.SELECT, true) },
                    modifier = Modifier.size(58.dp).align(Alignment.Center)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // 3x4 T9 Keypad with editable Speed Dial sublabels
        val rows = listOf(
            listOf(
                Triple("1", slots[1]?.label ?: "voice", BaseOsKeys.T9_1),
                Triple("2", slots[2]?.label ?: "Mum", BaseOsKeys.T9_2),
                Triple("3", slots[3]?.label ?: "Dad", BaseOsKeys.T9_3)
            ),
            listOf(
                Triple("4", slots[4]?.label ?: "Home", BaseOsKeys.T9_4),
                Triple("5", slots[5]?.label ?: "Work", BaseOsKeys.T9_5),
                Triple("6", slots[6]?.label ?: "slot 6", BaseOsKeys.T9_6)
            ),
            listOf(
                Triple("7", slots[7]?.label ?: "slot 7", BaseOsKeys.T9_7),
                Triple("8", slots[8]?.label ?: "slot 8", BaseOsKeys.T9_8),
                Triple("9", slots[9]?.label ?: "slot 9", BaseOsKeys.T9_9)
            ),
            listOf(
                Triple("*", "lock", BaseOsKeys.STAR),
                Triple("0", "space", BaseOsKeys.ZERO),
                Triple("#", "mode", BaseOsKeys.HASH)
            )
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { (label, sub, bit) ->
                        TactileKeyButton(
                            label = label,
                            sublabel = sub,
                            height = 48.dp,
                            cornerRadius = 14.dp,
                            modifier = Modifier.weight(1f),
                            onTap = { onSendKey(bit, false) },
                            onHold = { onSendKey(bit, true) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Bottom Row: AUX1 · Torch + Hold for SOS (#DC2626 ONLY for SOS)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactileKeyButton(
                label = if (uiState.status.torchOn) "AUX1 · Torch ON" else "AUX1 · Torch",
                height = 48.dp,
                cornerRadius = 999.dp,
                containerColor = if (uiState.status.torchOn) BaseOsColors.AmberBg else BaseOsColors.SurfaceCard,
                contentColor = if (uiState.status.torchOn) BaseOsColors.AmberFg else BaseOsColors.InkPrimary,
                borderColor = if (uiState.status.torchOn) BaseOsColors.AmberBorder else BaseOsColors.BorderSubtle,
                modifier = Modifier.weight(0.95f),
                onTap = onToggleTorch,
                onHold = { onSendKey(BaseOsKeys.AUX1, true) }
            )
            HoldForSosButton(
                sosActive = uiState.status.sosActive,
                onTriggered = { onTriggerSos(true) },
                onCancelSos = { onTriggerSos(false) },
                modifier = Modifier.weight(1.15f)
            )
        }
    }

    if (showTextDialog) {
        TextInjectorDialog(
            onDismiss = { showTextDialog = false },
            onSend = { text, submit ->
                onInjectText(text, submit)
                showTextDialog = false
            }
        )
    }
}

@Composable
private fun TextInjectorDialog(
    onDismiss: () -> Unit,
    onSend: (String, Boolean) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var submit by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BaseOsColors.SurfaceCard,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Inject Text to Handset", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                Text(
                    "Type quickly on your phone instead of T9 multi-tap.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(120) },
                    label = { Text("Text or phone number") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Checkbox(
                        checked = submit,
                        onCheckedChange = { submit = it },
                        colors = CheckboxDefaults.colors(checkedColor = BaseOsColors.ForestGreen)
                    )
                    Text("Submit / confirm after typing", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(text, submit) },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text("Send", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = BaseOsColors.InkSecondary)
            }
        }
    )
}
