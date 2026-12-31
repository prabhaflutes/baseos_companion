package com.baseos.companion.data.maps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.baseos.companion.BrandConfig
import com.baseos.companion.util.OsmTileMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Persistent disk cache for OpenStreetMap raster tiles (`filesDir/osm_tiles/{z}/{x}/{y}.png`)
 * with custom Vachika User-Agent and BaseOS RGB565 `.565` pack converter.
 */
class OsmTileRepository(private val context: Context) {
    private val cacheRoot = File(context.filesDir, "osm_tiles").apply { mkdirs() }
    private val userAgent = "${BrandConfig.APP_NAME}/1.0 (Android Companion; +https://github.com/prabhaflutes/baseos_companion)"

    private fun tileFile(z: Int, x: Int, y: Int): File =
        File(cacheRoot, "$z/$x/$y.png")

    fun hasCachedTile(z: Int, x: Int, y: Int): Boolean {
        val f = tileFile(z, x, y)
        return f.exists() && f.length() > 100L
    }

    fun hasAnyCachedTileNear(lat: Double, lon: Double, zoom: Int = 13): Boolean {
        val c = OsmTileMath.latLonToTile(lat, lon, zoom)
        for (dx in -1..1) {
            for (dy in -1..1) {
                if (hasCachedTile(zoom, c.x + dx, c.y + dy)) return true
            }
        }
        return false
    }

    fun getCachedBitmap(z: Int, x: Int, y: Int): Bitmap? {
        val f = tileFile(z, x, y)
        if (!f.exists() || f.length() < 100L) return null
        return runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
    }

    suspend fun fetchTile(z: Int, x: Int, y: Int, allowNetwork: Boolean = true): Bitmap? =
        withContext(Dispatchers.IO) {
            if (!OsmTileMath.isValidTileCoord(z, x, y)) return@withContext null
            val f = tileFile(z, x, y)
            if (f.exists() && f.length() > 100L) {
                return@withContext runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
            }
            if (!allowNetwork) return@withContext null

            var conn: HttpURLConnection? = null
            runCatching {
                f.parentFile?.mkdirs()
                val url = URL("https://tile.openstreetmap.org/$z/$x/$y.png")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    setRequestProperty("User-Agent", userAgent)
                    connectTimeout = 5000
                    readTimeout = 6000
                    useCaches = true
                }
                if (conn!!.responseCode == 200) {
                    val bytes = conn!!.inputStream.use { it.readBytes() }
                    if (bytes.size > 100) {
                        f.writeBytes(bytes)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } else null
                } else null
            }.getOrNull().also {
                runCatching { conn?.disconnect() }
            }
        }

    /**
     * Downloads tiles for a region into local offline cache (bounded concurrency for OSM politeness)
     * and returns `(downloadedBytes, successCount)`.
     */
    suspend fun downloadRegion(
        centerLat: Double,
        centerLon: Double,
        radiusKm: Double,
        minZoom: Int,
        maxZoom: Int,
        onProgress: (done: Int, total: Int) -> Unit
    ): Pair<Long, Int> = withContext(Dispatchers.IO) {
        val tiles = OsmTileMath.tilesForRegion(centerLat, centerLon, radiusKm, minZoom, maxZoom)
            .take(160) // Cap single-pack download politely for OSM servers
        val sem = Semaphore(4)
        var done = 0
        var okCount = 0
        var bytesTotal = 0L
        val lock = Any()

        coroutineScope {
            tiles.map { t ->
                async {
                    sem.withPermit {
                        val f = tileFile(t.z, t.x, t.y)
                        val already = f.exists() && f.length() > 100L
                        if (!already) {
                            fetchTile(t.z, t.x, t.y, allowNetwork = true)
                        }
                        synchronized(lock) {
                            done++
                            if (f.exists() && f.length() > 100L) {
                                okCount++
                                bytesTotal += f.length()
                            }
                            onProgress(done, tiles.size)
                        }
                    }
                }
            }.awaitAll()
        }
        bytesTotal to okCount
    }

    /**
     * Builds a compact 240x240 RGB565 `.565` handset map pack centered on ([lat], [lon])
     * from cached OSM tiles (or a clean stylized offline fallback raster if uncached).
     */
    suspend fun buildHandset565Pack(lat: Double, lon: Double, zoom: Int): ByteArray =
        withContext(Dispatchers.IO) {
            val out = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(Color.parseColor("#EAECE4"))

            val (centerWx, centerWy) = OsmTileMath.latLonToWorldPixel(lat, lon, zoom)
            val topLeftWx = centerWx - 120.0
            val topLeftWy = centerWy - 120.0

            val startTileX = Math.floorDiv(topLeftWx.toInt(), 256)
            val endTileX = Math.floorDiv((topLeftWx + 240).toInt(), 256)
            val startTileY = Math.floorDiv(topLeftWy.toInt(), 256)
            val endTileY = Math.floorDiv((topLeftWy + 240).toInt(), 256)

            var drewAny = false
            for (tx in startTileX..endTileX) {
                for (ty in startTileY..endTileY) {
                    val bmp = getCachedBitmap(zoom, tx, ty)
                    if (bmp != null) {
                        val dx = (tx * 256.0 - topLeftWx).toFloat()
                        val dy = (ty * 256.0 - topLeftWy).toFloat()
                        canvas.drawBitmap(bmp, dx, dy, null)
                        drewAny = true
                    }
                }
            }

            if (!drewAny) {
                // Clean vector-style fallback grid so Demo / airplane-mode pack creation always succeeds
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                paint.color = Color.parseColor("#D9E8D7")
                canvas.drawRoundRect(20f, 34f, 90f, 96f, 12f, 12f, paint)
                paint.color = Color.WHITE
                paint.strokeWidth = 10f
                canvas.drawLine(0f, 70f, 240f, 45f, paint)
                canvas.drawLine(0f, 155f, 240f, 120f, paint)
                canvas.drawLine(78f, 0f, 66f, 240f, paint)
                canvas.drawLine(170f, 0f, 184f, 240f, paint)
                paint.color = Color.parseColor("#15803D")
                canvas.drawCircle(120f, 120f, 7f, paint)
            }

            val pixels = IntArray(240 * 240)
            out.getPixels(pixels, 0, 240, 0, 0, 240, 240)
            out.recycle()
            OsmTileMath.buildHandset565Pack(zoom, 240, 240, pixels)
        }

    fun deleteRegionTiles(centerLat: Double, centerLon: Double, radiusKm: Double, minZoom: Int, maxZoom: Int) {
        val tiles = OsmTileMath.tilesForRegion(centerLat, centerLon, radiusKm, minZoom, maxZoom)
        for (t in tiles) {
            runCatching { tileFile(t.z, t.x, t.y).delete() }
        }
    }

    fun totalCacheBytes(): Long {
        return runCatching {
            cacheRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }.getOrDefault(0L)
    }
}
