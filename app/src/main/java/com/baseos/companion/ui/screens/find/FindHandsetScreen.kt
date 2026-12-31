package com.baseos.companion.ui.screens.find

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baseos.companion.data.maps.OsmTileRepository
import com.baseos.companion.data.repository.AppUiState
import com.baseos.companion.ui.components.BaseOsCard
import com.baseos.companion.ui.components.BaseOsCircleButton
import com.baseos.companion.ui.screens.maps.OsmInteractiveMapCanvas
import com.baseos.companion.ui.theme.BaseOsColors
import com.baseos.companion.ui.theme.tabular
import com.baseos.companion.util.OsmTileMath
import com.baseos.companion.util.TimeFormat
import java.util.Locale

@Composable
fun FindHandsetScreen(
    uiState: AppUiState,
    tileRepo: OsmTileRepository,
    onBack: () -> Unit,
    onRing: () -> Unit,
    onFlash: () -> Unit,
    onOpenOfflineMaps: () -> Unit
) {
    val context = LocalContext.current
    val loc = uiState.settings.lastLocation
    val zoom = 14
    val cachedTiles = remember { mutableStateMapOf<String, Bitmap>() }
    val hasCached = remember(loc.latitude, loc.longitude) {
        tileRepo.hasAnyCachedTileNear(loc.latitude, loc.longitude, zoom)
    }

    LaunchedEffect(loc.latitude, loc.longitude) {
        val c = OsmTileMath.latLonToTile(loc.latitude, loc.longitude, zoom)
        for (dx in -2..2) {
            for (dy in -2..2) {
                if (!OsmTileMath.isValidTileCoord(zoom, c.x + dx, c.y + dy)) continue
                val key = "$zoom/${c.x + dx}/${c.y + dy}"
                val bmp = tileRepo.getCachedBitmap(zoom, c.x + dx, c.y + dy)
                if (bmp != null) cachedTiles[key] = bmp
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BaseOsColors.BgWarm)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                BaseOsCircleButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = BaseOsColors.InkPrimary, modifier = Modifier.size(20.dp))
                }
                Text("Find Handset", style = MaterialTheme.typography.headlineSmall, color = BaseOsColors.InkPrimary)
            }
            OutlinedButton(
                onClick = onOpenOfflineMaps,
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text("Offline Maps", fontSize = 12.sp, color = BaseOsColors.ForestGreen)
            }
        }

        // Cached OSM tiles when available, graceful stylized vector map fallback otherwise
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .shadow(3.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.08f)),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFFEAECE4),
            border = BorderStroke(1.dp, BaseOsColors.BorderSubtle)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (cachedTiles.isNotEmpty() || hasCached) {
                    OsmInteractiveMapCanvas(
                        centerLat = loc.latitude,
                        centerLon = loc.longitude,
                        zoom = zoom,
                        tiles = cachedTiles,
                        pins = emptyList(),
                        onPan = null
                    )
                } else {
                    OfflineVectorMapCanvas(modifier = Modifier.fillMaxSize())
                }

                Box(modifier = Modifier.align(Alignment.Center)) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = "Last seen location", tint = BaseOsColors.ForestGreen, modifier = Modifier.size(44.dp))
                }

                Surface(
                    modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, BaseOsColors.BorderSubtle)
                ) {
                    Text(
                        text = when {
                            cachedTiles.isNotEmpty() -> String.format(Locale.US, "Offline OSM · %.4f, %.4f", loc.latitude, loc.longitude)
                            loc.isExample -> "Disconnected here (example)"
                            else -> String.format(Locale.US, "%.4f, %.4f (±%dm)", loc.latitude, loc.longitude, loc.accuracyMeters.toInt())
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = BaseOsColors.InkPrimary
                    )
                }
            }
        }

        BaseOsCard(cornerRadius = 22.dp, elevation = 2.dp, contentPadding = PaddingValues(18.dp)) {
            Text("Last Seen Nearby", style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp), color = BaseOsColors.ForestGreen)
            Spacer(Modifier.height(6.dp))
            Text("Saved when Bluetooth disconnected (${TimeFormat.formatRelativeAgo(loc.timestampMs)})", style = MaterialTheme.typography.bodyMedium.tabular(), color = BaseOsColors.InkPrimary)
            Spacer(Modifier.height(2.dp))
            Text("Battery ${if (loc.batteryPct >= 0) "${loc.batteryPct}%" else "Unknown"}", style = MaterialTheme.typography.bodyMedium.tabular(), color = BaseOsColors.InkSecondary)
        }

        Button(
            onClick = onRing,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BaseOsColors.ForestGreen),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Text("Ring Handset (Wi-Fi)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onFlash,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, BaseOsColors.BorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = BaseOsColors.SurfaceCard),
                modifier = Modifier.weight(1f).height(46.dp)
            ) { Text("Flash Screen", style = MaterialTheme.typography.labelLarge, color = BaseOsColors.InkPrimary) }
            OutlinedButton(
                onClick = {
                    val uri = Uri.parse("geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(${Uri.encode(loc.deviceName)})")
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }) }
                },
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, BaseOsColors.BorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = BaseOsColors.SurfaceCard),
                modifier = Modifier.weight(1f).height(46.dp)
            ) { Text("Open in Maps", style = MaterialTheme.typography.labelLarge, color = BaseOsColors.InkPrimary) }
        }

        Text(
            text = "Location is recorded by your phone whenever Bluetooth HFP disconnects. Ring works when connected to the same Wi-Fi or hotspot.",
            style = MaterialTheme.typography.bodySmall,
            color = BaseOsColors.InkSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        )
    }
}

@Composable
private fun OfflineVectorMapCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = Color(0xFFD9E8D7),
            topLeft = Offset(w * 0.06f, h * 0.14f),
            size = androidx.compose.ui.geometry.Size(w * 0.22f, h * 0.19f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f)
        )
        val water = Path().apply {
            moveTo(0f, h * 0.78f)
            cubicTo(w * 0.30f, h * 0.70f, w * 0.65f, h * 0.80f, w, h * 0.68f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(water, color = Color(0xFFCDE1EE))
        val roadColor = Color.White.copy(alpha = 0.92f)
        drawLine(roadColor, Offset(0f, h * 0.14f), Offset(w, h * 0.05f), strokeWidth = 22f, cap = StrokeCap.Round)
        drawLine(roadColor, Offset(0f, h * 0.44f), Offset(w, h * 0.30f), strokeWidth = 20f, cap = StrokeCap.Round)
        drawLine(roadColor, Offset(w * 0.36f, 0f), Offset(w * 0.28f, h * 0.86f), strokeWidth = 18f, cap = StrokeCap.Round)
        drawLine(roadColor, Offset(w * 0.70f, 0f), Offset(w * 0.77f, h * 0.90f), strokeWidth = 20f, cap = StrokeCap.Round)
        drawCircle(BaseOsColors.ForestGreen.copy(alpha = 0.14f), radius = minOf(w, h) * 0.19f, center = Offset(w / 2f, h / 2f))
        drawCircle(BaseOsColors.ForestGreen.copy(alpha = 0.08f), radius = minOf(w, h) * 0.26f, center = Offset(w / 2f, h / 2f))
    }
}
