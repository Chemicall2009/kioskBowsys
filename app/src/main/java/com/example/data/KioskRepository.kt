package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AlertSeverity
import com.example.model.CachedItem
import com.example.model.DeviceRole
import com.example.model.EmergencyAlert
import com.example.model.FpsLimitMode
import com.example.model.KioskSettings
import com.example.model.KioskSlide
import com.example.model.OrientationMode
import com.example.model.PairedSlaveDevice
import com.example.model.PresetType
import com.example.model.ResolutionMode
import com.example.model.ScaleMode
import com.example.model.SlideType
import com.example.model.SoundscapeType
import com.example.model.defaultSlides
import com.example.model.defaultTvSlides
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.kioskDataStore by preferencesDataStore(name = "kiosk_player_pro_prefs")

class KioskRepository(private val context: Context) {

    private val keySettings = stringPreferencesKey("kiosk_settings_json")
    private val keySlides = stringPreferencesKey("kiosk_slides_json")
    private val keyCacheIndex = stringPreferencesKey("kiosk_cache_index_json")
    private val keyAlert = stringPreferencesKey("kiosk_alert_json")
    private val keyTvSeeded = booleanPreferencesKey("tv_urls_seeded_v1")
    private val keyTvSlashMigrated = booleanPreferencesKey("tv_urls_trailing_slash_v2")
    private val keyPairedSlaves = stringPreferencesKey("kiosk_paired_slaves_json")

    suspend fun loadSettings(): KioskSettings {
        val prefs = context.kioskDataStore.data.first()
        val raw = prefs[keySettings]
        val loaded = if (raw == null) {
            KioskSettings()
        } else {
            runCatching { parseSettings(JSONObject(raw)) }.getOrDefault(KioskSettings())
        }
        val withIdentity = if (loaded.deviceId.isBlank() || loaded.pairToken.isBlank()) {
            val updated = loaded.copy(
                deviceId = loaded.deviceId.ifBlank { UUID.randomUUID().toString().take(8).uppercase() },
                pairToken = loaded.pairToken.ifBlank { UUID.randomUUID().toString().take(6).uppercase() }
            )
            saveSettings(updated)
            updated
        } else {
            loaded
        }
        return withIdentity
    }

    suspend fun saveSettings(settings: KioskSettings) {
        val json = serializeSettings(settings).toString()
        context.kioskDataStore.edit { it[keySettings] = json }
    }

    suspend fun loadSlides(): List<KioskSlide> {
        val prefs = context.kioskDataStore.data.first()
        val raw = prefs[keySlides]
        var slides = if (raw == null) {
            defaultSlides()
        } else {
            runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        add(parseSlide(arr.getJSONObject(i)))
                    }
                }.ifEmpty { defaultSlides() }
            }.getOrDefault(defaultSlides())
        }

        var changed = false
        val alreadySeeded = prefs[keyTvSeeded] ?: false
        if (!alreadySeeded) {
            val existingUrls = slides.map { it.url.trimEnd('/') }.toSet()
            val missingTvSlides = defaultTvSlides().filterNot { it.url.trimEnd('/') in existingUrls }
            if (missingTvSlides.isNotEmpty()) {
                slides = slides + missingTvSlides
                changed = true
            }
            context.kioskDataStore.edit { it[keyTvSeeded] = true }
        }

        val slashMigrated = prefs[keyTvSlashMigrated] ?: false
        if (!slashMigrated) {
            val tvDefaultsById = defaultTvSlides().associateBy { it.id }
            val updated = slides.map { slide ->
                val expected = tvDefaultsById[slide.id]
                if (expected != null && slide.url == expected.url.trimEnd('/')) {
                    changed = true
                    slide.copy(url = expected.url)
                } else {
                    slide
                }
            }
            slides = updated
            context.kioskDataStore.edit { it[keyTvSlashMigrated] = true }
        }

        if (changed) {
            saveSlides(slides)
        }
        return slides
    }

    suspend fun saveSlides(slides: List<KioskSlide>) {
        val arr = JSONArray()
        slides.forEach { arr.put(serializeSlide(it)) }
        context.kioskDataStore.edit { it[keySlides] = arr.toString() }
    }

    suspend fun loadCacheIndex(): List<CachedItem> {
        val prefs = context.kioskDataStore.data.first()
        val raw = prefs[keyCacheIndex] ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CachedItem(
                            url = obj.optString("url"),
                            title = obj.optString("title"),
                            sizeBytes = obj.optLong("sizeBytes"),
                            cachedAtEpochMs = obj.optLong("cachedAtEpochMs"),
                            mimeType = obj.optString("mimeType", "text/html")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveCacheIndex(items: List<CachedItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("url", item.url)
                    put("title", item.title)
                    put("sizeBytes", item.sizeBytes)
                    put("cachedAtEpochMs", item.cachedAtEpochMs)
                    put("mimeType", item.mimeType)
                }
            )
        }
        context.kioskDataStore.edit { it[keyCacheIndex] = arr.toString() }
    }

    suspend fun loadAlert(): EmergencyAlert {
        val prefs = context.kioskDataStore.data.first()
        val raw = prefs[keyAlert] ?: return EmergencyAlert()
        return runCatching {
            val obj = JSONObject(raw)
            EmergencyAlert(
                active = obj.optBoolean("active", false),
                message = obj.optString("message", ""),
                severity = AlertSeverity.entries.firstOrNull {
                    it.name == obj.optString("severity")
                } ?: AlertSeverity.INFO,
                marquee = obj.optBoolean("marquee", true)
            )
        }.getOrDefault(EmergencyAlert())
    }

    suspend fun saveAlert(alert: EmergencyAlert) {
        val json = JSONObject().apply {
            put("active", alert.active)
            put("message", alert.message)
            put("severity", alert.severity.name)
            put("marquee", alert.marquee)
        }.toString()
        context.kioskDataStore.edit { it[keyAlert] = json }
    }

    suspend fun loadPairedSlaves(): List<PairedSlaveDevice> {
        val prefs = context.kioskDataStore.data.first()
        val raw = prefs[keyPairedSlaves] ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        PairedSlaveDevice(
                            id = o.optString("id"),
                            name = o.optString("name", "Слейв"),
                            baseUrl = o.optString("baseUrl"),
                            token = o.optString("token", ""),
                            selectedForBroadcast = o.optBoolean("selectedForBroadcast", true),
                            addedAtMs = o.optLong("addedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun savePairedSlaves(slaves: List<PairedSlaveDevice>) {
        val arr = JSONArray()
        slaves.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("baseUrl", d.baseUrl)
                    put("token", d.token)
                    put("selectedForBroadcast", d.selectedForBroadcast)
                    put("addedAtMs", d.addedAtMs)
                }
            )
        }
        context.kioskDataStore.edit { it[keyPairedSlaves] = arr.toString() }
    }

    companion object {
        fun serializeSettings(s: KioskSettings): JSONObject = JSONObject().apply {
            put("autoStart", s.autoStart)
            put("autoStartDelaySec", s.autoStartDelaySec)
            put("gpuAcceleration", s.gpuAcceleration)
            put("fpsLimit", s.fpsLimit.name)
            put("memoryResetMinutes", s.memoryResetMinutes)
            put("orientation", s.orientation.name)
            put("resolution", s.resolution.name)
            put("pinEnabled", s.pinEnabled)
            put("pinCode", s.pinCode)
            put("masterVolume", s.masterVolume.toDouble())
            put("muted", s.muted)
            put("selectedBenchmarkLevel", s.selectedBenchmarkLevel)
            put("deviceRole", s.deviceRole.name)
            put("deviceId", s.deviceId)
            put("deviceName", s.deviceName)
            put("pairToken", s.pairToken)
        }

        fun parseSettings(obj: JSONObject): KioskSettings = KioskSettings(
            autoStart = obj.optBoolean("autoStart", true),
            autoStartDelaySec = obj.optInt("autoStartDelaySec", 3).coerceIn(1, 30),
            gpuAcceleration = obj.optBoolean("gpuAcceleration", true),
            fpsLimit = FpsLimitMode.entries.firstOrNull {
                it.name == obj.optString("fpsLimit")
            } ?: FpsLimitMode.FPS_60,
            memoryResetMinutes = obj.optInt("memoryResetMinutes", 45).coerceIn(5, 240),
            orientation = OrientationMode.entries.firstOrNull {
                it.name == obj.optString("orientation")
            } ?: OrientationMode.AUTO,
            resolution = ResolutionMode.entries.firstOrNull {
                it.name == obj.optString("resolution")
            } ?: ResolutionMode.FILL,
            pinEnabled = obj.optBoolean("pinEnabled", false),
            pinCode = obj.optString("pinCode", "0000").ifBlank { "0000" },
            masterVolume = obj.optDouble("masterVolume", 0.7).toFloat().coerceIn(0f, 1f),
            muted = obj.optBoolean("muted", false),
            selectedBenchmarkLevel = obj.optInt("selectedBenchmarkLevel", 3).coerceIn(1, 6),
            deviceRole = DeviceRole.entries.firstOrNull {
                it.name == obj.optString("deviceRole")
            } ?: DeviceRole.SLAVE,
            deviceId = obj.optString("deviceId", ""),
            deviceName = obj.optString("deviceName", "Киоск-Экран").ifBlank { "Киоск-Экран" },
            pairToken = obj.optString("pairToken", "")
        )

        fun serializeSlide(slide: KioskSlide): JSONObject = JSONObject().apply {
            put("id", slide.id)
            put("title", slide.title)
            put("type", slide.type.name)
            put("presetType", slide.presetType?.name ?: "")
            put("url", slide.url)
            put("htmlContent", slide.htmlContent)
            put("mediaUrl", slide.mediaUrl)
            put("durationSec", slide.durationSec)
            put("useProxy", slide.useProxy)
            put("scaleMode", slide.scaleMode.name)
            put("soundscape", slide.soundscape.name)
            put("cacheOffline", slide.cacheOffline)
            put("enabled", slide.enabled)
        }

        fun parseSlide(obj: JSONObject): KioskSlide = KioskSlide(
            id = obj.optString("id"),
            title = obj.optString("title", "Слайд"),
            type = SlideType.entries.firstOrNull { it.name == obj.optString("type") }
                ?: SlideType.PRESET,
            presetType = obj.optString("presetType").takeIf { it.isNotBlank() }?.let { name ->
                PresetType.entries.firstOrNull { it.name == name }
            },
            url = obj.optString("url", ""),
            htmlContent = obj.optString("htmlContent", ""),
            mediaUrl = obj.optString("mediaUrl", ""),
            durationSec = obj.optInt("durationSec", 30).coerceIn(5, 3600),
            useProxy = obj.optBoolean("useProxy", true),
            scaleMode = ScaleMode.entries.firstOrNull { it.name == obj.optString("scaleMode") }
                ?: ScaleMode.COVER,
            soundscape = SoundscapeType.entries.firstOrNull {
                it.name == obj.optString("soundscape")
            } ?: SoundscapeType.NONE,
            cacheOffline = obj.optBoolean("cacheOffline", true),
            enabled = obj.optBoolean("enabled", true)
        )
    }
}
