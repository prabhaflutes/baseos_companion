package com.baseos.companion.data.demo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.baseos.companion.data.api.BaseOsApiClient
import com.baseos.companion.data.api.BaseOsKeys
import com.baseos.companion.data.api.CallState
import com.baseos.companion.data.api.DeviceStatus
import com.baseos.companion.data.api.FrameData
import com.baseos.companion.data.api.FsEntry
import com.baseos.companion.data.api.FsListResponse
import com.baseos.companion.data.api.StorageBreakdown
import com.baseos.companion.util.TimeFormat
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.sin

/**
 * Interactive Demo Mode engine simulating:
 *  - A 240x240 BaseOS v4.2 handset display matching the attached design PDF
 *  - Virtual D-pad / keypad / torch / SOS / call / alert banner transitions
 *  - A full virtual SD card filesystem (pre-populated with `/apps`, `/memos`, `/maps`, `/contacts.vcf`)
 *    so wireless file management can be tested end-to-end without hardware.
 */
class DemoHandsetEngine {
    enum class MockScreen { HOME, MENU, APPS, ALERTS, DIALER, CALL, SOS, TORCH }

    private var frameSeq = 1L
    private var screen = MockScreen.HOME
    private var focusIndex = 1 // Apps focused by default (matching PDF)
    private var dialText = ""
    private var toastTitle = ""
    private var toastBody = ""
    private var lastToastMs = 0L
    private var flashUntilMs = 0L
    private var ringing = false
    private var sosActive = false
    private var torchOn = false
    private var sdReady = false
    private var simulatedCallState = CallState.IDLE
    private var batteryPct = 84
    private var uptimeBaseMs = System.currentTimeMillis() - 1_240_000L

    private val bitmap = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pixelBuffer = IntArray(240 * 240)

    // Virtual SD Card Filesystem (capacity: 32 GB demo card)
    private val demoSdTotalBytes = 32L * 1024L * 1024L * 1024L
    private val virtualDirs = linkedSetOf("/", "/apps", "/memos", "/maps")
    private val virtualFiles = linkedMapOf<String, VirtualFile>()

    data class VirtualFile(
        val data: ByteArray,
        val modifiedMs: Long = System.currentTimeMillis()
    )

    init {
        seedVirtualSd()
    }

    private fun seedVirtualSd() {
        val now = System.currentTimeMillis()
        virtualFiles["/apps/calc.bapp"] = VirtualFile(
            data = ByteArray(1852) { (it * 31 + 7).toByte() },
            modifiedMs = now - 86_400_000L * 4
        )
        virtualFiles["/apps/snake.bapp"] = VirtualFile(
            data = ByteArray(2113) { (it * 17 + 13).toByte() },
            modifiedMs = now - 86_400_000L * 2
        )
        virtualFiles["/apps/weather.bapp"] = VirtualFile(
            data = ByteArray(2138) { (it * 29 + 3).toByte() },
            modifiedMs = now - 86_400_000L * 6
        )
        virtualFiles["/memos/memo_001.wav"] = VirtualFile(
            data = generateGentleChimeWav(2.2),
            modifiedMs = now - 3_600_000L * 5
        )
        virtualFiles["/memos/memo_002.wav"] = VirtualFile(
            data = generateGentleChimeWav(3.4),
            modifiedMs = now - 86_400_000L * 2
        )
        virtualFiles["/contacts.vcf"] = VirtualFile(
            data = buildString {
                appendLine("BEGIN:VCARD")
                appendLine("VERSION:3.0")
                appendLine("FN:Mum")
                appendLine("TEL:+919800000002")
                appendLine("END:VCARD")
                appendLine("BEGIN:VCARD")
                appendLine("VERSION:3.0")
                appendLine("FN:Dad")
                appendLine("TEL:+919800000003")
                appendLine("END:VCARD")
                appendLine("BEGIN:VCARD")
                appendLine("VERSION:3.0")
                appendLine("FN:Home")
                appendLine("TEL:+919800000004")
                appendLine("END:VCARD")
            }.toByteArray(Charsets.UTF_8),
            modifiedMs = now - 86_400_000L
        )
        virtualFiles["/calllog.txt"] = VirtualFile(
            data = buildString {
                appendLine("IN|Mum|+919800000002|142|${now - 1_800_000L}")
                appendLine("OUT|Dad|+919800000003|58|${now - 7_200_000L}")
                appendLine("MISSED|Rohan|+919811223344|0|${now - 21_600_000L}")
                appendLine("IN|Work|+919800000005|215|${now - 86_400_000L}")
            }.toByteArray(Charsets.UTF_8),
            modifiedMs = now - 1_800_000L
        )
        virtualFiles["/maps/patna_z13.565"] = VirtualFile(
            data = ByteArray(18_432) { (it % 251).toByte() },
            modifiedMs = now - 86_400_000L * 10
        )
        virtualFiles["/notes.txt"] = VirtualFile(
            data = (
                "${com.baseos.companion.BrandConfig.OS_NAME} v4.2 Field Notes\n" +
                    "-----------------------\n" +
                    "- HFP calling dedicated to Bluetooth Classic (240 MHz).\n" +
                    "- Wi-Fi HTTP mirror pauses automatically during active calls.\n" +
                    "- Use the ${com.baseos.companion.BrandConfig.APP_NAME} Files tab to drop .bapp apps into /apps.\n"
                ).toByteArray(Charsets.UTF_8),
            modifiedMs = now - 14_400_000L
        )
    }

    /** Generates a pleasant 8 kHz 16-bit mono WAV so Voice Memo playback works live in Demo Mode! */
    private fun generateGentleChimeWav(durationSec: Double = 2.2): ByteArray {
        val sampleRate = 8000
        val numSamples = (sampleRate * durationSec).toInt()
        val dataSize = numSamples * 2
        val out = ByteArrayOutputStream(44 + dataSize)

        fun writeAscii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeLeInt(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
            out.write((v ushr 16) and 0xFF)
            out.write((v ushr 24) and 0xFF)
        }
        fun writeLeShort(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
        }

        writeAscii("RIFF")
        writeLeInt(36 + dataSize)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeLeInt(16)
        writeLeShort(1) // PCM
        writeLeShort(1) // Mono
        writeLeInt(sampleRate)
        writeLeInt(sampleRate * 2)
        writeLeShort(2)
        writeLeShort(16)
        writeAscii("data")
        writeLeInt(dataSize)

        val freqs = doubleArrayOf(523.25, 659.25, 783.99, 659.25)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val noteIdx = (t / 0.55).toInt().coerceAtMost(freqs.lastIndex)
            val noteLocal = t - noteIdx * 0.55
            val env = (1.0 - (noteLocal / 0.55)).coerceIn(0.0, 1.0) * (noteLocal * 35.0).coerceIn(0.0, 1.0)
            val sample = (sin(2.0 * PI * freqs[noteIdx] * t) * 9000.0 * env).toInt().coerceIn(-32767, 32767)
            writeLeShort(sample)
        }
        return out.toByteArray()
    }

    fun setSdReady(ready: Boolean) {
        sdReady = ready
        frameSeq++
    }

    fun setSimulatedCallState(state: CallState) {
        simulatedCallState = state
        screen = if (state.isCallActiveOrRinging) MockScreen.CALL else MockScreen.HOME
        frameSeq++
    }

    fun setTorch(on: Boolean) {
        torchOn = on
        screen = if (on) MockScreen.TORCH else MockScreen.HOME
        showToast("AUX1 Torch", if (on) "Torch ON" else "Torch OFF")
        frameSeq++
    }

    fun setSos(active: Boolean) {
        sosActive = active
        screen = if (active) MockScreen.SOS else MockScreen.HOME
        if (active) showToast("SOS ACTIVE", "Siren & beacon triggered")
        frameSeq++
    }

    fun triggerFind(action: String) {
        when (action) {
            "ring" -> {
                ringing = true
                showToast("Find Handset", "Ringing loudly...")
            }
            "flash" -> {
                flashUntilMs = System.currentTimeMillis() + 2600L
                showToast("Find Handset", "Flashing screen")
            }
            else -> ringing = false
        }
        frameSeq++
    }

    fun showToast(title: String, body: String) {
        toastTitle = title.take(22)
        toastBody = body.take(40)
        lastToastMs = System.currentTimeMillis()
        frameSeq++
    }

    fun injectText(text: String, submit: Boolean) {
        dialText = (dialText + text).take(28)
        screen = MockScreen.DIALER
        if (submit) {
            showToast("Text Sent", dialText)
        }
        frameSeq++
    }

    fun handleKey(bit: Int, hold: Boolean) {
        if (ringing) ringing = false
        when (bit) {
            BaseOsKeys.HOME -> screen = MockScreen.HOME
            BaseOsKeys.BACK -> {
                when {
                    sosActive -> sosActive = false
                    torchOn -> torchOn = false
                    screen == MockScreen.DIALER && dialText.isNotEmpty() -> {
                        dialText = if (hold) "" else dialText.dropLast(1)
                    }
                    else -> screen = MockScreen.HOME
                }
            }
            BaseOsKeys.MENU -> {
                screen = if (screen == MockScreen.MENU) MockScreen.HOME else MockScreen.MENU
                focusIndex = 0
            }
            BaseOsKeys.ACTION -> {
                screen = if (screen == MockScreen.CALL) MockScreen.HOME else MockScreen.CALL
            }
            BaseOsKeys.AUX1 -> setTorch(!torchOn)
            BaseOsKeys.LEFT -> focusIndex = (focusIndex + 2) % 3
            BaseOsKeys.RIGHT -> focusIndex = (focusIndex + 1) % 3
            BaseOsKeys.UP -> focusIndex = (focusIndex + 3) % 4
            BaseOsKeys.DOWN -> focusIndex = (focusIndex + 1) % 4
            BaseOsKeys.SELECT -> {
                when (screen) {
                    MockScreen.HOME -> screen = when (focusIndex) {
                        0 -> MockScreen.MENU
                        1 -> MockScreen.APPS
                        else -> MockScreen.ALERTS
                    }
                    MockScreen.DIALER -> showToast("Dialing", dialText.ifBlank { "Last number" })
                    else -> screen = MockScreen.HOME
                }
            }
            in BaseOsKeys.T9_1..BaseOsKeys.T9_9 -> {
                val digit = ('1' + (bit - BaseOsKeys.T9_1))
                dialText = (dialText + digit).take(20)
                screen = MockScreen.DIALER
            }
            BaseOsKeys.ZERO -> {
                dialText = (dialText + "0").take(20)
                screen = MockScreen.DIALER
            }
            BaseOsKeys.STAR -> {
                dialText = (dialText + "*").take(20)
                screen = MockScreen.DIALER
            }
            BaseOsKeys.HASH -> {
                dialText = (dialText + "#").take(20)
                screen = MockScreen.DIALER
            }
        }
        frameSeq++
    }

    fun getStatus(): DeviceStatus {
        val breakdown = storageBreakdown()
        val usedMb = (breakdown.usedBytes / (1024L * 1024L)).coerceAtLeast(if (sdReady && breakdown.usedBytes > 0) 1L else 0L)
        return DeviceStatus(
            version = "4.2.0",
            deviceId = "DEV-DEMO",
            batteryPct = batteryPct,
            sdReady = sdReady,
            sdTotalMb = if (sdReady) demoSdTotalBytes / (1024L * 1024L) else 0L,
            sdUsedMb = if (sdReady) usedMb else 0L,
            wifiLinked = !simulatedCallState.isCallActiveOrRinging,
            mirrorOn = true,
            btConnected = true,
            phoneName = "Demo Phone",
            callState = simulatedCallState,
            widebandMsbc = true,
            torchOn = torchOn,
            sosActive = sosActive,
            alarmsActive = 2,
            freeHeap = 71_680L,
            largestBlock = 40_960L,
            totalSram = 327_680L,
            uptimeSec = ((System.currentTimeMillis() - uptimeBaseMs) / 1000L).coerceAtLeast(0L),
            epochSec = System.currentTimeMillis() / 1000L
        )
    }

    fun renderFrame(): FrameData {
        val now = System.currentTimeMillis()
        val flashActive = now < flashUntilMs && ((now / 180L) % 2L == 0L)

        if (flashActive) {
            canvas.drawColor(Color.WHITE)
        } else {
            when (screen) {
                MockScreen.HOME -> drawHomeScreen()
                MockScreen.TORCH -> drawTorchScreen()
                MockScreen.SOS -> drawSosScreen()
                MockScreen.CALL -> drawCallScreen()
                MockScreen.DIALER -> drawDialerScreen()
                MockScreen.MENU -> drawListScreen("Menu", listOf("Phone & Speed Dial", "Alarms & Timer", "Voice Memos", "Settings"))
                MockScreen.APPS -> drawListScreen("Apps", listOf("Calculator .bapp", "Snake .bapp", "Weather .bapp", if (sdReady) "SD Card Ready" else "No SD Card"))
                MockScreen.ALERTS -> drawListScreen("Alerts", listOf(toastTitle.ifBlank { "WhatsApp · Mum" }, toastBody.ifBlank { "Call me when free" }, "Bank OTP · 482913"))
            }
        }

        // Overlay incoming alert pill for 4 seconds
        if (!flashActive && toastTitle.isNotBlank() && now - lastToastMs < 4500L && screen != MockScreen.SOS) {
            paint.color = Color.parseColor("#EE141824")
            canvas.drawRoundRect(RectF(10f, 10f, 230f, 56f), 12f, 12f, paint)
            paint.color = Color.parseColor("#4ADE80")
            paint.textSize = 11f
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText(toastTitle, 20f, 29f, paint)
            paint.color = Color.WHITE
            paint.textSize = 10f
            paint.typeface = Typeface.DEFAULT
            canvas.drawText(toastBody, 20f, 45f, paint)
        }

        bitmap.getPixels(pixelBuffer, 0, 240, 0, 0, 240, 240)
        return FrameData(frameSeq, pixelBuffer.copyOf())
    }

    private fun drawHomeScreen() {
        // Upper purple-indigo gradient matching PDF
        paint.shader = LinearGradient(
            0f, 0f, 0f, 152f,
            Color.parseColor("#4B45C6"),
            Color.parseColor("#6B42C1"),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, 240f, 152f, paint)
        paint.shader = null

        // Lower warm cream dock
        paint.color = Color.parseColor("#EFECE4")
        canvas.drawRect(0f, 152f, 240f, 240f, paint)

        // Subtle status glyphs
        paint.color = Color.parseColor("#C7D2FE")
        paint.textSize = 10f
        paint.typeface = Typeface.DEFAULT
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(if (sdReady) "SD · $batteryPct%" else "$batteryPct%", 228f, 18f, paint)

        // Big crisp clock
        paint.color = Color.WHITE
        paint.textSize = 48f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(TimeFormat.clockNow(), 120f, 92f, paint)

        // Subline
        paint.color = Color.parseColor("#E0E7FF")
        paint.textSize = 13f
        paint.typeface = Typeface.DEFAULT
        val sub = when {
            ringing -> "Ringing from app..."
            simulatedCallState.isCallActiveOrRinging -> "Call active · Wi-Fi paused"
            else -> "Ready · BT linked"
        }
        canvas.drawText(sub, 120f, 118f, paint)

        // 4 colorful rounded app squares matching PDF
        val tileColors = listOf("#15803D", "#1D6FD8", "#C8255E", "#6D4AFF")
        val tileSize = 38f
        val gap = 14f
        val startX = (240f - (tileSize * 4 + gap * 3)) / 2f
        val tileY = 166f
        for (i in 0 until 4) {
            val left = startX + i * (tileSize + gap)
            paint.color = Color.parseColor(tileColors[i])
            canvas.drawRoundRect(RectF(left, tileY, left + tileSize, tileY + tileSize), 10f, 10f, paint)
            if (i == focusIndex) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.5f
                paint.color = Color.parseColor("#1A1A18")
                canvas.drawRoundRect(RectF(left - 2f, tileY - 2f, left + tileSize + 2f, tileY + tileSize + 2f), 11f, 11f, paint)
                paint.style = Paint.Style.FILL
            }
        }

        // Bottom soft-key labels
        val labels = listOf("Menu", "Apps", "Alerts")
        paint.textSize = 11f
        paint.textAlign = Paint.Align.CENTER
        labels.forEachIndexed { idx, label ->
            val x = when (idx) {
                0 -> 38f
                1 -> 120f
                else -> 202f
            }
            paint.typeface = if (idx == 1) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            paint.color = if (idx == 1) Color.parseColor("#1A1A18") else Color.parseColor("#5C5B55")
            canvas.drawText(label, x, 226f, paint)
        }
    }

    private fun drawListScreen(title: String, items: List<String>) {
        canvas.drawColor(Color.parseColor("#141824"))
        paint.color = Color.parseColor("#1E263B")
        canvas.drawRect(0f, 0f, 240f, 38f, paint)
        paint.color = Color.WHITE
        paint.textSize = 16f
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(title, 16f, 25f, paint)

        items.forEachIndexed { idx, item ->
            val y = 52f + idx * 42f
            val selected = idx == (focusIndex % items.size)
            paint.color = if (selected) Color.parseColor("#15803D") else Color.parseColor("#1E2436")
            canvas.drawRoundRect(RectF(14f, y, 226f, y + 34f), 8f, 8f, paint)
            paint.color = Color.WHITE
            paint.textSize = 13f
            paint.typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            canvas.drawText(item, 26f, y + 22f, paint)
        }
    }

    private fun drawDialerScreen() {
        canvas.drawColor(Color.parseColor("#F5F4EF"))
        paint.color = Color.parseColor("#15803D")
        canvas.drawRect(0f, 0f, 240f, 34f, paint)
        paint.color = Color.WHITE
        paint.textSize = 14f
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("Dial / Input", 14f, 22f, paint)

        paint.color = Color.WHITE
        canvas.drawRoundRect(RectF(14f, 52f, 226f, 152f), 12f, 12f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.parseColor("#E5E3DC")
        canvas.drawRoundRect(RectF(14f, 52f, 226f, 152f), 12f, 12f, paint)
        paint.style = Paint.Style.FILL

        paint.color = Color.parseColor("#1A1A18")
        paint.textSize = if (dialText.length > 10) 18f else 28f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(dialText.ifBlank { "_" }, 120f, 110f, paint)

        paint.color = Color.parseColor("#5C5B55")
        paint.textSize = 11f
        canvas.drawText("CALL to dial · BACK to erase", 120f, 206f, paint)
    }

    private fun drawCallScreen() {
        canvas.drawColor(Color.parseColor("#0F5A2B"))
        paint.color = Color.parseColor("#BBF7D0")
        paint.textSize = 13f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("BT CLASSIC HFP · 16 kHz mSBC", 120f, 54f, paint)
        paint.color = Color.WHITE
        paint.textSize = 24f
        paint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText("Mum", 120f, 110f, paint)
        paint.textSize = 16f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText(if (simulatedCallState == CallState.INCOMING) "Incoming Call" else "Call Active · 00:42", 120f, 140f, paint)
        paint.color = Color.parseColor("#D1FAE5")
        paint.textSize = 11f
        canvas.drawText("Wi-Fi paused for clear audio", 120f, 205f, paint)
    }

    private fun drawSosScreen() {
        canvas.drawColor(Color.parseColor("#DC2626"))
        paint.color = Color.WHITE
        paint.textSize = 36f
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("SOS", 120f, 110f, paint)
        paint.textSize = 14f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("Emergency siren active", 120f, 142f, paint)
        paint.textSize = 11f
        canvas.drawText("Press BACK to cancel", 120f, 202f, paint)
    }

    private fun drawTorchScreen() {
        canvas.drawColor(Color.parseColor("#FFFBEA"))
        paint.color = Color.parseColor("#B45309")
        paint.textSize = 18f
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("TORCH ON", 120f, 118f, paint)
        paint.textSize = 12f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("Press AUX1 or BACK to dim", 120f, 145f, paint)
    }

    // -----------------------------------------------------------------
    //  Virtual SD Card Filesystem (Demo Mode)
    // -----------------------------------------------------------------

    @Synchronized
    fun fsList(rawPath: String): FsListResponse {
        val dir = BaseOsApiClient.normalizeSdPath(rawPath)
        val breakdown = storageBreakdown()
        if (!sdReady) {
            return FsListResponse(path = dir, sdReady = false, sdTotalMb = 0, sdUsedMb = 0, entries = emptyList())
        }
        val childDirs = linkedSetOf<String>()
        val childFiles = mutableListOf<FsEntry>()
        val prefix = if (dir == "/") "/" else "$dir/"

        for (d in virtualDirs) {
            if (d == dir || !d.startsWith(prefix)) continue
            val rest = d.removePrefix(prefix)
            val topName = rest.substringBefore('/')
            if (topName.isNotEmpty()) childDirs.add(topName)
        }
        for ((filePath, vf) in virtualFiles) {
            if (!filePath.startsWith(prefix)) continue
            val rest = filePath.removePrefix(prefix)
            if ('/' in rest) {
                childDirs.add(rest.substringBefore('/'))
            } else if (rest.isNotEmpty()) {
                childFiles.add(FsEntry(name = rest, isDir = false, size = vf.data.size.toLong(), modified = vf.modifiedMs))
            }
        }

        val entries = childDirs.sortedBy { it.lowercase() }.map {
            FsEntry(name = it, isDir = true, size = 0, modified = System.currentTimeMillis())
        } + childFiles.sortedBy { it.name.lowercase() }

        return FsListResponse(
            path = dir,
            sdReady = true,
            sdTotalMb = demoSdTotalBytes / (1024L * 1024L),
            sdUsedMb = (breakdown.usedBytes / (1024L * 1024L)).coerceAtLeast(1L),
            entries = entries
        )
    }

    @Synchronized
    fun fsMkdir(rawPath: String): Result<Unit> {
        if (!sdReady) return Result.failure(IllegalStateException("No SD card inserted"))
        val path = BaseOsApiClient.normalizeSdPath(rawPath)
        if (path == "/" || virtualDirs.contains(path) || virtualFiles.containsKey(path)) {
            return Result.failure(IllegalStateException("Folder already exists"))
        }
        virtualDirs.add(path)
        return Result.success(Unit)
    }

    @Synchronized
    fun fsUpload(dir: String, fileName: String, bytes: ByteArray): Result<String> {
        if (!sdReady) return Result.failure(IllegalStateException("No SD card inserted"))
        val normDir = BaseOsApiClient.normalizeSdPath(dir)
        val cleanName = fileName.replace('/', '_').replace('\\', '_').trim().ifBlank { "file.bin" }
        val fullPath = if (normDir == "/") "/$cleanName" else "$normDir/$cleanName"
        virtualDirs.add(normDir)
        virtualFiles[fullPath] = VirtualFile(bytes, System.currentTimeMillis())
        showToast("Uploaded to SD", cleanName)
        return Result.success("Uploaded $cleanName (${TimeFormat.formatBytes(bytes.size.toLong())})")
    }

    @Synchronized
    fun fsDownload(rawPath: String): Result<ByteArray> {
        if (!sdReady) return Result.failure(IllegalStateException("No SD card inserted"))
        val path = BaseOsApiClient.normalizeSdPath(rawPath)
        val file = virtualFiles[path] ?: return Result.failure(IllegalStateException("File not found"))
        return Result.success(file.data.copyOf())
    }

    @Synchronized
    fun fsRename(rawSrc: String, rawDst: String): Result<Unit> {
        if (!sdReady) return Result.failure(IllegalStateException("No SD card inserted"))
        val src = BaseOsApiClient.normalizeSdPath(rawSrc)
        val dst = BaseOsApiClient.normalizeSdPath(rawDst)
        if (src == dst) return Result.success(Unit)

        val file = virtualFiles[src]
        if (file != null) {
            virtualFiles.remove(src)
            virtualFiles[dst] = file.copy(modifiedMs = System.currentTimeMillis())
            return Result.success(Unit)
        }
        if (virtualDirs.contains(src)) {
            val newDirs = virtualDirs.map {
                when {
                    it == src -> dst
                    it.startsWith("$src/") -> dst + it.removePrefix(src)
                    else -> it
                }
            }
            virtualDirs.clear()
            virtualDirs.addAll(newDirs)

            val updatedFiles = linkedMapOf<String, VirtualFile>()
            for ((k, v) in virtualFiles) {
                val nk = if (k.startsWith("$src/")) dst + k.removePrefix(src) else k
                updatedFiles[nk] = v
            }
            virtualFiles.clear()
            virtualFiles.putAll(updatedFiles)
            return Result.success(Unit)
        }
        return Result.failure(IllegalStateException("Item not found"))
    }

    @Synchronized
    fun fsCopy(rawSrc: String, rawDst: String): Result<Unit> {
        if (!sdReady) return Result.failure(IllegalStateException("No SD card inserted"))
        val src = BaseOsApiClient.normalizeSdPath(rawSrc)
        val dst = BaseOsApiClient.normalizeSdPath(rawDst)
        val file = virtualFiles[src] ?: return Result.failure(IllegalStateException("Only files can be copied in Demo Mode"))
        virtualFiles[dst] = VirtualFile(file.data.copyOf(), System.currentTimeMillis())
        return Result.success(Unit)
    }

    @Synchronized
    fun fsDelete(rawPath: String): Result<Unit> {
        if (!sdReady) return Result.failure(IllegalStateException("No SD card inserted"))
        val path = BaseOsApiClient.normalizeSdPath(rawPath)
        if (virtualFiles.remove(path) != null) return Result.success(Unit)
        if (virtualDirs.remove(path)) {
            virtualDirs.removeAll { it.startsWith("$path/") }
            virtualFiles.keys.removeAll { it.startsWith("$path/") }
            return Result.success(Unit)
        }
        return Result.failure(IllegalStateException("Item not found"))
    }

    @Synchronized
    fun storageBreakdown(): StorageBreakdown {
        if (!sdReady) return StorageBreakdown()
        var memos = 0L
        var apps = 0L
        var maps = 0L
        var other = 0L
        for ((path, vf) in virtualFiles) {
            val sz = vf.data.size.toLong()
            when {
                path.startsWith("/memos/") || path.endsWith(".wav", true) -> memos += sz
                path.startsWith("/apps/") || path.endsWith(".bapp", true) -> apps += sz
                path.startsWith("/maps/") || path.endsWith(".565", true) -> maps += sz
                else -> other += sz
            }
        }
        return StorageBreakdown(memos, apps, maps, other, demoSdTotalBytes)
    }
}
