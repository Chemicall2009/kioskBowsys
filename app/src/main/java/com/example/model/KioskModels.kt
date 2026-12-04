package com.example.model

import java.util.UUID

enum class SlideType(val labelRu: String) {
    PRESET("Пресет"),
    URL("Веб-страница"),
    HTML5("HTML5-виджет"),
    MEDIA("Видео / Медиа")
}

enum class PresetType(val titleRu: String, val subtitleRu: String) {
    COSMIC_PARTICLES(
        "Космическая матрица частиц",
        "Плавный орбитальный дрейф частиц с мягкой палитрой и деликатными шлейфами"
    ),
    SIGNAGE_HUD(
        "Digital Signage HUD",
        "Информационная панель с крупными часами, метриками и спокойной бегущей строкой"
    ),
    TRANSIT_BOARD(
        "Табло транспорта",
        "Экран расписания рейсов со статусами отправления и выхода на посадку"
    ),
    HARDWARE_STRESS(
        "Стресс-тест нагрузки оборудования",
        "Canvas-симуляция физических частиц с графиком стабильности FPS в реальном времени"
    )
}

enum class SoundscapeType(val labelRu: String) {
    NONE("Без звука"),
    AMBIENT_HUM("Эмбиент-гул"),
    CYBER_PULSE("Кибер-пульс"),
    DEEP_SPACE("Глубокий космос")
}

enum class ScaleMode(val labelRu: String) {
    COVER("Заполнение (cover)"),
    CONTAIN("Вписать (contain)"),
    FILL("Растянуть (fill)")
}

enum class OrientationMode(val labelRu: String) {
    AUTO("Авто"),
    LANDSCAPE("Альбомная"),
    PORTRAIT("Портретная")
}

enum class ResolutionMode(val labelRu: String) {
    FILL("Весь экран"),
    HD_1080P("1080p (1920×1080)"),
    UHD_4K("4K (3840×2160)")
}

enum class FpsLimitMode(val labelRu: String, val targetFps: Int) {
    FPS_60("60 FPS", 60),
    FPS_30("30 FPS", 30),
    UNLIMITED("Без ограничений", 120)
}

enum class AlertSeverity(val labelRu: String) {
    INFO("Инфо"),
    WARNING("Внимание"),
    CRITICAL("Тревога")
}

enum class StressProfile(val labelRu: String, val nodeCount: Int) {
    NORMAL("Обычный", 200),
    HIGH("Высокий", 800),
    EXTREME("Экстремальный", 1600)
}

enum class DeviceRole(val labelRu: String, val subtitleRu: String) {
    SLAVE("Слейв (Экран)", "Показывает контент и даёт QR-код для подключения Мастера"),
    MASTER("Мастер (Управление)", "Подключает несколько устройств по QR-коду и управляет ими")
}

data class PairedSlaveDevice(
    val id: String,
    val name: String,
    val baseUrl: String,
    val token: String = "",
    val selectedForBroadcast: Boolean = true,
    val addedAtMs: Long = System.currentTimeMillis()
)

data class DiscoveredSlaveDevice(
    val id: String,
    val name: String,
    val baseUrl: String,
    val token: String = "",
    val activeSlideTitle: String = "—",
    val currentFps: Int = 0
)

data class RemoteBenchmarkReport(
    val isRunning: Boolean = false,
    val isAutoSequence: Boolean = false,
    val activeLevel: Int = 3,
    val autoProgressStage: Int = 0,
    val liveFps: Int = 60,
    val recordedFpsByLevel: Map<Int, Int> = emptyMap(),
    val recommendedCeilingLevel: Int? = null,
    val completedAtMs: Long = 0L
)

data class SlaveLiveStatus(
    val deviceId: String,
    val online: Boolean = false,
    val lastSeenMs: Long = 0L,
    val activeSlideTitle: String = "—",
    val currentFps: Int = 0,
    val cacheCount: Int = 0,
    val appMode: String = "KIOSK",
    val muted: Boolean = false,
    val masterVolume: Float = 0.7f,
    val alertActive: Boolean = false,
    val slides: List<KioskSlide> = emptyList(),
    val activeIndex: Int = 0,
    val settings: KioskSettings = KioskSettings(),
    val benchmarkReport: RemoteBenchmarkReport = RemoteBenchmarkReport(),
    val errorMessage: String? = null
)

data class KioskSlide(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: SlideType,
    val presetType: PresetType? = null,
    val url: String = "",
    val htmlContent: String = "",
    val mediaUrl: String = "",
    val durationSec: Int = 30,
    val useProxy: Boolean = true,
    val scaleMode: ScaleMode = ScaleMode.COVER,
    val soundscape: SoundscapeType = SoundscapeType.NONE,
    val cacheOffline: Boolean = true,
    val enabled: Boolean = true
)

data class EmergencyAlert(
    val active: Boolean = false,
    val message: String = "",
    val severity: AlertSeverity = AlertSeverity.INFO,
    val marquee: Boolean = true
)

data class KioskSettings(
    val autoStart: Boolean = true,
    val autoStartDelaySec: Int = 3,
    val gpuAcceleration: Boolean = true,
    val fpsLimit: FpsLimitMode = FpsLimitMode.FPS_60,
    val memoryResetMinutes: Int = 45,
    val orientation: OrientationMode = OrientationMode.AUTO,
    val resolution: ResolutionMode = ResolutionMode.FILL,
    val pinEnabled: Boolean = false,
    val pinCode: String = "0000",
    val masterVolume: Float = 0.7f,
    val muted: Boolean = false,
    val selectedBenchmarkLevel: Int = 3,
    val deviceRole: DeviceRole = DeviceRole.SLAVE,
    val deviceId: String = "",
    val deviceName: String = "Киоск-Экран",
    val pairToken: String = ""
)

data class CachedItem(
    val url: String,
    val title: String,
    val sizeBytes: Long,
    val cachedAtEpochMs: Long,
    val mimeType: String = "text/html"
)

data class QuickTemplate(
    val title: String,
    val url: String,
    val description: String,
    val useProxy: Boolean = true
)

val DefaultQuickTemplates = listOf(
    QuickTemplate(
        title = "Википедия (Заглавная)",
        url = "https://ru.wikipedia.org/wiki/Заглавная_страница",
        description = "Информационная страница с поддержкой прокси",
        useProxy = true
    ),
    QuickTemplate(
        title = "OpenStreetMap Москва",
        url = "https://www.openstreetmap.org/#map=12/55.7558/37.6173",
        description = "Интерактивная карта города",
        useProxy = true
    ),
    QuickTemplate(
        title = "Демо HTML5-табло погоды",
        url = "internal://weather_demo",
        description = "Локальный адаптивный HTML5-виджет",
        useProxy = false
    )
)

fun defaultTvSlides(): List<KioskSlide> = listOf(
    KioskSlide(
        id = "tv-20-1",
        title = "ТВ 192.168.2.20 • Экран 1",
        type = SlideType.URL,
        url = "http://192.168.2.20:3000/tv/1/",
        durationSec = 45,
        useProxy = true,
        cacheOffline = true
    ),
    KioskSlide(
        id = "tv-20-2",
        title = "ТВ 192.168.2.20 • Экран 2",
        type = SlideType.URL,
        url = "http://192.168.2.20:3000/tv/2/",
        durationSec = 45,
        useProxy = true,
        cacheOffline = true
    ),
    KioskSlide(
        id = "tv-20-3",
        title = "ТВ 192.168.2.20 • Экран 3",
        type = SlideType.URL,
        url = "http://192.168.2.20:3000/tv/3/",
        durationSec = 45,
        useProxy = true,
        cacheOffline = true
    ),
    KioskSlide(
        id = "tv-20-4",
        title = "ТВ 192.168.2.20 • Экран 4",
        type = SlideType.URL,
        url = "http://192.168.2.20:3000/tv/4/",
        durationSec = 45,
        useProxy = true,
        cacheOffline = true
    ),
    KioskSlide(
        id = "tv-99-1",
        title = "ТВ 192.168.2.99 • Экран 1",
        type = SlideType.URL,
        url = "http://192.168.2.99:3000/tv/1/",
        durationSec = 45,
        useProxy = true,
        cacheOffline = true
    ),
    KioskSlide(
        id = "tv-99-2",
        title = "ТВ 192.168.2.99 • Экран 2",
        type = SlideType.URL,
        url = "http://192.168.2.99:3000/tv/2/",
        durationSec = 45,
        useProxy = true,
        cacheOffline = true
    ),
    KioskSlide(
        id = "tv-99-3",
        title = "ТВ 192.168.2.99 • Экран 3",
        type = SlideType.URL,
        url = "http://192.168.2.99:3000/tv/3/",
        durationSec = 45,
        useProxy = true,
        cacheOffline = true
    ),
    KioskSlide(
        id = "tv-99-4",
        title = "ТВ 192.168.2.99 • Экран 4",
        type = SlideType.URL,
        url = "http://192.168.2.99:3000/tv/4/",
        durationSec = 45,
        useProxy = true,
        cacheOffline = true
    )
)

fun defaultSlides(): List<KioskSlide> = defaultTvSlides() + listOf(
    KioskSlide(
        id = "preset-cosmic",
        title = PresetType.COSMIC_PARTICLES.titleRu,
        type = SlideType.PRESET,
        presetType = PresetType.COSMIC_PARTICLES,
        durationSec = 45,
        soundscape = SoundscapeType.DEEP_SPACE,
        cacheOffline = true
    ),
    KioskSlide(
        id = "preset-hud",
        title = PresetType.SIGNAGE_HUD.titleRu,
        type = SlideType.PRESET,
        presetType = PresetType.SIGNAGE_HUD,
        durationSec = 35,
        soundscape = SoundscapeType.AMBIENT_HUM,
        cacheOffline = true
    ),
    KioskSlide(
        id = "preset-transit",
        title = PresetType.TRANSIT_BOARD.titleRu,
        type = SlideType.PRESET,
        presetType = PresetType.TRANSIT_BOARD,
        durationSec = 35,
        soundscape = SoundscapeType.NONE,
        cacheOffline = true
    ),
    KioskSlide(
        id = "preset-stress",
        title = PresetType.HARDWARE_STRESS.titleRu,
        type = SlideType.PRESET,
        presetType = PresetType.HARDWARE_STRESS,
        durationSec = 40,
        soundscape = SoundscapeType.CYBER_PULSE,
        cacheOffline = true
    )
)

const val DEFAULT_HTML5_WIDGET_TEMPLATE = """<!DOCTYPE html>
<html lang="ru">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<style>
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%;
    background: radial-gradient(circle at 20% 20%, #0f2942, #070b14 70%);
    color: #f1f5f9; font-family: system-ui, -apple-system, sans-serif;
    display: flex; align-items: center; justify-content: center;
  }
  .card {
    padding: 36px 48px; border-radius: 24px;
    background: rgba(14, 21, 37, 0.8);
    border: 1px solid rgba(34, 211, 238, 0.35);
    box-shadow: 0 24px 60px rgba(0,0,0,0.45);
    text-align: center;
  }
  h1 { margin: 0 0 10px; font-size: 2.2rem; color: #22d3ee; }
  p { margin: 0; font-size: 1.1rem; color: #94a3b8; }
</style>
</head>
<body>
  <div class="card">
    <h1>Информационный виджет HTML5</h1>
    <p>Аппаратный композитинг и офлайн-рендеринг активны</p>
  </div>
</body>
</html>"""
