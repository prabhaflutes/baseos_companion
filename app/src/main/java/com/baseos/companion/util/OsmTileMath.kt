package com.baseos.companion.util

import com.baseos.companion.data.api.Rle565Decoder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Pure Kotlin OpenStreetMap slippy-tile math, Haversine distance/bearing,
 * and BaseOS RGB565 (`.565`) map pack encoder.
 */
object OsmTileMath {
    const val TILE_SIZE = 256
    private const val EARTH_RADIUS_M = 6_371_000.0
    const val AVG_PNG_TILE_BYTES = 18_500L
    const val RAW_565_TILE_BYTES = 240L * 240L * 2L // 115,200 B per handset tile

    data class TileCoord(val z: Int, val x: Int, val y: Int)

    fun latLonToTile(lat: Double, lon: Double, zoom: Int): TileCoord {
        val z = zoom.coerceIn(1, 18)
        val n = (1 shl z).toDouble()
        val latRad = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
        val x = floor(((lon + 180.0) / 360.0) * n).toInt().coerceIn(0, (1 shl z) - 1)
        val y = floor((1.0 - asinh(tan(latRad)) / PI) / 2.0 * n).toInt().coerceIn(0, (1 shl z) - 1)
        return TileCoord(z, x, y)
    }

    fun latLonToWorldPixel(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
        val n = (1 shl zoom.coerceIn(1, 18)).toDouble() * TILE_SIZE
        val latRad = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
        val x = ((lon + 180.0) / 360.0) * n
        val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        return x to y
    }

    fun worldPixelToLatLon(wx: Double, wy: Double, zoom: Int): Pair<Double, Double> {
        val n = (1 shl zoom.coerceIn(1, 18)).toDouble() * TILE_SIZE
        val lon = (wx / n) * 360.0 - 180.0
        val latRad = atan(sinh(PI * (1.0 - 2.0 * wy / n)))
        val lat = Math.toDegrees(latRad).coerceIn(-85.0511, 85.0511)
        return lat to lon.coerceIn(-180.0, 180.0)
    }

    /** Returns all OSM tiles within [radiusKm] of ([centerLat], [centerLon]) for each zoom in [minZoom]..[maxZoom]. */
    fun tilesForRegion(
        centerLat: Double,
        centerLon: Double,
        radiusKm: Double,
        minZoom: Int,
        maxZoom: Int
    ): List<TileCoord> {
        val dLat = radiusKm / 111.32
        val cosLat = cos(Math.toRadians(centerLat)).coerceAtLeast(0.1)
        val dLon = radiusKm / (111.32 * cosLat)
        val minLat = (centerLat - dLat).coerceIn(-85.0, 85.0)
        val maxLat = (centerLat + dLat).coerceIn(-85.0, 85.0)
        val minLon = (centerLon - dLon).coerceIn(-180.0, 180.0)
        val maxLon = (centerLon + dLon).coerceIn(-180.0, 180.0)

        val result = ArrayList<TileCoord>()
        for (z in minZoom.coerceIn(1, 16)..maxZoom.coerceIn(minZoom, 16)) {
            val nw = latLonToTile(maxLat, minLon, z)
            val se = latLonToTile(minLat, maxLon, z)
            val xStart = minOf(nw.x, se.x)
            val xEnd = maxOf(nw.x, se.x)
            val yStart = minOf(nw.y, se.y)
            val yEnd = maxOf(nw.y, se.y)
            for (x in xStart..xEnd) {
                for (y in yStart..yEnd) {
                    result.add(TileCoord(z, x, y))
                }
            }
        }
        return result
    }

    fun estimateDownloadMb(tileCount: Int, includeHandset565: Boolean = true): Double {
        val pngBytes = tileCount.toLong() * AVG_PNG_TILE_BYTES
        val handsetBytes = if (includeHandset565) minOf(tileCount, 24).toLong() * 36_000L else 0L
        return (pngBytes + handsetBytes) / (1024.0 * 1024.0)
    }

    /** Straight-line offline Haversine distance in meters between two WGS84 points. */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return EARTH_RADIUS_M * 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
    }

    /** Initial forward compass bearing in degrees [0, 360). */
    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLam = Math.toRadians(lon2 - lon1)
        val y = sin(dLam) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLam)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    fun compassCardinal(bearingDeg: Double): String {
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((bearingDeg % 360.0) + 360.0) % 360.0 + 22.5).toInt() / 45 % 8
        return dirs[idx]
    }

    fun formatDistance(meters: Double): String {
        return when {
            meters < 1000.0 -> "${meters.toInt()} m"
            meters < 10_000.0 -> String.format(java.util.Locale.US, "%.2f km", meters / 1000.0)
            else -> String.format(java.util.Locale.US, "%.1f km", meters / 1000.0)
        }
    }

    /**
     * Converts an ARGB pixel array into BaseOS little-endian RGB565 `.565` bytes
     * (2 bytes per pixel, matching `MAP_CACHE_DIR` in `prabhaflutes/bt_phone`).
     */
    fun argbToRaw565Bytes(argbPixels: IntArray): ByteArray {
        val out = ByteArray(argbPixels.size * 2)
        for (i in argbPixels.indices) {
            val v = Rle565Decoder.argbToRgb565(argbPixels[i])
            out[i * 2] = (v and 0xFF).toByte()
            out[i * 2 + 1] = ((v ushr 8) and 0xFF).toByte()
        }
        return out
    }

    /**
     * Builds a compact BaseOS `.565` map tile pack header + RGB565 payload.
     * Header (12 bytes): `"B565"` magic + uint16 width + uint16 height + uint8 zoom + uint8 count + uint16 reserved.
     */
    fun buildHandset565Pack(zoom: Int, width: Int, height: Int, argbPixels: IntArray): ByteArray {
        val raw = argbToRaw565Bytes(argbPixels)
        val out = ByteArray(12 + raw.size)
        out[0] = 'B'.code.toByte()
        out[1] = '5'.code.toByte()
        out[2] = '6'.code.toByte()
        out[3] = '5'.code.toByte()
        out[4] = (width and 0xFF).toByte()
        out[5] = ((width ushr 8) and 0xFF).toByte()
        out[6] = (height and 0xFF).toByte()
        out[7] = ((height ushr 8) and 0xFF).toByte()
        out[8] = zoom.coerceIn(0, 255).toByte()
        out[9] = 1
        out[10] = 0
        out[11] = 0
        System.arraycopy(raw, 0, out, 12, raw.size)
        return out
    }

    fun isValidTileCoord(z: Int, x: Int, y: Int): Boolean {
        val max = (1 shl z)
        return z in 1..18 && abs(x) < max && x >= 0 && y in 0 until max
    }
}
