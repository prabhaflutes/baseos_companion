package com.baseos.companion.util

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.baseos.companion.BrandConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume

data class DiscoveredHandset(
    val host: String,
    val latencyMs: Long,
    val source: String
)

/**
 * 1-tap local Wi-Fi / phone hotspot handset discovery:
 *  1. Probes `baseos.local` directly & via Android NSD (`_http._tcp.`).
 *  2. Scans the active Wi-Fi / hotspot `/24` subnet on port 80 in parallel,
 *     verifying the handset HTTP signature (`/` containing OS name or `/api/status`).
 */
object HandsetDiscovery {

    suspend fun discover(
        context: Context,
        onProgress: (String) -> Unit = {}
    ): DiscoveredHandset? = withContext(Dispatchers.IO) {
        // Step 1: Fast direct probe for baseos.local
        onProgress("Checking local mDNS hostname…")
        probeCandidate("baseos.local", "mDNS")?.let { return@withContext it }

        // Step 2: Android NSD browse for _http._tcp. services advertising BaseOS / Vachika
        onProgress("Listening for mDNS service…")
        val nsdHost = withTimeoutOrNull(1800L) { discoverViaNsd(context) }
        if (nsdHost != null) {
            probeCandidate(nsdHost, "NSD/mDNS")?.let { return@withContext it }
        }

        // Step 3: Parallel /24 port-80 sweep on active Wi-Fi / hotspot interfaces
        val subnets = getLocalIpv4Subnets()
        if (subnets.isEmpty()) return@withContext null

        val found = AtomicReference<DiscoveredHandset?>(null)
        val sem = Semaphore(24)

        for ((prefix, selfOctet) in subnets) {
            onProgress("Scanning hotspot/Wi-Fi ($prefix.x)…")
            val candidates = (1..254).filter { it != selfOctet }.map { "$prefix.$it" }
            coroutineScope {
                candidates.map { ip ->
                    async {
                        if (found.get() != null) return@async null
                        sem.withPermit {
                            if (found.get() != null) return@withPermit null
                            if (!isPort80Open(ip, timeoutMs = 280)) return@withPermit null
                            val hit = probeCandidate(ip, "Wi-Fi scan")
                            if (hit != null) {
                                found.compareAndSet(null, hit)
                            }
                            hit
                        }
                    }
                }.awaitAll()
            }
            found.get()?.let { return@withContext it }
        }

        // Common ESP32 hotspot / gateway fallback IP
        onProgress("Checking common handset gateways…")
        for (gw in listOf("192.168.4.1", "192.168.43.1")) {
            probeCandidate(gw, "Hotspot")?.let { return@withContext it }
        }
        null
    }

    private fun isPort80Open(ip: String, timeoutMs: Int): Boolean {
        return runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, 80), timeoutMs)
                true
            }
        }.getOrDefault(false)
    }

    private fun probeCandidate(host: String, source: String): DiscoveredHandset? {
        val start = System.nanoTime()
        // First try lightweight /api/status signature
        val statusHit = httpGetSnippet("http://$host/api/status", 650)
        if (statusHit != null && (statusHit.code == 403 || statusHit.body.contains("sd_ready") || statusHit.body.contains("device_id"))) {
            val ms = (System.nanoTime() - start) / 1_000_000L
            return DiscoveredHandset(host, ms, source)
        }
        // Fallback: probe root `/` for BaseOS v4.2 mirror signature (works on unmodified firmware)
        val rootHit = httpGetSnippet("http://$host/", 650)
        if (rootHit != null && (
                rootHit.body.contains(BrandConfig.OS_NAME, ignoreCase = true) ||
                    rootHit.body.contains(BrandConfig.APP_NAME, ignoreCase = true) ||
                    rootHit.body.contains("/fb?since=", ignoreCase = true)
                )
        ) {
            val ms = (System.nanoTime() - start) / 1_000_000L
            return DiscoveredHandset(host, ms, source)
        }
        return null
    }

    private data class HttpSnippet(val code: Int, val body: String)

    private fun httpGetSnippet(urlStr: String, timeoutMs: Int): HttpSnippet? {
        var conn: HttpURLConnection? = null
        return runCatching {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
                useCaches = false
            }
            val code = conn!!.responseCode
            val stream = if (code in 200..299) conn!!.inputStream else conn!!.errorStream
            val body = if (stream != null) {
                BufferedReader(InputStreamReader(stream)).use { reader ->
                    val buf = CharArray(2048)
                    val n = reader.read(buf)
                    if (n > 0) String(buf, 0, n) else ""
                }
            } else ""
            HttpSnippet(code, body)
        }.getOrNull().also {
            runCatching { conn?.disconnect() }
        }
    }

    private suspend fun discoverViaNsd(context: Context): String? =
        suspendCancellableCoroutine { cont ->
            val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
            if (nsd == null) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }
            var resumed = false
            fun finish(host: String?) {
                if (!resumed && cont.isActive) {
                    resumed = true
                    cont.resume(host)
                }
            }

            val discoveryListener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(serviceType: String?) = Unit
                override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) = finish(null)
                override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
                override fun onDiscoveryStopped(serviceType: String?) = Unit
                override fun onServiceLost(serviceInfo: NsdServiceInfo?) = Unit

                override fun onServiceFound(serviceInfo: NsdServiceInfo?) {
                    val name = serviceInfo?.serviceName.orEmpty()
                    val matches = name.contains(BrandConfig.OS_NAME, ignoreCase = true) ||
                        name.contains(BrandConfig.APP_NAME, ignoreCase = true) ||
                        name.contains("handset", ignoreCase = true)
                    if (!matches) return

                    @Suppress("DEPRECATION")
                    nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) = Unit
                        override fun onServiceResolved(info: NsdServiceInfo?) {
                            @Suppress("DEPRECATION")
                            val ip = info?.host?.hostAddress
                            if (!ip.isNullOrBlank()) finish(ip)
                        }
                    })
                }
            }

            runCatching {
                nsd.discoverServices("_http._tcp.", NsdManager.PROTOCOL_DNS_SD, discoveryListener)
            }.onFailure { finish(null) }

            cont.invokeOnCancellation {
                runCatching { nsd.stopServiceDiscovery(discoveryListener) }
            }
        }

    private fun getLocalIpv4Subnets(): List<Pair<String, Int>> {
        val out = mutableListOf<Pair<String, Int>>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            for (nif in interfaces) {
                if (!nif.isUp || nif.isLoopback) continue
                val name = nif.name.lowercase()
                // Prioritize Wi-Fi, tethering/hotspot, and USB/LAN interfaces
                val isLan = name.startsWith("wlan") || name.startsWith("ap") ||
                    name.startsWith("swlan") || name.startsWith("rndis") || name.startsWith("eth")
                if (!isLan) continue
                for (addr in nif.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val parts = addr.hostAddress?.split('.') ?: continue
                        if (parts.size == 4) {
                            val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"
                            val last = parts[3].toIntOrNull() ?: -1
                            val pair = prefix to last
                            if (pair !in out) out.add(pair)
                        }
                    }
                }
            }
        }
        return out
    }
}
