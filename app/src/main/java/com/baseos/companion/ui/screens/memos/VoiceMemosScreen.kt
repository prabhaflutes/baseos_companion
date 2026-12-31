package com.baseos.companion.ui.screens.memos

import android.content.Intent
import android.media.MediaPlayer
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.SdCardAlert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.data.api.VoiceMemoMeta
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.service.MediaExportHelper
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.components.BaseOsCircleButton
import com.baseos.companion.ui.components.NoSdBadge
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular
import com.baseos.companion.util.TimeFormat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VoiceMemosScreen(
    uiState: AppUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onFetchBytes: suspend (String) -> Result<ByteArray>,
    onSaveTranscript: (fileName: String, transcript: String) -> Unit,
    onRename: (oldPath: String, newName: String) -> Unit,
    onDelete: (String) -> Unit,
    onEnableDemoSd: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var playingMemo by remember { mutableStateOf<VoiceMemoMeta?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var posMs by remember { mutableIntStateOf(0) }
    var durMs by remember { mutableIntStateOf(1000) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var selectedNames by remember { mutableStateOf(setOf<String>()) }
    var transcriptTarget by remember { mutableStateOf<VoiceMemoMeta?>(null) }
    var renameTarget by remember { mutableStateOf<VoiceMemoMeta?>(null) }
    var speechTargetName by remember { mutableStateOf<String?>(null) }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val text = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        val target = speechTargetName
        if (!text.isNullOrBlank() && target != null) {
            onSaveTranscript(target, text)
        }
        speechTargetName = null
    }

    LaunchedEffect(uiState.status.sdReady) {
        onRefresh()
    }

    LaunchedEffect(isPlaying, playingMemo) {
        while (isPlaying && mediaPlayer != null) {
            runCatching {
                posMs = mediaPlayer?.currentPosition ?: 0
                durMs = (mediaPlayer?.duration ?: 1000).coerceAtLeast(1)
            }
            delay(180L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
        }
    }

    fun togglePlay(memo: VoiceMemoMeta) {
        if (playingMemo?.fileName == memo.fileName && mediaPlayer != null) {
            if (isPlaying) {
                runCatching { mediaPlayer?.pause() }
                isPlaying = false
            } else {
                runCatching { mediaPlayer?.start() }
                isPlaying = true
            }
            return
        }
        scope.launch {
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
            onFetchBytes(memo.path).onSuccess { bytes ->
                runCatching {
                    val temp = File(context.cacheDir, "memo_play_${System.currentTimeMillis()}.wav")
                    temp.writeBytes(bytes)
                    val mp = MediaPlayer().apply {
                        setDataSource(temp.absolutePath)
                        setOnCompletionListener {
                            isPlaying = false
                            posMs = 0
                        }
                        prepare()
                        start()
                    }
                    mediaPlayer = mp
                    playingMemo = memo
                    durMs = mp.duration.coerceAtLeast(1)
                    posMs = 0
                    isPlaying = true
                }.onFailure { onMessage("Playback error: ${it.message}") }
            }.onFailure { onMessage(it.message ?: "Could not load memo") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BaseOsCircleButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                }
                Text("Voice Memos", style = MaterialTheme.typography.headlineSmall)
            }
            if (!uiState.status.sdReady) NoSdBadge()
        }

        if (!uiState.status.sdReady) {
            BaseOsCard(cornerRadius = 24.dp, borderColor = BaseOsColors.AmberBorder, contentPadding = PaddingValues(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.size(54.dp).background(BaseOsColors.AmberBg, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.SdCardAlert, null, tint = BaseOsColors.AmberFg, modifier = Modifier.size(28.dp))
                    }
                    Text("SD Required for Voice Memos", style = MaterialTheme.typography.titleMedium)
                    Text("Offline 8 kHz WAV recordings are stored on `/memos/` on the handset microSD card.", style = MaterialTheme.typography.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    if (uiState.settings.demoMode) {
                        Button(onClick = onEnableDemoSd, shape = RoundedCornerShape(999.dp), colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen)) {
                            Text("Simulate 32 GB SD Card")
                        }
                    }
                }
            }
        } else {
            // Backup & Batch-Delete bar
            if (uiState.voiceMemos.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val targets = if (selectedNames.isEmpty()) uiState.voiceMemos else uiState.voiceMemos.filter { it.fileName in selectedNames }
                                var saved = 0
                                for (m in targets) {
                                    onFetchBytes(m.path).onSuccess { bytes ->
                                        if (MediaExportHelper.saveDownloadToPhone(context, m.fileName, bytes).isSuccess) saved++
                                    }
                                }
                                onMessage("Backed up $saved/${targets.size} memos to Downloads/Vachika")
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Backup, null, modifier = Modifier.size(16.dp), tint = BaseOsColors.ForestGreen)
                        Spacer(Modifier.width(5.dp))
                        Text(if (selectedNames.isEmpty()) "Backup All" else "Backup (${selectedNames.size})", fontSize = 12.sp, color = BaseOsColors.ForestGreen)
                    }
                    if (selectedNames.isNotEmpty()) {
                        Button(
                            onClick = {
                                selectedNames.forEach { name -> onDelete("/memos/$name") }
                                selectedNames = emptySet()
                                onRefresh()
                            },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.CallEndMuted)
                        ) {
                            Icon(Icons.Outlined.Delete, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete (${selectedNames.size})", fontSize = 12.sp)
                        }
                    }
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(uiState.voiceMemos, key = { it.fileName }) { memo ->
                    val active = playingMemo?.fileName == memo.fileName
                    val dateStr = remember(memo.createdMs) {
                        SimpleDateFormat("MMM d · h:mm a", Locale.US).format(Date(memo.createdMs))
                    }
                    BaseOsCard(cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Checkbox(
                                checked = memo.fileName in selectedNames,
                                onCheckedChange = { chk ->
                                    selectedNames = if (chk) selectedNames + memo.fileName else selectedNames - memo.fileName
                                },
                                colors = CheckboxDefaults.colors(checkedColor = BaseOsColors.ForestGreen)
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (active && isPlaying) BaseOsColors.ForestGreen else BaseOsColors.ForestGreenSoft,
                                onClick = { togglePlay(memo) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (active && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = if (active && isPlaying) Color.White else BaseOsColors.ForestGreen
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(memo.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(
                                    "$dateStr · ${memo.durationSec}s · ${TimeFormat.formatBytes(memo.sizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = BaseOsColors.InkSecondary
                                )
                            }
                        }

                        if (active) {
                            Spacer(Modifier.height(6.dp))
                            Slider(
                                value = posMs.toFloat().coerceIn(0f, durMs.toFloat()),
                                onValueChange = { target ->
                                    posMs = target.toInt()
                                    runCatching { mediaPlayer?.seekTo(posMs) }
                                },
                                valueRange = 0f..durMs.toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(thumbColor = BaseOsColors.ForestGreen, activeTrackColor = BaseOsColors.ForestGreen)
                            )
                        }

                        if (!memo.transcript.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = BaseOsColors.BgWarm,
                                border = BorderStroke(1.dp, BaseOsColors.BorderSubtle),
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            ) {
                                Text(
                                    "Transcript: ${memo.transcript}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BaseOsColors.InkPrimary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { transcriptTarget = memo }) {
                                Icon(Icons.Outlined.Mic, null, modifier = Modifier.size(15.dp), tint = BaseOsColors.ForestGreen)
                                Spacer(Modifier.width(3.dp))
                                Text("Transcribe", fontSize = 12.sp, color = BaseOsColors.ForestGreen)
                            }
                            TextButton(onClick = { renameTarget = memo }) {
                                Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(15.dp), tint = BaseOsColors.InkSecondary)
                                Spacer(Modifier.width(3.dp))
                                Text("Rename", fontSize = 12.sp, color = BaseOsColors.InkSecondary)
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    onFetchBytes(memo.path).onSuccess { b ->
                                        MediaExportHelper.saveDownloadToPhone(context, memo.fileName, b).onSuccess(onMessage)
                                    }
                                }
                            }, modifier = Modifier.size(34.dp)) { Icon(Icons.Outlined.Download, null, modifier = Modifier.size(17.dp)) }
                            IconButton(onClick = {
                                scope.launch {
                                    onFetchBytes(memo.path).onSuccess { b ->
                                        runCatching { MediaExportHelper.shareFile(context, memo.fileName, b) }
                                    }
                                }
                            }, modifier = Modifier.size(34.dp)) { Icon(Icons.Outlined.Share, null, modifier = Modifier.size(17.dp)) }
                        }
                    }
                }
            }
        }
    }

    transcriptTarget?.let { memo ->
        var note by remember(memo) { mutableStateOf(memo.transcript.orEmpty()) }
        AlertDialog(
            onDismissRequest = { transcriptTarget = null },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Transcript · ${memo.fileName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Attach an offline note or dictate with Android's on-device SpeechRecognizer.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Transcript / note") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = {
                        speechTargetName = memo.fileName
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Dictate transcript for ${memo.fileName}")
                        }
                        runCatching { speechLauncher.launch(intent) }
                            .onFailure { onMessage("On-device speech recognizer unavailable") }
                        transcriptTarget = null
                    }, shape = RoundedCornerShape(999.dp)) {
                        Icon(Icons.Outlined.GraphicEq, null, modifier = Modifier.size(16.dp), tint = BaseOsColors.ForestGreen)
                        Spacer(Modifier.width(6.dp))
                        Text("Dictate Offline", color = BaseOsColors.ForestGreen)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onSaveTranscript(memo.fileName, note); transcriptTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { transcriptTarget = null }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { memo ->
        var newName by remember(memo) { mutableStateOf(memo.fileName) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Rename Memo") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(
                    onClick = {
                        onRename(memo.path, newName)
                        onRefresh()
                        renameTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }
}
