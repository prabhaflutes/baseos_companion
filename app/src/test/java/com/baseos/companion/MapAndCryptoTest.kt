package com.baseos.companion

import com.baseos.companion.util.HashAndChunking
import com.baseos.companion.util.OsmTileMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapAndCryptoTest {

    @Test
    fun osmTileMathRoundTripsAndComputesDistanceBearing() {
        val lat = 25.5941
        val lon = 85.1376
        val zoom = 13
        val tile = OsmTileMath.latLonToTile(lat, lon, zoom)
        assertTrue(OsmTileMath.isValidTileCoord(zoom, tile.x, tile.y))

        val (wx, wy) = OsmTileMath.latLonToWorldPixel(lat, lon, zoom)
        val (rLat, rLon) = OsmTileMath.worldPixelToLatLon(wx, wy, zoom)
        assertEquals(lat, rLat, 0.0005)
        assertEquals(lon, rLon, 0.0005)

        val dist = OsmTileMath.distanceMeters(25.5941, 85.1376, 25.6093, 85.1235)
        assertTrue("Expected ~2.2km, got $dist", dist in 1800.0..2600.0)

        val brg = OsmTileMath.bearingDegrees(25.5941, 85.1376, 25.6941, 85.1376)
        assertEquals("N", OsmTileMath.compassCardinal(brg))

        val region = OsmTileMath.tilesForRegion(lat, lon, 3.0, 11, 13)
        assertTrue(region.isNotEmpty())
        assertTrue(OsmTileMath.estimateDownloadMb(region.size) > 0.0)
    }

    @Test
    fun buildsValidHandset565PackHeader() {
        val pixels = IntArray(16 * 16) { 0xFF15803D.toInt() }
        val pack = OsmTileMath.buildHandset565Pack(13, 16, 16, pixels)
        assertEquals(12 + 16 * 16 * 2, pack.size)
        assertEquals('B'.code.toByte(), pack[0])
        assertEquals('5'.code.toByte(), pack[1])
        assertEquals('6'.code.toByte(), pack[2])
        assertEquals('5'.code.toByte(), pack[3])
        assertEquals(13.toByte(), pack[8])
    }

    @Test
    fun chunkSha256MatchesWholeFileDigestAndValidatesOtaCap() {
        val payload = ByteArray(40_000) { (it * 37 + 11).toByte() }
        val wholeHash = HashAndChunking.sha256Hex(payload)
        val chunks = HashAndChunking.splitIntoChunks(payload, 16 * 1024)
        assertEquals(3, chunks.size)
        assertEquals(wholeHash, HashAndChunking.sha256HexOfChunks(chunks))

        val validApp = ByteArray(64_000).apply { this[0] = HashAndChunking.ESP32_IMAGE_MAGIC }
        assertTrue(HashAndChunking.inspectOtaBinary("BaseOS_v4.2_app.bin", validApp).safeForOta)

        val tooLarge = ByteArray(HashAndChunking.APP1_MAX_OTA_BYTES.toInt() + 1024).apply { this[0] = HashAndChunking.ESP32_IMAGE_MAGIC }
        val resLarge = HashAndChunking.inspectOtaBinary("huge.bin", tooLarge)
        assertFalse(resLarge.safeForOta)
        assertTrue(resLarge.needsUsbOtgGuide)

        val merged = ByteArray(64_000).apply { this[0] = HashAndChunking.ESP32_IMAGE_MAGIC }
        val resMerged = HashAndChunking.inspectOtaBinary("BaseOS_v4.2_merged.bin", merged)
        assertFalse(resMerged.safeForOta)
        assertTrue(resMerged.needsUsbOtgGuide)
    }
}
