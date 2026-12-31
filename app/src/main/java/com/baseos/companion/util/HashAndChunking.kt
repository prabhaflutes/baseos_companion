package com.baseos.companion.util

import java.security.MessageDigest

/**
 * SHA-256 verification and chunked transfer utilities for `.bapp` apps, `apps.json`,
 * `.565` offline map packs, large SD files, and safe OTA `.bin` validation.
 */
object HashAndChunking {
    const val DEFAULT_CHUNK_SIZE = 16 * 1024 // 16 KB ESP32-friendly stream chunks
    const val APP1_MAX_OTA_BYTES = 0x160000L // 1,441,792 B (`partitions.csv` app1 cap)
    const val ESP32_IMAGE_MAGIC: Byte = 0xE9.toByte()

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = CharArray(digest.size * 2)
        val chars = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = chars[v ushr 4]
            hex[i * 2 + 1] = chars[v and 0x0F]
        }
        return String(hex)
    }

    fun sha256HexOfChunks(chunks: List<ByteArray>): String {
        val md = MessageDigest.getInstance("SHA-256")
        for (chunk in chunks) {
            md.update(chunk)
        }
        val digest = md.digest()
        val hex = CharArray(digest.size * 2)
        val chars = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = chars[v ushr 4]
            hex[i * 2 + 1] = chars[v and 0x0F]
        }
        return String(hex)
    }

    fun splitIntoChunks(bytes: ByteArray, chunkSize: Int = DEFAULT_CHUNK_SIZE): List<ByteArray> {
        require(chunkSize > 0) { "chunkSize must be positive" }
        if (bytes.isEmpty()) return emptyList()
        val out = ArrayList<ByteArray>((bytes.size + chunkSize - 1) / chunkSize)
        var offset = 0
        while (offset < bytes.size) {
            val end = (offset + chunkSize).coerceAtMost(bytes.size)
            out.add(bytes.copyOfRange(offset, end))
            offset = end
        }
        return out
    }

    data class OtaCheckResult(
        val safeForOta: Boolean,
        val sizeBytes: Long,
        val sha256: String,
        val reason: String,
        val needsUsbOtgGuide: Boolean
    )

    /**
     * Validates a firmware `.bin` against BaseOS DevKit V1 `app1` (`0x160000` / 1.375 MiB).
     * Rejects merged images, oversized files, or non-ESP32 images so the handset cannot be bricked.
     */
    fun inspectOtaBinary(fileName: String, bytes: ByteArray): OtaCheckResult {
        val size = bytes.size.toLong()
        val sha = sha256Hex(bytes)
        val lower = fileName.lowercase()
        val looksMerged = lower.contains("merged") || lower.contains("bootloader") || lower.contains("factory")

        return when {
            looksMerged -> OtaCheckResult(
                safeForOta = false,
                sizeBytes = size,
                sha256 = sha,
                reason = "This looks like a merged/full-flash image. Flash at offset 0x0 via USB-OTG instead of OTA.",
                needsUsbOtgGuide = true
            )
            size > APP1_MAX_OTA_BYTES -> OtaCheckResult(
                safeForOta = false,
                sizeBytes = size,
                sha256 = sha,
                reason = "Exceeds app1 partition cap (${size / 1024} KB > ${APP1_MAX_OTA_BYTES / 1024} KB / 0x160000). Use USB-OTG 0x0 flashing.",
                needsUsbOtgGuide = true
            )
            size < 4096L -> OtaCheckResult(
                safeForOta = false,
                sizeBytes = size,
                sha256 = sha,
                reason = "File is too small to be a valid ESP32 firmware image.",
                needsUsbOtgGuide = false
            )
            bytes[0] != ESP32_IMAGE_MAGIC -> OtaCheckResult(
                safeForOta = false,
                sizeBytes = size,
                sha256 = sha,
                reason = "Missing ESP32 app magic byte (0xE9). Verify this is an app binary, not a merged/corrupt file.",
                needsUsbOtgGuide = true
            )
            else -> OtaCheckResult(
                safeForOta = true,
                sizeBytes = size,
                sha256 = sha,
                reason = "Safe for app1 OTA slot (${size / 1024} KB of ${APP1_MAX_OTA_BYTES / 1024} KB cap).",
                needsUsbOtgGuide = false
            )
        }
    }
}
