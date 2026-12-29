package com.baseos.companion

import com.baseos.companion.data.api.Rle565Decoder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class Rle565DecoderTest {

    @Test
    fun roundTripSolidAndGradientFrame() {
        val pixels = IntArray(Rle565Decoder.PIXEL_COUNT) { idx ->
            val y = idx / Rle565Decoder.WIDTH
            val x = idx % Rle565Decoder.WIDTH
            when {
                y < 150 -> Rle565Decoder.rgb565ToArgb(Rle565Decoder.argbToRgb565(0xFF4B45C6.toInt()))
                x % 16 < 8 -> Rle565Decoder.rgb565ToArgb(Rle565Decoder.argbToRgb565(0xFF15803D.toInt()))
                else -> Rle565Decoder.rgb565ToArgb(Rle565Decoder.argbToRgb565(0xFFEFECE4.toInt()))
            }
        }
        val encoded = Rle565Decoder.encodeRle565(pixels)
        // RLE should be dramatically smaller than raw 115,200 bytes
        assert(encoded.size < Rle565Decoder.RAW_RGB565_BYTES / 3)

        val decoded = Rle565Decoder.decode(encoded, "rle565")
        assertNotNull(decoded)
        assertArrayEquals(pixels, decoded)
    }

    @Test
    fun rawRgb565FallbackDecodesProperly() {
        val raw = ByteArray(Rle565Decoder.RAW_RGB565_BYTES)
        val color565 = Rle565Decoder.argbToRgb565(0xFF15803D.toInt())
        val expected = Rle565Decoder.rgb565ToArgb(color565)
        for (i in 0 until Rle565Decoder.PIXEL_COUNT) {
            raw[i * 2] = (color565 and 0xFF).toByte()
            raw[i * 2 + 1] = ((color565 ushr 8) and 0xFF).toByte()
        }
        val decoded = Rle565Decoder.decode(raw, null)
        assertNotNull(decoded)
        assertEquals(expected, decoded!![0])
        assertEquals(expected, decoded[Rle565Decoder.PIXEL_COUNT - 1])
    }

    @Test
    fun truncatedBufferReturnsNull() {
        val bad = byteArrayOf(0x05, 0x11) // promises 6 pixels, only 1 byte provided
        assertNull(Rle565Decoder.decodeRle565(bad))
    }
}
