package com.baseos.companion.ui.screens.maps

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.data.api.OfflineMapPack
import com.baseos.companion.data.api.SavedMapPin
import com.baseos.companion.data.maps.OsmTileRepository
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.service.HfpDisconnectReceiver
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.components.BaseOsCircleButton
import com.baseos.companion.ui.components.NoSdBadge
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular
import com.baseos.companion.util.OsmTileMath
import com.baseos.companion.util.TimeFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Interactive Offline OpenStreetMap Studio (zero paid API keys):
 *  - Pan/zoom slippy map backed by persistent disk cache (`OsmTileRepository`)
 *  - Download any region (z11–z14) with live MB size estimate + `.565` handset pack converter
 *  - Saved Places (Home, Work, Custom) + offline Haversine distance & compass bearing + `/maps/pins.json` export
 *  - Manage Saved Packs (View Offline, Push to Handset SD, Delete)
 */
@Composable
fun OfflineMapsScreen(
    uiState: AppUiState,
    tileRepo: OsmTileRepository,
    onBack: () -> Unit,
    onDownloadPack: (name: String, lat: Double, lon: Double, radiusKm: Double, minZoom: Int, maxZoom: Int) -> Unit,
    onPushPack: (OfflineMapPack) -> Unit,
    onDeletePack: (OfflineMapPack) -> Unit,
    onSavePin: (SavedMapPin) -> Unit,
    onDeletePin: (String) -> Unit,
    onExportPins: () -> Unit
) {
    val context = LocalContext.current
    var centerLat by remember { mutableDoubleStateOf(uiState.settings.lastLocation.latitude) }
    var centerLon by remember { mutableDoubleStateOf(uiState.settings.lastLocation.longitude) }
    var zoom by remember { mutableIntStateOf(13) }
    var radiusKm by remember { mutableDoubleStateOf(4.0) }
    var maxZoomPack by remember { mutableIntStateOf(13) }

    var showDownloadDialog by remember { mutableStateOf(false) }
    var showAddPinDialog by remember { mutableStateOf(false) }
    var measureFrom by remember { mutableStateOf<SavedMapPin?>(null) }
    var measureTo by remember { mutableStateOf<SavedMapPin?>(null) }

    val loadedTiles = remember { mutableStateMapOf<String, Bitmap>() }
    val centerTile = remember(centerLat, centerLon, zoom) { OsmTileMath.latLonToTile(centerLat, centerLon, zoom) }

    // Fetch visible 3x3 OSM tiles around current center (cache-first, network fallback)
    LaunchedEffect(centerTile.z, centerTile.x, centerTile.y) {
        for (dx in -2..2) {
            for (dy in -2..2) {
                val tx = centerTile.x + dx
                val ty = centerTile.y + dy
                if (!OsmTileMath.isValidTileCoord(zoom, tx, ty)) continue
                val key = "$zoom/$tx/$ty"
                if (loadedTiles.containsKey(key)) continue
                val bmp = tileRepo.fetchTile(zoom, tx, ty, allowNetwork = true)
                if (bmp != null) loadedTiles[key] = bmp
            }
        }
    }

    val previewTileCount = remember(centerLat, centerLon, radiusKm, maxZoomPack) {
        OsmTileMath.tilesForRegion(centerLat, centerLon, radiusKm, 11, maxZoomPack).size.coerceAtMost(160)
    }
    val estMb = remember(previewTileCount) { OsmTileMath.estimateDownloadMb(previewTileCount) }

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
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = BaseOsColors.InkPrimary, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("Offline Maps", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "OSM cache · ${TimeFormat.formatBytes(tileRepo.totalCacheBytes())}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = BaseOsColors.InkSecondary
                    )
                }
            }
            if (!uiState.status.sdReady) NoSdBadge()
        }

        // Interactive Pan/Zoom Slippy Map
        Surface(
            modifier = Modifier.fillMaxWidth().height(300.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFFEAECE4),
            border = BorderStroke(1.dp, BaseOsColors.BorderSubtle)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                OsmInteractiveMapCanvas(
                    centerLat = centerLat,
                    centerLon = centerLon,
                    zoom = zoom,
                    tiles = loadedTiles,
                    pins = uiState.settings.savedPins,
                    onPan = { dxPx, dyPx ->
                        val (wx, wy) = OsmTileMath.latLonToWorldPixel(centerLat, centerLon, zoom)
                        val (nLat, nLon) = OsmTileMath.worldPixelToLatLon(wx - dxPx, wy - dyPx, zoom)
                        centerLat = nLat
                        centerLon = nLon
                    }
                )

                // Center crosshair pin
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = "Center",
                    tint = BaseOsColors.ForestGreen,
                    modifier = Modifier.size(34.dp).align(Alignment.Center)
                )

                // Zoom + My Location controls
                Column(
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BaseOsCircleButton(size = 36.dp, onClick = { zoom = (zoom + 1).coerceAtMost(16) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                    }
                    BaseOsCircleButton(size = 36.dp, onClick = { zoom = (zoom - 1).coerceAtLeast(5) }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                    }
                    BaseOsCircleButton(size = 36.dp, onClick = {
                        val loc = HfpDisconnectReceiver.getBestLastLocation(context)
                        if (loc != null) {
                            centerLat = loc.latitude
                            centerLon = loc.longitude
                        } else {
                            centerLat = uiState.settings.lastLocation.latitude
                            centerLon = uiState.settings.lastLocation.longitude
                        }
                    }) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = "My location", modifier = Modifier.size(18.dp), tint = BaseOsColors.ForestGreen)
                    }
                }

                // Bottom-left coordinate pill
                Surface(
                    modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, BaseOsColors.BorderSubtle)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.4f, %.4f · z%d", centerLat, centerLon, zoom),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = BaseOsColors.InkPrimary
                    )
                }
            }
        }

        // Download progress bar
        AnimatedVisibility(visible = uiState.mapDownloadProgress != null) {
            BaseOsCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                Text(uiState.mapDownloadLabel ?: "Downloading…", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { uiState.mapDownloadProgress ?: 0f },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
                    color = BaseOsColors.ForestGreen,
                    trackColor = BaseOsColors.ChipNeutral
                )
            }
        }

        // Primary Region Download & .565 Converter Card
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Download Region + .565 Pack", style = MaterialTheme.typography.titleMedium)
                Text(
                    String.format(Locale.US, "~%.1f MB", estMb),
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = BaseOsColors.ForestGreen
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Caches OSM tiles for offline phone use and generates a compact RGB565 `.565` pack for `/maps/` on your handset.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Radius: ${radiusKm.roundToInt()} km", style = MaterialTheme.typography.labelMedium.tabular())
                Text("Zoom: z11–z$maxZoomPack ($previewTileCount tiles)", style = MaterialTheme.typography.labelMedium.tabular())
            }
            Slider(
                value = radiusKm.toFloat(),
                onValueChange = { radiusKm = it.toDouble() },
                valueRange = 2f..12f,
                colors = SliderDefaults.colors(thumbColor = BaseOsColors.ForestGreen, activeTrackColor = BaseOsColors.ForestGreen)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (12..14).forEach { z ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (maxZoomPack == z) BaseOsColors.ForestGreen else BaseOsColors.ChipNeutral,
                        onClick = { maxZoomPack = z }
                    ) {
                        Text(
                            "z11–z$z",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = if (maxZoomPack == z) Color.White else BaseOsColors.InkPrimary
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { showDownloadDialog = true },
                    enabled = uiState.mapDownloadProgress == null,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Offline")
                }
                OutlinedButton(
                    onClick = { showAddPinDialog = true },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, BaseOsColors.BorderStrong)
                ) {
                    Icon(Icons.Outlined.PushPin, contentDescription = null, modifier = Modifier.size(17.dp), tint = BaseOsColors.InkPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Drop Pin", color = BaseOsColors.InkPrimary)
                }
            }
        }

        // Saved Places & Offline Distance / Bearing Measure
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Saved Places (${uiState.settings.savedPins.size})", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onExportPins) {
                    Text("Export pins.json", color = BaseOsColors.ForestGreen, fontWeight = FontWeight.SemiBold)
                }
            }

            if (measureFrom != null && measureTo != null) {
                val dist = OsmTileMath.distanceMeters(measureFrom!!.latitude, measureFrom!!.longitude, measureTo!!.latitude, measureTo!!.longitude)
                val brg = OsmTileMath.bearingDegrees(measureFrom!!.latitude, measureFrom!!.longitude, measureTo!!.latitude, measureTo!!.longitude)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BaseOsColors.ForestGreenSoft,
                    border = BorderStroke(1.dp, BaseOsColors.MintBannerBorder),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Text(
                        text = "${measureFrom!!.label} → ${measureTo!!.label}: ${OsmTileMath.formatDistance(dist)} · ${brg.toInt()}° ${OsmTileMath.compassCardinal(brg)}",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        color = BaseOsColors.ForestGreen
                    )
                }
            }

            uiState.settings.savedPins.forEachIndexed { idx, pin ->
                if (idx > 0) HorizontalDivider(color = BaseOsColors.BorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${pin.label} · ${pin.category}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            String.format(Locale.US, "%.4f, %.4f", pin.latitude, pin.longitude),
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = BaseOsColors.InkSecondary
                        )
                    }
                    Row {
                        TextButton(onClick = {
                            if (measureFrom == null || (measureFrom != null && measureTo != null)) {
                                measureFrom = pin; measureTo = null
                            } else {
                                measureTo = pin
                            }
                            centerLat = pin.latitude
                            centerLon = pin.longitude
                        }) {
                            Text(if (measureFrom?.id == pin.id) "From" else "Measure", fontSize = 12.sp, color = BaseOsColors.ForestGreen)
                        }
                        IconButtonSmall(Icons.Outlined.Delete, BaseOsColors.CallEndMuted) { onDeletePin(pin.id) }
                    }
                }
            }
        }

        // Saved Offline Packs
        BaseOsCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
            Text("Saved Offline Packs", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (uiState.settings.offlinePacks.isEmpty()) {
                Text("No downloaded packs yet. Pick a region above and tap Save Offline.", style = MaterialTheme.typography.bodySmall)
            } else {
                uiState.settings.offlinePacks.forEachIndexed { idx, pack ->
                    if (idx > 0) HorizontalDivider(color = BaseOsColors.BorderSubtle, modifier = Modifier.padding(vertical = 10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pack.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${pack.tileCount} tiles · z${pack.minZoom}–z${pack.maxZoom} · ${TimeFormat.formatBytes(pack.sizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = BaseOsColors.InkSecondary
                                )
                            }
                            if (pack.pushedToHandset) {
                                Surface(shape = RoundedCornerShape(999.dp), color = BaseOsColors.ForestGreenSoft) {
                                    Text("On SD", modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = BaseOsColors.ForestGreen)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    centerLat = pack.centerLat
                                    centerLon = pack.centerLon
                                    zoom = pack.maxZoom
                                },
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp)
                            ) { Text("View", fontSize = 12.sp, color = BaseOsColors.InkPrimary) }
                            Button(
                                onClick = { onPushPack(pack) },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Push .565", fontSize = 12.sp)
                            }
                            TextButton(onClick = { onDeletePack(pack) }, modifier = Modifier.height(32.dp)) {
                                Text("Delete", fontSize = 12.sp, color = BaseOsColors.CallEndMuted)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDownloadDialog) {
        var packName by remember { mutableStateOf("Local Area") }
        AlertDialog(
            onDismissRequest = { showDownloadDialog = false },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Save Offline Region") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = packName, onValueChange = { packName = it.take(28) }, label = { Text("Pack name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text(
                        String.format(Locale.US, "Estimated size: ~%.1f MB (%d tiles, z11–z%d) + handset .565 pack", estMb, previewTileCount, maxZoomPack),
                        style = MaterialTheme.typography.bodySmall.tabular()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDownloadPack(packName, centerLat, centerLon, radiusKm, 11, maxZoomPack)
                        showDownloadDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = { showDownloadDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddPinDialog) {
        var label by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Custom") }
        AlertDialog(
            onDismissRequest = { showAddPinDialog = false },
            containerColor = BaseOsColors.SurfaceCard,
            shape = RoundedCornerShape(22.dp),
            title = { Text("Drop Offline Pin") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it.take(24) }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Home", "Work", "Custom").forEach { cat ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (category == cat) BaseOsColors.ForestGreen else BaseOsColors.ChipNeutral,
                                onClick = { category = cat }
                            ) {
                                Text(cat, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, color = if (category == cat) Color.White else BaseOsColors.InkPrimary)
                            }
                        }
                    }
                    Text(String.format(Locale.US, "Coords: %.4f, %.4f", centerLat, centerLon), style = MaterialTheme.typography.bodySmall.tabular())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSavePin(SavedMapPin("pin-${System.currentTimeMillis()}", label.ifBlank { category }, centerLat, centerLon, category))
                        showAddPinDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Save Pin") }
            },
            dismissButton = { TextButton(onClick = { showAddPinDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun IconButtonSmall(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun OsmInteractiveMapCanvas(
    centerLat: Double,
    centerLon: Double,
    zoom: Int,
    tiles: Map<String, Bitmap>,
    pins: List<SavedMapPin>,
    onPan: ((dx: Float, dy: Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val gestureMod = if (onPan != null) {
        modifier.pointerInput(zoom) {
            detectTransformGestures { _, pan, _, _ ->
                onPan(pan.x, pan.y)
            }
        }
    } else modifier

    Canvas(modifier = gestureMod.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val (centerWx, centerWy) = OsmTileMath.latLonToWorldPixel(centerLat, centerLon, zoom)
        val topLeftWx = centerWx - w / 2.0
        val topLeftWy = centerWy - h / 2.0

        val startX = Math.floorDiv(topLeftWx.toInt(), 256)
        val endX = Math.floorDiv((topLeftWx + w).toInt(), 256)
        val startY = Math.floorDiv(topLeftWy.toInt(), 256)
        val endY = Math.floorDiv((topLeftWy + h).toInt(), 256)

        // Draw subtle grid background when offline/uncached
        drawRect(Color(0xFFEAECE4))
        var drewTile = false
        for (tx in startX..endX) {
            for (ty in startY..endY) {
                val bmp = tiles["$zoom/$tx/$ty"]
                val dx = (tx * 256.0 - topLeftWx).roundToInt()
                val dy = (ty * 256.0 - topLeftWy).roundToInt()
                if (bmp != null) {
                    drawImage(
                        image = bmp.asImageBitmap(),
                        dstOffset = IntOffset(dx, dy),
                        dstSize = IntSize(256, 256)
                    )
                    drewTile = true
                } else {
                    drawRect(
                        color = Color(0xFFDADCD3),
                        topLeft = Offset(dx.toFloat(), dy.toFloat()),
                        size = androidx.compose.ui.geometry.Size(256f, 256f),
                        style = Stroke(width = 1f)
                    )
                }
            }
        }

        if (!drewTile) {
            drawCircle(Color(0xFF15803D).copy(alpha = 0.08f), radius = minOf(w, h) * 0.25f, center = Offset(w / 2f, h / 2f))
        }

        // Render saved pins
        for (pin in pins) {
            val (px, py) = OsmTileMath.latLonToWorldPixel(pin.latitude, pin.longitude, zoom)
            val sx = (px - topLeftWx).toFloat()
            val sy = (py - topLeftWy).toFloat()
            if (sx in -20f..(w + 20f) && sy in -20f..(h + 20f)) {
                drawCircle(Color.White, radius = 9f, center = Offset(sx, sy))
                drawCircle(BaseOsColors.ForestGreen, radius = 6f, center = Offset(sx, sy))
            }
        }
    }
}
