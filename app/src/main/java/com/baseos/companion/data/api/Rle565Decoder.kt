package com.baseos.companion.data.api

/**
 * Decodes BaseOS v4.2 `/fb` PackBits-style little-endian RGB565 RLE payloads into 240x240 ARGB_8888 pixels.
 * Exact mirror of `encodeAndSendStrip` / `decodeRle` in `prabhaflutes/bt_phone/main/web_mirror.cpp`.
 */
object Rle565Decoder {
    const val WIDTH = 240
    const val HEIGHT = 240
    const val PIXEL_COUNT = WIDTH * HEIGHT // 57,600
    const val RAW_RGB565_BYTES = PIXEL_COUNT * 2 // 115,200

    /**
     * Decodes either `rle565` or raw RGB565 LE into an [IntArray] of size [PIXEL_COUNT] (`0xFFRRGGBB`).
     * Returns `null` if the payload is truncated or malformed.
     */
    fun decode(bytes: ByteArray, encodingHeader: String?): IntArray? {
        return when {
            encodingHeader.equals("rle565", ignoreCase = true) -> decodeRle565(bytes)
            bytes.size == RAW_RGB565_BYTES -> decodeRawRgb565(bytes)
            else -> decodeRle565(bytes)
        }
    }

    fun decodeRle565(data: ByteArray): IntArray? {
        val out = IntArray(PIXEL_COUNT)
        var p = 0
        var outIdx = 0
        val len = data.size

        while (p < len && outIdx < PIXEL_COUNT) {
            val header = data[p++].toInt() and 0xFF
            if ((header and 0x80) == 0) {
                val count = header + 1
                if (p + 1 >= len) return null
                val lo = data[p++].toInt() and 0xFF
                val hi = data[p++].toInt() and 0xFF
                val argb = rgb565ToArgb(lo or (hi shl 8))
                val end = (outIdx + count).coerceAtMost(PIXEL_COUNT)
                while (outIdx < end) {
                    out[outIdx++] = argb
                }
            } else {
                val count = (header and 0x7F) + 1
                var remaining = count
                while (remaining > 0 && outIdx < PIXEL_COUNT) {
                    if (p + 1 >= len) return null
                    val lo = data[p++].toInt() and 0xFF
                    val hi = data[p++].toInt() and 0xFF
                    out[outIdx++] = rgb565ToArgb(lo or (hi shl 8))
                    remaining--
                }
            }
        }
        return if (outIdx == PIXEL_COUNT) out else null
    }

    fun decodeRawRgb565(data: ByteArray): IntArray? {
        if (data.size != RAW_RGB565_BYTES) return null
        val out = IntArray(PIXEL_COUNT)
        var p = 0
        var i = 0
        while (i < PIXEL_COUNT) {
            val lo = data[p++].toInt() and 0xFF
            val hi = data[p++].toInt() and 0xFF
            out[i++] = rgb565ToArgb(lo or (hi shl 8))
        }
        return out
    }

    /**
     * Same fast integer RGB565 → RGB888 bit expansion used by `web_mirror.cpp`.
     */
    fun rgb565ToArgb(v: Int): Int {
        val r = (((v ushr 11) and 0x1F) * 527 + 23) ushr 6
        val g = (((v ushr 5) and 0x3F) * 259 + 33) ushr 6
        val b = ((v and 0x1F) * 527 + 23) ushr 6
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun argbToRgb565(argb: Int): Int {
        val r = ((argb ushr 16) and 0xFF) ushr 3
        val g = ((argb ushr 8) and 0xFF) ushr 2
        val b = (argb and 0xFF) ushr 3
        return (r shl 11) or (g shl 5) or b
    }

    /**
     * Utility encoder (used for unit testing round-trips and Demo framebuffer verification).
     */
    fun encodeRle565(argbPixels: IntArray): ByteArray {
        val rgb565 = IntArray(argbPixels.size) { argbToRgb565(argbPixels[it]) }
        val buf = ArrayList<Byte>(rgb565.size / 2)
        var i = 0
        val count = rgb565.size
        while (i < count) {
            val v = rgb565[i]
            var run = 1
            while (i + run < count && run < 128 && rgb565[i + run] == v) run++
            if (run >= 2) {
                buf.add((run - 1).toByte())
                buf.add((v and 0xFF).toByte())
                buf.add(((v ushr 8) and 0xFF).toByte())
                i += run
            } else {
                val start = i
                var lit = 0
                while (i < count && lit < 128) {
                    if (i + 2 < count && rgb565[i] == rgb565[i + 1] && rgb565[i] == rgb565[i + 2]) break
                    i++
                    lit++
                }
                buf.add((0x80 or (lit - 1)).toByte())
                for (k in 0 until lit) {
                    val w = rgb565[start + k]
                    buf.add((w and 0xFF).toByte())
                    buf.add(((w ushr 8) and 0xFF).toByte())
                }
            }
        }
        return buf.toByteArray()
    }
}
