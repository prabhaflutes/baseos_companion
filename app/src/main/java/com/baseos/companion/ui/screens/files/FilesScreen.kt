package com.baseos.companion.ui.screens.files

import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.SdCardAlert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.data.api.FsEntry
import com.baseos.companion.data.api.StorageBreakdown
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.service.MediaExportHelper
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.components.BaseOsCircleButton
import com.baseos.companion.ui.components.NoSdBadge
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular
import com.baseos.companion.util.TimeFormat
import kotlinx.coroutines.launch
import java.io.File

private val SYSTEM_CRITICAL_FILES = setOf("/contacts.vcf", "/settings.json", "/alarms.json")

/**
 * Full wireless SD card file manager over local Wi-Fi (`/api/fs/...` + Demo Mode virtual SD).
 */
@Composable
fun FilesScreen(
    uiState: AppUiState,
    initialPath: String = "/",
    onNavigatePath: (String) -> Unit,
    onRefresh: () -> Unit,
    onUploadUris: (List<Uri>) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRename: (oldPath: String, newName: String) -> Unit,
    onSetClipboard: (srcPath: String, isCut: Boolean) -> Unit,
    onPasteHere: () -> Unit,
    onClearClipboard: () -> Unit,
    onDelete: (String) -> Unit,
    onFetchBytes: suspend (String) -> Result<ByteArray>,
    onEnableDemoSd: () -> Unit,
    onMessage: (String) -> Unit,
    onOpenOfflineMaps: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fs = uiState.fs

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var deleteTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var previewText by remember { mutableStateOf<Pair<String, String>?>(null) }
    var playingAudioName by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val multiFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onUploadUris(uris)
    }

    LaunchedEffect(initialPath) {
        onNavigatePath(initialPath)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
        }
    }

    fun playWav(fullPath: String, name: String) {
        scope.launch {
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
            if (playingAudioName == name) {
                playingAudioName = null
                return@launch
            }
            onFetchBytes(fullPath).onSuccess { bytes ->
                runCatching {
                    val temp = File(context.cacheDir, "preview_${System.currentTimeMillis()}.wav")
                    temp.writeBytes(bytes)
                    val mp = MediaPlayer().apply {
                        setDataSource(temp.absolutePath)
                        setOnCompletionListener {
                            playingAudioName = null
                            temp.delete()
                        }
                        prepare()
                        start()
                    }
                    mediaPlayer = mp
                    playingAudioName = name
                }.onFailure {
                    onMessage("Could not play $name: ${it.message}")
                }
            }.onFailure { onMessage(it.message ?: "Failed to load audio") }
        }
    }

    fun openTextPreview(fullPath: String, name: String) {
        scope.launch {
            onFetchBytes(fullPath).onSuccess { bytes ->
                val text = bytes.toString(Charsets.UTF_8).take(12_000)
                previewText = name to text
            }.onFailure { onMessage(it.message ?: "Failed to open $name") }
        }
    }

    Scaffold(
        containerColor = BaseOsColors.BgWarm,
        floatingActionButton = {
            if (fs.sdReady) {
                ExtendedFloatingActionButton(
                    onClick = { multiFilePicker.launch(arrayOf("*/*")) },
                    containerColor = BaseOsColors.ForestGreen,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(999.dp),
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Add File", fontWeight = FontWeight.SemiBold) }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Files",
                        style = MaterialTheme.typography.headlineLarge,
                        color = BaseOsColors.InkPrimary
                    )
                    if (!fs.sdReady) NoSdBadge()
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onOpenOfflineMaps != null) {
                        BaseOsCircleButton(onClick = onOpenOfflineMaps) {
                            Icon(
                                imageVector = Icons.Outlined.Map,
                                contentDescription = "Offline Maps",
                                tint = BaseOsColors.ForestGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (fs.sdReady) {
                        BaseOsCircleButton(onClick = { showNewFolderDialog = true }) {
                            Icon(
                                imageVector = Icons.Outlined.CreateNewFolder,
                                contentDescription = "New Folder",
                                tint = BaseOsColors.InkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    BaseOsCircleButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = BaseOsColors.InkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (!fs.sdReady) {
                // Clean Amber No-SD State
                NoSdStateCard(
                    isDemo = uiState.settings.demoMode,
                    onEnableDemoSd = onEnableDemoSd
                )
            } else {
                // Color-coded Storage Bar Card
                StorageSummaryCard(
                    usedMb = fs.usedMb,
                    totalMb = fs.totalMb,
                    breakdown = fs.breakdown
                )

                // Upload Progress Banner
                AnimatedVisibility(visible = fs.uploadProgress != null) {
                    BaseOsCard(cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                        Text(
                            text = fs.uploadLabel ?: "Uploading…",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { fs.uploadProgress ?: 0f },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
                            color = BaseOsColors.ForestGreen,
                            trackColor = BaseOsColors.ChipNeutral
                        )
                    }
                }

                // Active Audio Playback Mini-Bar
                AnimatedVisibility(visible = playingAudioName != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = BaseOsColors.ForestGreenSoft,
                        border = BorderStroke(1.dp, BaseOsColors.MintBannerBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = BaseOsColors.ForestGreen)
                                Text(
                                    "Playing ${playingAudioName.orEmpty()}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BaseOsColors.ForestGreen
                                )
                            }
                            TextButton(onClick = {
                                runCatching { mediaPlayer?.release() }
                                mediaPlayer = null
                                playingAudioName = null
                            }) {
                                Icon(Icons.Rounded.Stop, contentDescription = "Stop", tint = BaseOsColors.ForestGreen)
                                Text("Stop", color = BaseOsColors.ForestGreen)
                            }
                        }
                    }
                }

                // Sticky Paste Bar when Copy/Move clipboard is active
                AnimatedVisibility(visible = fs.clipboardSrcPath != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = BaseOsColors.InkPrimary
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${if (fs.clipboardIsCut) "Move" else "Copy"} \"${fs.clipboardSrcPath?.substringAfterLast('/').orEmpty()}\"",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearClipboard) {
                                Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                            }
                            Button(
                                onClick = onPasteHere,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Paste Here", fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Breadcrumbs
                BreadcrumbRow(
                    currentPath = fs.currentPath,
                    onSelectPath = onNavigatePath
                )

                // Firmware fallback / error hint
                if (fs.error != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BaseOsColors.AmberBg,
                        border = BorderStroke(1.dp, BaseOsColors.AmberBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = fs.error,
                            style = MaterialTheme.typography.bodySmall,
                            color = BaseOsColors.AmberFg,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Directory List
                if (fs.isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = BaseOsColors.ForestGreen)
                    }
                } else if (fs.entries.isEmpty()) {
                    BaseOsCard(cornerRadius = 20.dp, contentPadding = PaddingValues(28.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.Folder, contentDescription = null, tint = BaseOsColors.InkMuted, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Empty folder", style = MaterialTheme.typography.titleSmall)
                            Text("Tap + Add File to upload wirelessly from your phone.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(fs.entries, key = { "${fs.currentPath}/${it.name}_${it.isDir}" }) { entry ->
                            val fullPath = if (fs.currentPath == "/") "/${entry.name}" else "${fs.currentPath}/${entry.name}"
                            FileEntryRow(
                                entry = entry,
                                isPlaying = playingAudioName == entry.name,
                                onOpen = {
                                    when {
                                        entry.isDir -> onNavigatePath(fullPath)
                                        entry.name.endsWith(".wav", true) -> playWav(fullPath, entry.name)
                                        entry.name.endsWith(".txt", true) ||
                                            entry.name.endsWith(".vcf", true) ||
                                            entry.name.endsWith(".json", true) ||
                                            entry.name.endsWith(".log", true) -> openTextPreview(fullPath, entry.name)
                                        else -> onMessage("${entry.name} (${TimeFormat.formatBytes(entry.size)}) — use ⋮ to Download or Share")
                                    }
                                },
                                onDownload = {
                                    scope.launch {
                                        onFetchBytes(fullPath).onSuccess { bytes ->
                                            MediaExportHelper.saveDownloadToPhone(context, entry.name, bytes)
                                                .onSuccess(onMessage)
                                                .onFailure { onMessage("Save failed: ${it.message}") }
                                        }.onFailure { onMessage(it.message ?: "Download failed") }
                                    }
                                },
                                onShare = {
                                    scope.launch {
                                        onFetchBytes(fullPath).onSuccess { bytes ->
                                            runCatching { MediaExportHelper.shareFile(context, entry.name, bytes) }
                                                .onFailure { onMessage("Share failed: ${it.message}") }
                                        }.onFailure { onMessage(it.message ?: "Share failed") }
                                    }
                                },
                                onCopy = { onSetClipboard(fullPath, false) },
                                onMove = { onSetClipboard(fullPath, true) },
                                onRename = { renameTarget = fullPath to entry.name },
                                onDelete = { deleteTarget = fullPath to (fullPath in SYSTEM_CRITICAL_FILES) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(32) },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateFolder(name)
                        showNewFolderDialog = false
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { (oldPath, currentName) ->
        var newName by remember(oldPath) { mutableStateOf(currentName) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(40) },
                    label = { Text("New name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRename(oldPath, newName)
                        renameTarget = null
                    },
                    enabled = newName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { (path, isSystemFile) ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text(if (isSystemFile) "Delete System File?" else "Delete Item?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Remove \"${path.substringAfterLast('/')}\" from the ${com.baseos.companion.BrandConfig.OS_NAME} SD card? This cannot be undone.")
                    if (isSystemFile) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BaseOsColors.AmberBg,
                            border = BorderStroke(1.dp, BaseOsColors.AmberBorder)
                        ) {
                            Text(
                                "Warning: $path is used by ${com.baseos.companion.BrandConfig.OS_NAME} handset features. Deleting it may reset saved data.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BaseOsColors.AmberFg,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(path)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.CallEndMuted),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }

    previewText?.let { (title, content) ->
        AlertDialog(
            onDismissRequest = { previewText = null },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text(title, style = MaterialTheme.typography.titleMedium) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BaseOsColors.BgWarm)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = content,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = BaseOsColors.InkPrimary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { previewText = null },
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Close") }
            }
        )
    }
}

@Composable
private fun StorageSummaryCard(
    usedMb: Long,
    totalMb: Long,
    breakdown: StorageBreakdown
) {
    val totalSafe = breakdown.usedBytes.coerceAtLeast(1L)
    val memosW = (breakdown.memosBytes.toFloat() / totalSafe).coerceAtLeast(if (breakdown.memosBytes > 0) 0.08f else 0f)
    val appsW = (breakdown.appsBytes.toFloat() / totalSafe).coerceAtLeast(if (breakdown.appsBytes > 0) 0.08f else 0f)
    val mapsW = (breakdown.mapsBytes.toFloat() / totalSafe).coerceAtLeast(if (breakdown.mapsBytes > 0) 0.08f else 0f)
    val otherW = (breakdown.otherBytes.toFloat() / totalSafe).coerceAtLeast(if (breakdown.otherBytes > 0) 0.06f else 0f)

    BaseOsCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SD Card Storage", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "${TimeFormat.formatBytes(breakdown.usedBytes)} / ${if (totalMb >= 1024) "${totalMb / 1024} GB" else "$totalMb MB"}",
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = BaseOsColors.ForestGreen
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(BaseOsColors.ChipNeutral),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (memosW > 0f) Box(Modifier.weight(memosW).fillMaxHeight().background(BaseOsColors.StorageMemos))
            if (appsW > 0f) Box(Modifier.weight(appsW).fillMaxHeight().background(BaseOsColors.StorageApps))
            if (mapsW > 0f) Box(Modifier.weight(mapsW).fillMaxHeight().background(BaseOsColors.StorageMaps))
            if (otherW > 0f) Box(Modifier.weight(otherW).fillMaxHeight().background(BaseOsColors.StorageOther))
            Box(Modifier.weight(1.2f).fillMaxHeight().background(BaseOsColors.ChipNeutral))
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StorageLegendDot(BaseOsColors.StorageMemos, "Memos")
            StorageLegendDot(BaseOsColors.StorageApps, ".bapp Apps")
            StorageLegendDot(BaseOsColors.StorageMaps, "Maps")
            StorageLegendDot(BaseOsColors.StorageOther, "Other")
        }
    }
}

@Composable
private fun StorageLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = BaseOsColors.InkSecondary)
    }
}

@Composable
private fun BreadcrumbRow(
    currentPath: String,
    onSelectPath: (String) -> Unit
) {
    val parts = remember(currentPath) {
        currentPath.split('/').filter { it.isNotEmpty() }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (parts.isEmpty()) BaseOsColors.ForestGreenSoft else BaseOsColors.SurfaceCard,
            border = BorderStroke(1.dp, if (parts.isEmpty()) BaseOsColors.MintBannerBorder else BaseOsColors.BorderSubtle),
            onClick = { onSelectPath("/") }
        ) {
            Text(
                "SD",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (parts.isEmpty()) BaseOsColors.ForestGreen else BaseOsColors.InkPrimary
            )
        }
        var acc = ""
        parts.forEachIndexed { idx, seg ->
            acc = "$acc/$seg"
            val target = acc
            val isLast = idx == parts.lastIndex
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = BaseOsColors.InkMuted, modifier = Modifier.size(18.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isLast) BaseOsColors.ForestGreenSoft else BaseOsColors.SurfaceCard,
                border = BorderStroke(1.dp, if (isLast) BaseOsColors.MintBannerBorder else BaseOsColors.BorderSubtle),
                onClick = { onSelectPath(target) }
            ) {
                Text(
                    seg,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isLast) BaseOsColors.ForestGreen else BaseOsColors.InkPrimary
                )
            }
        }
    }
}

@Composable
private fun FileEntryRow(
    entry: FsEntry,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val (icon, bg, fg) = fileBadgeStyle(entry)

    BaseOsCard(
        cornerRadius = 18.dp,
        elevation = 1.5.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(bg, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = if (isPlaying) BaseOsColors.ForestGreen else BaseOsColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        entry.isDir -> "Folder"
                        isPlaying -> "Playing audio…"
                        else -> TimeFormat.formatBytes(entry.size)
                    },
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = BaseOsColors.InkSecondary
                )
            }
            Box {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Actions",
                    tint = BaseOsColors.InkSecondary,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { menuExpanded = true }
                        .padding(4.dp)
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = BaseOsColors.SurfaceCard
                ) {
                    if (!entry.isDir) {
                        DropdownMenuItem(
                            text = { Text("Download to Phone") },
                            leadingIcon = { Icon(Icons.Outlined.Download, null) },
                            onClick = { menuExpanded = false; onDownload() }
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            leadingIcon = { Icon(Icons.Outlined.Share, null) },
                            onClick = { menuExpanded = false; onShare() }
                        )
                        DropdownMenuItem(
                            text = { Text("Copy") },
                            leadingIcon = { Icon(Icons.Outlined.FileCopy, null) },
                            onClick = { menuExpanded = false; onCopy() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Move") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.DriveFileMove, null) },
                        onClick = { menuExpanded = false; onMove() }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = BaseOsColors.CallEndMuted) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = BaseOsColors.CallEndMuted) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

private data class FileBadge(val icon: ImageVector, val bg: Color, val fg: Color)

private fun fileBadgeStyle(entry: FsEntry): FileBadge {
    val n = entry.name.lowercase()
    return when {
        entry.isDir -> FileBadge(Icons.Outlined.Folder, Color(0xFFFEF3C7), Color(0xFFB45309))
        n.endsWith(".wav") || n.endsWith(".mp3") -> FileBadge(Icons.Outlined.GraphicEq, Color(0xFFE6F4EC), BaseOsColors.ForestGreen)
        n.endsWith(".bapp") || n.endsWith(".bin") -> FileBadge(Icons.Outlined.Inventory2, Color(0xFFEEF2FF), Color(0xFF4F46E5))
        n.endsWith(".txt") || n.endsWith(".vcf") || n.endsWith(".json") || n.endsWith(".log") ->
            FileBadge(Icons.Outlined.Description, Color(0xFFE0F2FE), Color(0xFF0284C7))
        else -> FileBadge(Icons.AutoMirrored.Outlined.InsertDriveFile, BaseOsColors.ChipNeutral, BaseOsColors.InkSecondary)
    }
}

@Composable
private fun NoSdStateCard(
    isDemo: Boolean,
    onEnableDemoSd: () -> Unit
) {
    BaseOsCard(
        cornerRadius = 24.dp,
        borderColor = BaseOsColors.AmberBorder,
        containerColor = BaseOsColors.SurfaceCard,
        contentPadding = PaddingValues(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(BaseOsColors.AmberBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.SdCardAlert,
                    contentDescription = null,
                    tint = BaseOsColors.AmberFg,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "SD Card Not Detected",
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp),
                color = BaseOsColors.InkPrimary
            )
            Text(
                text = "Voice Memos, .bapp Apps, and wireless file browsing require a microSD card in the ${com.baseos.companion.BrandConfig.OS_NAME} handset.",
                style = MaterialTheme.typography.bodyMedium,
                color = BaseOsColors.InkSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (isDemo) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onEnableDemoSd,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen)
                ) {
                    Text("Simulate 32 GB SD Card (Demo)")
                }
            }
        }
    }
}
