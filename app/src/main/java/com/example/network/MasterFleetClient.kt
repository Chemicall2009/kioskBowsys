package com.example.network

import com.example.data.KioskRepository
import com.example.model.PairedSlaveDevice
import com.example.model.SlaveLiveStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class MasterFleetClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchSlaveStatus(device: PairedSlaveDevice): SlaveLiveStatus =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "${device.baseUrl.trimEnd('/')}/api/state"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code}")
                    }
                    val body = resp.body?.string().orEmpty()
                    parseStatus(device.id, JSONObject(body))
                }
            }.getOrElse { err ->
                SlaveLiveStatus(
                    deviceId = device.id,
                    online = false,
                    errorMessage = err.message ?: "Нет связи"
                )
            }
        }

    suspend fun fetchAllStatuses(devices: List<PairedSlaveDevice>): Map<String, SlaveLiveStatus> =
        coroutineScope {
            devices.map { dev ->
                async { dev.id to fetchSlaveStatus(dev) }
            }.awaitAll().toMap()
        }

    suspend fun sendCommand(device: PairedSlaveDevice, command: JSONObject): Result<SlaveLiveStatus> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "${device.baseUrl.trimEnd('/')}/api/command"
                val payload = JSONObject(command.toString()).apply {
                    if (device.token.isNotBlank()) put("token", device.token)
                }
                val req = Request.Builder()
                    .url(url)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code}")
                    }
                    val body = resp.body?.string().orEmpty()
                    parseStatus(device.id, JSONObject(body))
                }
            }
        }

    suspend fun broadcastCommand(
        devices: List<PairedSlaveDevice>,
        command: JSONObject
    ): Map<String, Result<SlaveLiveStatus>> = coroutineScope {
        devices.map { dev ->
            async { dev.id to sendCommand(dev, command) }
        }.awaitAll().toMap()
    }

    private fun parseStatus(deviceId: String, json: JSONObject): SlaveLiveStatus {
        val settingsObj = json.optJSONObject("settings")
        val parsedSettings = settingsObj?.let { KioskRepository.parseSettings(it) }
            ?: com.example.model.KioskSettings()
        val alertObj = json.optJSONObject("alert")
        val slidesArr = json.optJSONArray("slides")
        val slides = buildList {
            if (slidesArr != null) {
                for (i in 0 until slidesArr.length()) {
                    add(KioskRepository.parseSlide(slidesArr.getJSONObject(i)))
                }
            }
        }
        val benchObj = json.optJSONObject("benchmark")
        val benchmarkReport = if (benchObj != null) {
            val recObj = benchObj.optJSONObject("recordedFpsByLevel")
            val recordedMap = buildMap<Int, Int> {
                if (recObj != null) {
                    val keys = recObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val lvl = k.toIntOrNull()
                        if (lvl != null) put(lvl, recObj.optInt(k, 0))
                    }
                }
            }
            val ceilingRaw = if (benchObj.isNull("recommendedCeilingLevel")) {
                null
            } else {
                benchObj.optInt("recommendedCeilingLevel", 0).takeIf { it in 1..6 }
            }
            com.example.model.RemoteBenchmarkReport(
                isRunning = benchObj.optBoolean("isRunning", false),
                isAutoSequence = benchObj.optBoolean("isAutoSequence", false),
                activeLevel = benchObj.optInt("activeLevel", 3).coerceIn(1, 6),
                autoProgressStage = benchObj.optInt("autoProgressStage", 0),
                liveFps = benchObj.optInt("liveFps", json.optInt("currentFps", 60)),
                recordedFpsByLevel = recordedMap,
                recommendedCeilingLevel = ceilingRaw,
                completedAtMs = benchObj.optLong("completedAtMs", 0L)
            )
        } else {
            com.example.model.RemoteBenchmarkReport()
        }

        return SlaveLiveStatus(
            deviceId = deviceId,
            online = true,
            lastSeenMs = System.currentTimeMillis(),
            activeSlideTitle = json.optString("activeSlideTitle", "—"),
            currentFps = json.optInt("currentFps", 0),
            cacheCount = json.optInt("cacheCount", 0),
            appMode = json.optString("appMode", "KIOSK"),
            muted = parsedSettings.muted,
            masterVolume = parsedSettings.masterVolume,
            alertActive = alertObj?.optBoolean("active", false) ?: false,
            slides = slides,
            activeIndex = json.optInt("activeIndex", 0),
            settings = parsedSettings,
            benchmarkReport = benchmarkReport,
            errorMessage = null
        )
    }
}
