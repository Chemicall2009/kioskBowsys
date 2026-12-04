package com.example.network

import com.example.model.DiscoveredSlaveDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Dual-mechanism LAN discovery for Master <-> Slave pairing:
 * 1) UDP broadcast responder/beacon on port 33033.
 * 2) Fast parallel HTTP /24 subnet scan on port 3000 (works even when UDP broadcast is filtered).
 */
class LanDiscoveryService {

    companion object {
        const val UDP_PORT = 33033
        const val DISCOVER_PING = "KIOSK_PRO_DISCOVER_V1"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var responderJob: Job? = null
    private var responderSocket: DatagramSocket? = null

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(380, TimeUnit.MILLISECONDS)
        .readTimeout(550, TimeUnit.MILLISECONDS)
        .build()

    fun startResponder(getIdentityJson: () -> JSONObject) {
        if (responderJob?.isActive == true) return
        responderJob = scope.launch {
            val socket = runCatching {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(UDP_PORT))
                }
            }.getOrNull() ?: return@launch

            responderSocket = socket
            val buf = ByteArray(1024)

            while (isActive && !socket.isClosed) {
                val packet = DatagramPacket(buf, buf.size)
                val received = runCatching { socket.receive(packet) }.isSuccess
                if (!received) break

                val msg = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                if (msg == DISCOVER_PING) {
                    val payload = getIdentityJson().toString().toByteArray(Charsets.UTF_8)
                    val reply = DatagramPacket(payload, payload.size, packet.address, packet.port)
                    runCatching { socket.send(reply) }
                }
            }
        }
    }

    fun stopResponder() {
        responderJob?.cancel()
        responderJob = null
        runCatching { responderSocket?.close() }
        responderSocket = null
    }

    suspend fun discoverSlaves(selfBaseUrl: String, slavePort: Int = 3000): List<DiscoveredSlaveDevice> =
        withContext(Dispatchers.IO) {
            val found = ConcurrentHashMap<String, DiscoveredSlaveDevice>()
            val selfNormalized = selfBaseUrl.trimEnd('/')

            coroutineScope {
                val udpJob = async {
                    discoverViaUdp(found)
                }
                val httpJob = async {
                    discoverViaSubnetHttp(found, slavePort)
                }
                udpJob.await()
                httpJob.await()
            }

            found.values
                .filterNot { it.baseUrl.trimEnd('/').equals(selfNormalized, ignoreCase = true) }
                .sortedBy { it.name }
        }

    private fun discoverViaUdp(found: ConcurrentHashMap<String, DiscoveredSlaveDevice>) {
        val socket = runCatching {
            DatagramSocket().apply {
                broadcast = true
                soTimeout = 350
            }
        }.getOrNull() ?: return

        try {
            val pingBytes = DISCOVER_PING.toByteArray(Charsets.UTF_8)
            val targets = buildSet {
                add("255.255.255.255")
                getLocalIpv4Subnets().forEach { prefix -> add("$prefix.255") }
            }

            targets.forEach { ip ->
                runCatching {
                    val addr = InetAddress.getByName(ip)
                    socket.send(DatagramPacket(pingBytes, pingBytes.size, addr, UDP_PORT))
                }
            }

            val deadline = System.currentTimeMillis() + 1400L
            val recvBuf = ByteArray(4096)
            while (System.currentTimeMillis() < deadline) {
                val pkt = DatagramPacket(recvBuf, recvBuf.size)
                val ok = runCatching { socket.receive(pkt) }.isSuccess
                if (!ok) continue

                val text = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                parseDiscoveredJson(text)?.let { dev ->
                    found[dev.baseUrl.trimEnd('/')] = dev
                }
            }
        } finally {
            runCatching { socket.close() }
        }
    }

    private suspend fun discoverViaSubnetHttp(
        found: ConcurrentHashMap<String, DiscoveredSlaveDevice>,
        port: Int
    ) = coroutineScope {
        val prefixes = getLocalIpv4Subnets()
        if (prefixes.isEmpty()) return@coroutineScope

        val semaphore = Semaphore(48)
        val tasks = prefixes.flatMap { prefix ->
            (1..254).map { host ->
                async {
                    semaphore.withPermit {
                        val baseUrl = "http://$prefix.$host:$port"
                        val req = Request.Builder().url("$baseUrl/api/state").get().build()
                        runCatching {
                            probeClient.newCall(req).execute().use { resp ->
                                if (resp.isSuccessful) {
                                    val body = resp.body?.string().orEmpty()
                                    parseDiscoveredJson(body, fallbackUrl = baseUrl)?.let { dev ->
                                        found[dev.baseUrl.trimEnd('/')] = dev
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        tasks.awaitAll()
    }

    private fun parseDiscoveredJson(raw: String, fallbackUrl: String = ""): DiscoveredSlaveDevice? {
        return runCatching {
            val json = JSONObject(raw)
            val role = json.optString("deviceRole", "SLAVE")
            if (role != "SLAVE") return null

            val baseUrl = json.optString("baseUrl", fallbackUrl).trim().trimEnd('/')
            if (baseUrl.isBlank()) return null

            DiscoveredSlaveDevice(
                id = json.optString("deviceId").ifBlank { baseUrl.hashCode().toString() },
                name = json.optString("deviceName", "Киоск-Экран").ifBlank { baseUrl },
                baseUrl = baseUrl,
                token = json.optString("pairToken", ""),
                activeSlideTitle = json.optString("activeSlideTitle", "—"),
                currentFps = json.optInt("currentFps", 0)
            )
        }.getOrNull()
    }

    private fun getLocalIpv4Subnets(): List<String> {
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .filter { !it.isLoopbackAddress }
                .mapNotNull { addr ->
                    val parts = addr.hostAddress?.split(".") ?: return@mapNotNull null
                    if (parts.size == 4) "${parts[0]}.${parts[1]}.${parts[2]}" else null
                }
                .distinct()
        }.getOrDefault(emptyList())
    }

    fun release() {
        stopResponder()
        scope.cancel()
    }
}
