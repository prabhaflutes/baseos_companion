package com.baseos.companion.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit

/**
 * Local Wi-Fi / Hotspot HTTP client for BaseOS v4.2 (`prabhaflutes/bt_phone`).
 * - Fully compatible with unmodified v4.2 (`/`, `/fb`, `/key`, `/upload`).
 * - Uses proposed lightweight `/api/...` and `/api/fs/...` JSON endpoints when available,
 *   returning [ApiResult.EndpointUnsupported] cleanly on HTTP 404.
 * - Attaches optional `?pin=` query param matching `sys_prefs().mirrorPin` (`403` -> [ApiResult.PinRequired]).
 */
class BaseOsApiClient {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val octetMediaType = "application/octet-stream".toMediaType()

    private val fastClient = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(4500, TimeUnit.MILLISECONDS)
        .writeTimeout(4500, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val transferClient = OkHttpClient.Builder()
        .connectTimeout(4000, TimeUnit.MILLISECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun normalizeHost(rawHost: String): String {
        return rawHost.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')
            .ifBlank { "baseos.local" }
    }

    private fun buildUrl(
        host: String,
        path: String,
        pin: String,
        params: Map<String, String> = emptyMap()
    ): HttpUrl? {
        val cleanHost = normalizeHost(host)
        val base = "http://$cleanHost".toHttpUrlOrNull() ?: return null
        val builder = base.newBuilder()
        val segments = path.trimStart('/').split('/').filter { it.isNotEmpty() }
        for (seg in segments) builder.addPathSegment(seg)
        for ((k, v) in params) builder.addQueryParameter(k, v)
        if (pin.isNotBlank()) builder.addQueryParameter("pin", pin.trim())
        return builder.build()
    }

    /** Probes root `/` and returns round-trip latency in ms if reachable. */
    suspend fun pingRoot(host: String): ApiResult<Long> = withContext(Dispatchers.IO) {
        val url = buildUrl(host, "/", "") ?: return@withContext ApiResult.Error("Invalid host")
        val start = System.nanoTime()
        try {
            fastClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                val ms = (System.nanoTime() - start) / 1_000_000L
                if (resp.isSuccessful || resp.code == 403) {
                    ApiResult.Success(ms)
                } else {
                    ApiResult.Error("HTTP ${resp.code}", resp.code)
                }
            }
        } catch (e: IOException) {
            ApiResult.Error(e.message ?: "Unreachable")
        }
    }

    /** Fetches live 240x240 RGB565 frame from `/fb?since=<seq>`. */
    suspend fun fetchFrame(host: String, pin: String, sinceSeq: Long): ApiResult<FrameData> =
        withContext(Dispatchers.IO) {
            val url = buildUrl(host, "/fb", pin, mapOf("since" to sinceSeq.toString()))
                ?: return@withContext ApiResult.Error("Invalid host")
            val req = Request.Builder().url(url).header("Cache-Control", "no-store").get().build()
            try {
                fastClient.newCall(req).execute().use { resp ->
                    when (resp.code) {
                        204 -> ApiResult.NotModified
                        403 -> ApiResult.PinRequired
                        200 -> {
                            val bytes = resp.body?.bytes()
                                ?: return@withContext ApiResult.Error("Empty frame body")
                            val enc = resp.header("X-Encoding")
                            val seq = resp.header("X-Frame")?.toLongOrNull() ?: (sinceSeq + 1)
                            val pixels = Rle565Decoder.decode(bytes, enc)
                                ?: return@withContext ApiResult.Error("Corrupt frame ($enc, ${bytes.size}B)")
                            ApiResult.Success(FrameData(seq, pixels))
                        }
                        else -> ApiResult.Error("Frame HTTP ${resp.code}", resp.code)
                    }
                }
            } catch (e: IOException) {
                ApiResult.Error(e.message ?: "Connection lost")
            }
        }

    /** Sends virtual keypad event to `/key?bit=<0..23>[&hold=1]`. */
    suspend fun sendKey(host: String, pin: String, bit: Int, hold: Boolean = false): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val params = buildMap {
                put("bit", bit.toString())
                if (hold) put("hold", "1")
            }
            val url = buildUrl(host, "/key", pin, params)
                ?: return@withContext ApiResult.Error("Invalid host")
            try {
                fastClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                    when (resp.code) {
                        200 -> ApiResult.Success(Unit)
                        403 -> ApiResult.PinRequired
                        else -> ApiResult.Error(resp.body?.string().orEmpty().ifBlank { "HTTP ${resp.code}" }, resp.code)
                    }
                }
            } catch (e: IOException) {
                ApiResult.Error(e.message ?: "Unreachable")
            }
        }

    suspend fun getStatus(host: String, pin: String): ApiResult<DeviceStatus> =
        getJson(host, "/api/status", pin) { json.decodeFromString(it) }

    suspend fun syncTime(host: String, pin: String, req: SyncRequest): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/sync", pin, json.encodeToString(req)) { json.decodeFromString(it) }

    suspend fun sendNotification(host: String, pin: String, payload: NotifyPayload): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/notify", pin, json.encodeToString(payload)) { json.decodeFromString(it) }

    suspend fun pollReplies(host: String, pin: String): ApiResult<RepliesPollResponse> =
        getJson(host, "/api/replies/poll", pin) { json.decodeFromString(it) }

    suspend fun injectText(host: String, pin: String, text: String, submit: Boolean): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/text", pin, json.encodeToString(TextInjectRequest(text, submit))) {
            json.decodeFromString(it)
        }

    suspend fun findHandset(host: String, pin: String, action: String): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/find", pin, json.encodeToString(FindRequest(action))) {
            json.decodeFromString(it)
        }

    suspend fun setTorch(host: String, pin: String, on: Boolean): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/torch", pin, json.encodeToString(TorchRequest(on))) {
            json.decodeFromString(it)
        }

    suspend fun setSos(host: String, pin: String, active: Boolean): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/sos", pin, json.encodeToString(SosRequest(active))) {
            json.decodeFromString(it)
        }

    suspend fun getSpeedDial(host: String, pin: String): ApiResult<SpeedDialPayload> =
        getJson(host, "/api/speeddial", pin) { json.decodeFromString(it) }

    suspend fun saveSpeedDial(host: String, pin: String, slots: List<SpeedDialSlot>): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/speeddial", pin, json.encodeToString(SpeedDialPayload(slots))) {
            json.decodeFromString(it)
        }

    suspend fun softReboot(host: String, pin: String): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/reboot", pin, json.encodeToString(RebootRequest(true))) {
            json.decodeFromString(it)
        }

    // -----------------------------------------------------------------
    //  Wireless SD Card File Manager Endpoints (`/api/fs/*` + `/upload`)
    // -----------------------------------------------------------------

    suspend fun listFiles(host: String, pin: String, path: String): ApiResult<FsListResponse> =
        getJson(host, "/api/fs/list", pin, mapOf("path" to normalizeSdPath(path))) {
            json.decodeFromString(it)
        }

    suspend fun createFolder(host: String, pin: String, path: String): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/fs/mkdir", pin, json.encodeToString(FsPathRequest(normalizeSdPath(path)))) {
            json.decodeFromString(it)
        }

    suspend fun renameFile(host: String, pin: String, src: String, dst: String): ApiResult<SimpleOkResponse> =
        postJson(
            host, "/api/fs/rename", pin,
            json.encodeToString(FsMoveCopyRequest(normalizeSdPath(src), normalizeSdPath(dst)))
        ) { json.decodeFromString(it) }

    suspend fun copyFile(host: String, pin: String, src: String, dst: String): ApiResult<SimpleOkResponse> =
        postJson(
            host, "/api/fs/copy", pin,
            json.encodeToString(FsMoveCopyRequest(normalizeSdPath(src), normalizeSdPath(dst)))
        ) { json.decodeFromString(it) }

    suspend fun deleteFile(host: String, pin: String, path: String): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/fs/delete", pin, json.encodeToString(FsPathRequest(normalizeSdPath(path)))) {
            json.decodeFromString(it)
        }

    /**
     * Streams a file from SD card (`/api/fs/download?path=...`) to [outputStream] with progress updates.
     */
    suspend fun downloadFile(
        host: String,
        pin: String,
        path: String,
        outputStream: OutputStream,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): ApiResult<Long> = withContext(Dispatchers.IO) {
        val url = buildUrl(host, "/api/fs/download", pin, mapOf("path" to normalizeSdPath(path)))
            ?: return@withContext ApiResult.Error("Invalid host")
        try {
            transferClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                when (resp.code) {
                    403 -> ApiResult.PinRequired
                    404 -> ApiResult.EndpointUnsupported
                    200 -> {
                        val body = resp.body ?: return@withContext ApiResult.Error("Empty response")
                        val total = body.contentLength()
                        var written = 0L
                        body.byteStream().use { input ->
                            val buf = ByteArray(8192)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                outputStream.write(buf, 0, read)
                                written += read
                                onProgress(written, total)
                            }
                        }
                        outputStream.flush()
                        ApiResult.Success(written)
                    }
                    else -> ApiResult.Error("Download HTTP ${resp.code}", resp.code)
                }
            }
        } catch (e: IOException) {
            ApiResult.Error(e.message ?: "Download failed")
        }
    }

    /**
     * Streams a multipart file upload to `/api/fs/upload?path=<dir>`.
     * If firmware responds `404` and the file is `.bapp` or `.bin` destined for `/apps`,
     * falls back seamlessly to unmodified BaseOS v4.2 `POST /upload`.
     */
    suspend fun uploadFile(
        host: String,
        pin: String,
        targetDir: String,
        fileName: String,
        totalBytes: Long,
        openStream: () -> InputStream?,
        onProgress: (Float) -> Unit = {}
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        val normDir = normalizeSdPath(targetDir)
        val primary = executeUpload(
            host, "/api/fs/upload", pin, mapOf("path" to normDir), fileName, totalBytes, openStream, onProgress
        )
        if (primary is ApiResult.EndpointUnsupported) {
            val lower = fileName.lowercase()
            if (lower.endsWith(".bapp") || lower.endsWith(".bin")) {
                return@withContext executeUpload(
                    host, "/upload", pin, emptyMap(), fileName, totalBytes, openStream, onProgress
                )
            }
        }
        primary
    }

    suspend fun uploadChunkedVerified(
        host: String,
        pin: String,
        targetDir: String,
        fileName: String,
        bytes: ByteArray,
        expectedSha256: String? = null,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        val computedSha = com.baseos.companion.util.HashAndChunking.sha256Hex(bytes)
        if (!expectedSha256.isNullOrBlank() && !computedSha.equals(expectedSha256, ignoreCase = true)) {
            return@withContext ApiResult.Error("SHA-256 mismatch before transfer (expected ${expectedSha256.take(8)}…)")
        }
        val chunks = com.baseos.companion.util.HashAndChunking.splitIntoChunks(bytes)
        if (chunks.size <= 1) {
            onProgress(0.2f, "Uploading $fileName (SHA-256 ${computedSha.take(8)}…)")
            return@withContext uploadFile(
                host = host,
                pin = pin,
                targetDir = targetDir,
                fileName = fileName,
                totalBytes = bytes.size.toLong(),
                openStream = { bytes.inputStream() },
                onProgress = { p -> onProgress(p, "Uploading $fileName (${(p * 100).toInt()}%)") }
            )
        }

        val uploadId = computedSha.take(16)
        val normDir = normalizeSdPath(targetDir)
        for ((index, chunk) in chunks.withIndex()) {
            val url = buildUrl(
                host, "/api/fs/upload", pin,
                mapOf("path" to normDir, "offset" to (index * com.baseos.companion.util.HashAndChunking.DEFAULT_CHUNK_SIZE).toString())
            ) ?: return@withContext ApiResult.Error("Invalid host")

            val req = Request.Builder()
                .url(url)
                .header("X-Upload-Id", uploadId)
                .header("X-Chunk-Index", index.toString())
                .header("X-Chunk-Total", chunks.size.toString())
                .header("X-SHA256", computedSha)
                .header("X-File-Name", fileName)
                .post(chunk.toRequestBody(octetMediaType))
                .build()

            val result = try {
                transferClient.newCall(req).execute().use { resp ->
                    when (resp.code) {
                        200 -> ApiResult.Success(Unit)
                        403 -> ApiResult.PinRequired
                        404 -> ApiResult.EndpointUnsupported
                        else -> ApiResult.Error("Chunk ${index + 1}/${chunks.size} HTTP ${resp.code}", resp.code)
                    }
                }
            } catch (e: IOException) {
                ApiResult.Error(e.message ?: "Chunk ${index + 1} failed")
            }

            if (result is ApiResult.EndpointUnsupported) {
                // Gracefully fall back to single multipart upload on older firmware
                return@withContext uploadFile(
                    host = host,
                    pin = pin,
                    targetDir = targetDir,
                    fileName = fileName,
                    totalBytes = bytes.size.toLong(),
                    openStream = { bytes.inputStream() },
                    onProgress = { p -> onProgress(p, "Uploading $fileName (${(p * 100).toInt()}%)") }
                )
            }
            if (result !is ApiResult.Success) {
                @Suppress("UNCHECKED_CAST")
                return@withContext result as ApiResult<String>
            }
            val frac = (index + 1).toFloat() / chunks.size.toFloat()
            onProgress(frac, "Chunk ${index + 1}/${chunks.size} · SHA-256 ${computedSha.take(8)}…")
        }
        ApiResult.Success("Uploaded $fileName (SHA-256 verified: ${computedSha.take(10)}…)")
    }

    suspend fun saveAlarms(host: String, pin: String, alarms: List<AlarmItem>): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/alarms", pin, json.encodeToString(AlarmsPayload(alarms))) { json.decodeFromString(it) }

    suspend fun pushWifiProfile(host: String, pin: String, profile: WifiProfile): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/wifi", pin, json.encodeToString(profile)) { json.decodeFromString(it) }

    suspend fun setHardwareControls(host: String, pin: String, hw: HardwareControlsState): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/hardware", pin, json.encodeToString(hw)) { json.decodeFromString(it) }

    suspend fun sendAudioCommand(host: String, pin: String, audio: AudioWorkbenchState): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/audio", pin, json.encodeToString(audio)) { json.decodeFromString(it) }

    suspend fun sendLoRaPacket(host: String, pin: String, text: String): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/lora", pin, json.encodeToString(TextInjectRequest(text, true))) { json.decodeFromString(it) }

    suspend fun fetchSerialLogs(host: String, pin: String): ApiResult<String> =
        withContext(Dispatchers.IO) {
            val url = buildUrl(host, "/api/logs", pin) ?: return@withContext ApiResult.Error("Invalid host")
            try {
                fastClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                    when (resp.code) {
                        200 -> ApiResult.Success(resp.body?.string().orEmpty())
                        403 -> ApiResult.PinRequired
                        404 -> ApiResult.EndpointUnsupported
                        else -> ApiResult.Error("HTTP ${resp.code}", resp.code)
                    }
                }
            } catch (e: IOException) {
                ApiResult.Error(e.message ?: "Unreachable")
            }
        }

    suspend fun factoryResetNvs(host: String, pin: String): ApiResult<SimpleOkResponse> =
        postJson(host, "/api/factory-reset", pin, json.encodeToString(RebootRequest(true))) { json.decodeFromString(it) }

    suspend fun stageOtaBinary(
        host: String,
        pin: String,
        fileName: String,
        bytes: ByteArray,
        onProgress: (Float, String) -> Unit
    ): ApiResult<String> = uploadChunkedVerified(
        host = host,
        pin = pin,
        targetDir = "/apps",
        fileName = fileName,
        bytes = bytes,
        onProgress = onProgress
    )

    private fun executeUpload(
        host: String,
        endpoint: String,
        pin: String,
        params: Map<String, String>,
        fileName: String,
        totalBytes: Long,
        openStream: () -> InputStream?,
        onProgress: (Float) -> Unit
    ): ApiResult<String> {
        val url = buildUrl(host, endpoint, pin, params) ?: return ApiResult.Error("Invalid host")
        val streamingBody = object : RequestBody() {
            override fun contentType() = octetMediaType
            override fun contentLength() = if (totalBytes > 0) totalBytes else -1L
            override fun writeTo(sink: BufferedSink) {
                val stream = openStream() ?: throw IOException("Cannot read selected file")
                stream.use { input ->
                    val buf = ByteArray(8192)
                    var sent = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        sink.write(buf, 0, read)
                        sent += read
                        if (totalBytes > 0) onProgress((sent.toFloat() / totalBytes).coerceIn(0f, 1f))
                    }
                }
            }
        }
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("f", fileName, streamingBody)
            .build()
        val req = Request.Builder().url(url).post(multipart).build()
        return try {
            transferClient.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                when (resp.code) {
                    200 -> ApiResult.Success(text.ifBlank { "Uploaded $fileName" })
                    403 -> ApiResult.PinRequired
                    404 -> ApiResult.EndpointUnsupported
                    else -> ApiResult.Error(text.ifBlank { "Upload HTTP ${resp.code}" }, resp.code)
                }
            }
        } catch (e: IOException) {
            ApiResult.Error(e.message ?: "Upload failed")
        }
    }

    private suspend fun <T> getJson(
        host: String,
        path: String,
        pin: String,
        params: Map<String, String> = emptyMap(),
        parser: (String) -> T
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val url = buildUrl(host, path, pin, params) ?: return@withContext ApiResult.Error("Invalid host")
        try {
            fastClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                when (resp.code) {
                    200 -> {
                        val body = resp.body?.string().orEmpty()
                        try {
                            ApiResult.Success(parser(body))
                        } catch (e: Exception) {
                            ApiResult.Error("Invalid JSON: ${e.message}")
                        }
                    }
                    403 -> ApiResult.PinRequired
                    404 -> ApiResult.EndpointUnsupported
                    else -> ApiResult.Error("HTTP ${resp.code}", resp.code)
                }
            }
        } catch (e: IOException) {
            ApiResult.Error(e.message ?: "Unreachable")
        }
    }

    private suspend fun <T> postJson(
        host: String,
        path: String,
        pin: String,
        bodyJson: String,
        parser: (String) -> T
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val url = buildUrl(host, path, pin) ?: return@withContext ApiResult.Error("Invalid host")
        val req = Request.Builder().url(url).post(bodyJson.toRequestBody(jsonMediaType)).build()
        try {
            fastClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                when (resp.code) {
                    200 -> {
                        try {
                            if (body.isBlank()) {
                                @Suppress("UNCHECKED_CAST")
                                ApiResult.Success(SimpleOkResponse(true) as T)
                            } else {
                                ApiResult.Success(parser(body))
                            }
                        } catch (e: Exception) {
                            ApiResult.Error("Invalid JSON: ${e.message}")
                        }
                    }
                    403 -> ApiResult.PinRequired
                    404 -> ApiResult.EndpointUnsupported
                    else -> ApiResult.Error(body.ifBlank { "HTTP ${resp.code}" }, resp.code)
                }
            }
        } catch (e: IOException) {
            ApiResult.Error(e.message ?: "Unreachable")
        }
    }

    companion object {
        fun normalizeSdPath(raw: String): String {
            val cleaned = raw.trim().replace('\\', '/')
                .replace(Regex("/+"), "/")
                .let { if (it.startsWith("/")) it else "/$it" }
            return if (cleaned.length > 1) cleaned.trimEnd('/') else "/"
        }
    }
}
