package com.example.server

import com.example.data.OfflineCacheManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Lightweight embedded HTTP/1.1 + Server-Sent Events (SSE) + Web Proxy server.
 * Listens on port 3000 (or next available port) so remote phones/browsers can open ?mode=remote.
 */
class KioskLocalServer(
    private val cacheManager: OfflineCacheManager,
    private val getStateJson: () -> JSONObject,
    private val onCommand: suspend (JSONObject) -> JSONObject
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private val sseClients = CopyOnWriteArrayList<OutputStream>()

    @Volatile
    var boundPort: Int = 3000
        private set

    fun start() {
        if (serverSocket != null) return
        scope.launch {
            val socket = runCatching { ServerSocket(3000) }.getOrElse {
                runCatching { ServerSocket(0) }.getOrNull()
            } ?: return@launch

            serverSocket = socket
            boundPort = socket.localPort

            // SSE heartbeat loop
            launch {
                while (isActive) {
                    delay(5000)
                    broadcastEvent(getStateJson())
                }
            }

            while (isActive && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                launch { handleClient(client) }
            }
        }
    }

    fun broadcastState() {
        val state = getStateJson()
        scope.launch { broadcastEvent(state) }
    }

    private fun broadcastEvent(payload: JSONObject) {
        if (sseClients.isEmpty()) return
        val frame = "data: ${payload}\n\n".toByteArray(Charsets.UTF_8)
        val dead = mutableListOf<OutputStream>()
        for (out in sseClients) {
            try {
                out.write(frame)
                out.flush()
            } catch (_: Throwable) {
                dead.add(out)
            }
        }
        sseClients.removeAll(dead.toSet())
    }

    private suspend fun handleClient(socket: Socket) {
        var keepOpen = false
        try {
            socket.soTimeout = 15000
            val input = BufferedInputStream(socket.getInputStream())
            val output = socket.getOutputStream()

            val headerBytes = ByteArrayOutputStream()
            var prev = 0
            var cur: Int
            var endOfHeaders = false
            while (!endOfHeaders) {
                cur = input.read()
                if (cur == -1) break
                headerBytes.write(cur)
                val arr = headerBytes.toByteArray()
                val n = arr.size
                if (n >= 4 && arr[n - 4] == '\r'.code.toByte() && arr[n - 3] == '\n'.code.toByte() &&
                    arr[n - 2] == '\r'.code.toByte() && arr[n - 1] == '\n'.code.toByte()
                ) {
                    endOfHeaders = true
                }
                if (n > 32768) break
                prev = cur
            }

            val rawHeaders = headerBytes.toString(Charsets.UTF_8.name())
            val lines = rawHeaders.split("\r\n")
            val requestLine = lines.firstOrNull().orEmpty()
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val fullTarget = parts[1]
            val path = fullTarget.substringBefore("?")
            val query = fullTarget.substringAfter("?", "")

            var contentLength = 0
            for (line in lines.drop(1)) {
                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                }
            }

            val bodyString = if (contentLength > 0) {
                val buf = ByteArray(contentLength.coerceAtMost(1_048_576))
                var readTotal = 0
                while (readTotal < buf.size) {
                    val r = input.read(buf, readTotal, buf.size - readTotal)
                    if (r <= 0) break
                    readTotal += r
                }
                String(buf, 0, readTotal, Charsets.UTF_8)
            } else {
                ""
            }

            when {
                method == "OPTIONS" -> {
                    writeHttp(output, 204, "text/plain", ByteArray(0))
                }
                method == "GET" && path == "/api/events" -> {
                    keepOpen = true
                    socket.soTimeout = 0
                    val headers = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: text/event-stream; charset=utf-8\r\n")
                        append("Cache-Control: no-cache\r\n")
                        append("Connection: keep-alive\r\n")
                        append("Access-Control-Allow-Origin: *\r\n\r\n")
                    }
                    output.write(headers.toByteArray(Charsets.UTF_8))
                    val initial = "data: ${getStateJson()}\n\n"
                    output.write(initial.toByteArray(Charsets.UTF_8))
                    output.flush()
                    sseClients.add(output)
                }
                method == "GET" && path == "/api/state" -> {
                    writeHttp(
                        output,
                        200,
                        "application/json; charset=utf-8",
                        getStateJson().toString().toByteArray(Charsets.UTF_8)
                    )
                }
                method == "POST" && path == "/api/command" -> {
                    val cmdJson = runCatching { JSONObject(bodyString) }.getOrElse { JSONObject() }
                    val updatedState = onCommand(cmdJson)
                    writeHttp(
                        output,
                        200,
                        "application/json; charset=utf-8",
                        updatedState.toString().toByteArray(Charsets.UTF_8)
                    )
                }
                method == "GET" && path == "/api/proxy" -> {
                    val targetUrl = extractQueryParam(query, "url")
                    if (targetUrl.isBlank()) {
                        writeHttp(output, 400, "text/plain; charset=utf-8", "Missing url".toByteArray())
                    } else {
                        val proxied = cacheManager.fetchForProxy(targetUrl)
                        proxied.fold(
                            onSuccess = { resp ->
                                writeHttp(output, 200, resp.contentType, resp.htmlOrBytes)
                            },
                            onFailure = { err ->
                                val cached = cacheManager.getCachedHtml(targetUrl)
                                if (cached != null) {
                                    writeHttp(
                                        output,
                                        200,
                                        "text/html; charset=utf-8",
                                        cached.toByteArray(Charsets.UTF_8)
                                    )
                                } else {
                                    writeHttp(
                                        output,
                                        502,
                                        "text/plain; charset=utf-8",
                                        "Proxy error: ${err.message}".toByteArray()
                                    )
                                }
                            }
                        )
                    }
                }
                method == "GET" && path == "/manifest.webmanifest" -> {
                    writeHttp(
                        output,
                        200,
                        "application/manifest+json; charset=utf-8",
                        RemoteControlHtml.MANIFEST_JSON.toByteArray(Charsets.UTF_8)
                    )
                }
                method == "GET" && path == "/sw.js" -> {
                    writeHttp(
                        output,
                        200,
                        "application/javascript; charset=utf-8",
                        RemoteControlHtml.SERVICE_WORKER_JS.toByteArray(Charsets.UTF_8)
                    )
                }
                method == "GET" -> {
                    writeHttp(
                        output,
                        200,
                        "text/html; charset=utf-8",
                        RemoteControlHtml.buildHtml().toByteArray(Charsets.UTF_8)
                    )
                }
                else -> {
                    writeHttp(output, 404, "text/plain; charset=utf-8", "Not found".toByteArray())
                }
            }
        } catch (_: Throwable) {
        } finally {
            if (!keepOpen) {
                runCatching { socket.close() }
            }
        }
    }

    private fun writeHttp(output: OutputStream, code: Int, contentType: String, body: ByteArray) {
        val statusText = when (code) {
            200 -> "OK"
            204 -> "No Content"
            400 -> "Bad Request"
            404 -> "Not Found"
            else -> "Error"
        }
        val header = buildString {
            append("HTTP/1.1 $code $statusText\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Headers: Content-Type\r\n")
            append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.UTF_8))
        if (body.isNotEmpty()) output.write(body)
        output.flush()
    }

    private fun extractQueryParam(query: String, key: String): String {
        for (pair in query.split("&")) {
            val k = pair.substringBefore("=")
            if (k == key) {
                return runCatching {
                    URLDecoder.decode(pair.substringAfter("=", ""), "UTF-8")
                }.getOrDefault("")
            }
        }
        return ""
    }

    fun getBaseUrl(): String {
        val ip = findLanIpAddress() ?: "127.0.0.1"
        return "http://$ip:$boundPort"
    }

    fun getRemoteControlUrl(): String {
        return "${getBaseUrl()}/?mode=remote"
    }

    private fun findLanIpAddress(): String? {
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()
                ?.flatMap { it.inetAddresses.toList() }
                ?.firstOrNull { addr ->
                    !addr.isLoopbackAddress && addr is Inet4Address
                }
                ?.hostAddress
        }.getOrNull()
    }

    fun stop() {
        sseClients.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        scope.cancel()
    }
}
