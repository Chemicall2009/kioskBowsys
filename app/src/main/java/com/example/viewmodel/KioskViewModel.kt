package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.view.Choreographer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.data.KioskRepository
import com.example.data.OfflineCacheManager
import com.example.model.AlertSeverity
import com.example.model.BenchmarkProfiles
import com.example.model.CachedItem
import com.example.model.DeviceRole
import com.example.model.DiscoveredSlaveDevice
import com.example.model.EmergencyAlert
import com.example.model.FpsLimitMode
import com.example.model.KioskSettings
import com.example.model.KioskSlide
import com.example.model.OrientationMode
import com.example.model.PairedSlaveDevice
import com.example.model.ResolutionMode
import com.example.model.ScaleMode
import com.example.model.SlaveLiveStatus
import com.example.model.SlideType
import com.example.model.SoundscapeType
import com.example.model.StressProfile
import com.example.model.defaultSlides
import com.example.network.LanDiscoveryService
import com.example.network.MasterFleetClient
import com.example.qr.QrUtils
import com.example.server.KioskLocalServer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class AppMode {
    AUTOSTART,
    SLAVE_QR,
    SLAVE_BENCHMARK,
    KIOSK,
    CONTROL_PANEL
}

enum class MenuGateType {
    NONE,
    CONFIRM,
    PIN
}

data class BenchmarkRunState(
    val activeLevel: Int = 3,
    val isRunning: Boolean = false,
    val isAutoSequence: Boolean = false,
    val autoProgressStage: Int = 0,
    val stageSecondsRemaining: Float = 0f,
    val recordedFpsByLevel: Map<Int, Int> = emptyMap(),
    val recommendedCeilingLevel: Int? = null,
    val liveFps: Int = 60,
    val completedAtMs: Long = 0L
)

data class KioskUiState(
    val initialized: Boolean = false,
    val appMode: AppMode = AppMode.AUTOSTART,
    val menuGate: MenuGateType = MenuGateType.NONE,
    val gateTimeoutSec: Int = 0,
    val pinError: String? = null,
    val autoStartRemainingSec: Int = 3,
    val settings: KioskSettings = KioskSettings(),
    val slides: List<KioskSlide> = defaultSlides(),
    val activeIndex: Int = 0,
    val transientSlide: KioskSlide? = null,
    val reloadNonce: Int = 0,
    val currentFps: Int = 60,
    val isOnline: Boolean = true,
    val cacheItems: List<CachedItem> = emptyList(),
    val isPrecaching: Boolean = false,
    val precacheProgress: String = "",
    val alert: EmergencyAlert = EmergencyAlert(),
    val stressProfile: StressProfile = StressProfile.NORMAL,
    val localServerPort: Int = 3000,
    val baseUrl: String = "http://127.0.0.1:3000",
    val remoteUrl: String = "http://127.0.0.1:3000/?mode=remote",
    val fullscreenRequestedNonce: Int = 0,
    val statusBannerMessage: String? = null,
    val benchmark: BenchmarkRunState = BenchmarkRunState(),
    val pairedSlaves: List<PairedSlaveDevice> = emptyList(),
    val slaveStatuses: Map<String, SlaveLiveStatus> = emptyMap(),
    val connectedMasters: List<String> = emptyList(),
    val discoveredSlaves: List<DiscoveredSlaveDevice> = emptyList(),
    val isDiscoveringSlaves: Boolean = false
) {
    val activeSlide: KioskSlide
        get() = transientSlide ?: slides.getOrElse(activeIndex) { slides.first() }
}

class KioskViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = KioskRepository(application)
    val cacheManager = OfflineCacheManager(application)
    val soundEngine = SoundEngine()
    private val fleetClient = MasterFleetClient()
    private val lanDiscovery = LanDiscoveryService()

    private val _uiState = MutableStateFlow(KioskUiState())
    val uiState: StateFlow<KioskUiState> = _uiState.asStateFlow()

    private var autoStartJob: Job? = null
    private var gateTimeoutJob: Job? = null
    private var playlistTimerJob: Job? = null
    private var memoryResetJob: Job? = null
    private var autoBenchmarkJob: Job? = null
    private var slavePollingJob: Job? = null
    private var preBenchmarkMode: AppMode? = null

    private var choreographerCallback: Choreographer.FrameCallback? = null

    private val localServer = KioskLocalServer(
        cacheManager = cacheManager,
        getStateJson = { buildServerStateJson() },
        onCommand = { cmd -> handleRemoteCommand(cmd) }
    )

    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _uiState.update { it.copy(isOnline = true) }
            localServer.broadcastState()
        }

        override fun onLost(network: Network) {
            _uiState.update { it.copy(isOnline = checkIsOnline()) }
            localServer.broadcastState()
        }
    }

    init {
        registerNetworkObserver()
        startFpsMonitor()
        localServer.start()

        viewModelScope.launch {
            val loadedSettings = repo.loadSettings()
            val settings = if (isTelevisionDevice() && loadedSettings.deviceRole != DeviceRole.SLAVE) {
                loadedSettings.copy(deviceRole = DeviceRole.SLAVE).also { repo.saveSettings(it) }
            } else {
                loadedSettings
            }
            val slides = repo.loadSlides()
            val cacheItems = repo.loadCacheIndex()
            val alert = repo.loadAlert()
            val pairedSlaves = repo.loadPairedSlaves()
            val savedActiveSlideId = repo.loadActiveSlideId()
            val connectedMasters = repo.loadConnectedMasters()

            val initialMode = resolveInitialAppMode(settings)
            val initialIndex = resolveInitialSlideIndex(slides, savedActiveSlideId)

            _uiState.update {
                it.copy(
                    initialized = true,
                    appMode = initialMode,
                    autoStartRemainingSec = settings.autoStartDelaySec,
                    settings = settings,
                    slides = slides,
                    activeIndex = initialIndex,
                    cacheItems = cacheItems,
                    alert = alert,
                    pairedSlaves = pairedSlaves,
                    connectedMasters = connectedMasters,
                    isOnline = checkIsOnline(),
                    localServerPort = localServer.boundPort,
                    baseUrl = localServer.getBaseUrl(),
                    remoteUrl = localServer.getRemoteControlUrl(),
                    benchmark = it.benchmark.copy(activeLevel = settings.selectedBenchmarkLevel)
                )
            }

            syncAudio()
            localServer.broadcastState()

            if (initialMode == AppMode.AUTOSTART) {
                startAutoStartCountdown()
            }
            if (settings.deviceRole == DeviceRole.MASTER) {
                startSlavePolling()
            } else {
                lanDiscovery.startResponder { buildServerStateJson() }
            }
            startMemoryResetWatcher()
        }
    }

    private fun isTelevisionDevice(): Boolean {
        val app = getApplication<Application>()
        val uiMode = app.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK
        val hasLeanback = app.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
        return uiMode == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION || hasLeanback
    }

    private fun checkIsOnline(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun registerNetworkObserver() {
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, networkCallback)
        }
    }

    private fun startFpsMonitor() {
        var frameCount = 0
        var lastWindowNs = System.nanoTime()
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                frameCount++
                val elapsedNs = frameTimeNanos - lastWindowNs
                if (elapsedNs >= 500_000_000L) {
                    val fps = ((frameCount * 1_000_000_000.0) / elapsedNs).toInt().coerceIn(1, 120)
                    frameCount = 0
                    lastWindowNs = frameTimeNanos
                    _uiState.update { state ->
                        val capped = when (state.settings.fpsLimit) {
                            FpsLimitMode.FPS_30 -> fps.coerceAtMost(30)
                            FpsLimitMode.FPS_60 -> fps.coerceAtMost(60)
                            FpsLimitMode.UNLIMITED -> fps
                        }
                        state.copy(
                            currentFps = capped,
                            baseUrl = localServer.getBaseUrl(),
                            remoteUrl = localServer.getRemoteControlUrl(),
                            benchmark = state.benchmark.copy(liveFps = fps)
                        )
                    }
                }
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
        choreographerCallback = callback
        Choreographer.getInstance().postFrameCallback(callback)
    }

    private fun startAutoStartCountdown() {
        autoStartJob?.cancel()
        autoStartJob = viewModelScope.launch {
            var remaining = _uiState.value.settings.autoStartDelaySec
            _uiState.update { it.copy(autoStartRemainingSec = remaining) }
            while (remaining > 0 && isActive) {
                delay(1000)
                remaining--
                _uiState.update { it.copy(autoStartRemainingSec = remaining) }
            }
            if (isActive && _uiState.value.appMode == AppMode.AUTOSTART) {
                enterKioskMode()
            }
        }
    }

    fun onUserInteraction() {
        soundEngine.unlock()
    }

    fun enterKioskMode() {
        autoStartJob?.cancel()
        gateTimeoutJob?.cancel()
        _uiState.update {
            it.copy(
                appMode = AppMode.KIOSK,
                menuGate = MenuGateType.NONE,
                pinError = null
            )
        }
        soundEngine.unlock()
        syncAudio()
        startPlaylistRotation()
        localServer.broadcastState()
    }

    fun openControlPanelDirectly() {
        if (isTelevisionDevice() || _uiState.value.settings.deviceRole == DeviceRole.SLAVE) {
            openSlaveQrScreen()
            return
        }
        autoStartJob?.cancel()
        gateTimeoutJob?.cancel()
        playlistTimerJob?.cancel()
        soundEngine.unlock()
        _uiState.update {
            it.copy(
                appMode = AppMode.CONTROL_PANEL,
                menuGate = MenuGateType.NONE,
                pinError = null,
                remoteUrl = localServer.getRemoteControlUrl()
            )
        }
        localServer.broadcastState()
    }

    fun openSlaveQrScreen() {
        autoStartJob?.cancel()
        gateTimeoutJob?.cancel()
        playlistTimerJob?.cancel()
        soundEngine.unlock()
        _uiState.update {
            it.copy(
                appMode = AppMode.SLAVE_QR,
                menuGate = MenuGateType.NONE,
                pinError = null
            )
        }
        localServer.broadcastState()
    }

    fun openAfterMenuGate() {
        if (_uiState.value.settings.deviceRole == DeviceRole.SLAVE) {
            openSlaveQrScreen()
        } else {
            openControlPanelDirectly()
        }
    }

    fun triggerHiddenMenuGesture() {
        if (_uiState.value.appMode != AppMode.KIOSK) return
        if (_uiState.value.menuGate != MenuGateType.NONE) return
        soundEngine.unlock()

        val pinEnabled = _uiState.value.settings.pinEnabled
        val gateType = if (pinEnabled) MenuGateType.PIN else MenuGateType.CONFIRM
        val timeoutSec = if (pinEnabled) 15 else 12

        _uiState.update {
            it.copy(
                menuGate = gateType,
                gateTimeoutSec = timeoutSec,
                pinError = null
            )
        }

        gateTimeoutJob?.cancel()
        gateTimeoutJob = viewModelScope.launch {
            var left = timeoutSec
            while (left > 0 && isActive) {
                delay(1000)
                left--
                _uiState.update { it.copy(gateTimeoutSec = left) }
            }
            if (isActive) {
                dismissMenuGate()
            }
        }
    }

    fun resetGateTimeout() {
        val gate = _uiState.value.menuGate
        if (gate == MenuGateType.NONE) return
        val timeoutSec = if (gate == MenuGateType.PIN) 15 else 12
        _uiState.update { it.copy(gateTimeoutSec = timeoutSec, pinError = null) }
        gateTimeoutJob?.cancel()
        gateTimeoutJob = viewModelScope.launch {
            var left = timeoutSec
            while (left > 0 && isActive) {
                delay(1000)
                left--
                _uiState.update { it.copy(gateTimeoutSec = left) }
            }
            if (isActive) {
                dismissMenuGate()
            }
        }
    }

    fun dismissMenuGate() {
        gateTimeoutJob?.cancel()
        _uiState.update { it.copy(menuGate = MenuGateType.NONE, pinError = null) }
    }

    fun submitPin(pinAttempt: String) {
        val expected = _uiState.value.settings.pinCode
        if (pinAttempt == expected) {
            openAfterMenuGate()
        } else {
            _uiState.update { it.copy(pinError = "Неверный PIN-код") }
            resetGateTimeout()
        }
    }

    private fun startPlaylistRotation() {
        playlistTimerJob?.cancel()
        playlistTimerJob = viewModelScope.launch {
            while (isActive) {
                val state = _uiState.value
                if (state.appMode != AppMode.KIOSK) {
                    delay(500)
                    continue
                }
                val duration = state.activeSlide.durationSec.coerceAtLeast(5)
                delay(duration * 1000L)
                if (_uiState.value.appMode == AppMode.KIOSK && _uiState.value.transientSlide == null) {
                    nextSlide()
                }
            }
        }
    }

    private fun startMemoryResetWatcher() {
        memoryResetJob?.cancel()
        memoryResetJob = viewModelScope.launch {
            while (isActive) {
                val mins = _uiState.value.settings.memoryResetMinutes.coerceIn(5, 240)
                delay(mins * 60_000L)
                reloadActiveSlide()
            }
        }
    }

    fun nextSlide() {
        _uiState.update { state ->
            if (state.slides.isEmpty()) return@update state
            val nextIdx = findNextEnabledIndex(state.slides, state.activeIndex, forward = true)
            state.copy(activeIndex = nextIdx, transientSlide = null)
        }
        persistCurrentActiveSlideAsync()
        syncAudio()
        if (_uiState.value.appMode == AppMode.KIOSK) startPlaylistRotation()
        localServer.broadcastState()
    }

    fun prevSlide() {
        _uiState.update { state ->
            if (state.slides.isEmpty()) return@update state
            val prevIdx = findNextEnabledIndex(state.slides, state.activeIndex, forward = false)
            state.copy(activeIndex = prevIdx, transientSlide = null)
        }
        persistCurrentActiveSlideAsync()
        syncAudio()
        if (_uiState.value.appMode == AppMode.KIOSK) startPlaylistRotation()
        localServer.broadcastState()
    }

    private fun findNextEnabledIndex(slides: List<KioskSlide>, current: Int, forward: Boolean): Int {
        if (slides.isEmpty()) return 0
        val count = slides.size
        for (step in 1..count) {
            val idx = if (forward) {
                (current + step) % count
            } else {
                ((current - step) % count + count) % count
            }
            if (slides[idx].enabled) return idx
        }
        return if (forward) (current + 1) % count else ((current - 1) % count + count) % count
    }

    fun reloadActiveSlide() {
        _uiState.update { it.copy(reloadNonce = it.reloadNonce + 1) }
        localServer.broadcastState()
    }

    fun playSlideById(id: String, switchToKiosk: Boolean = false) {
        _uiState.update { state ->
            val idx = state.slides.indexOfFirst { it.id == id }
            if (idx >= 0) {
                state.copy(
                    activeIndex = idx,
                    transientSlide = null,
                    appMode = if (switchToKiosk) AppMode.KIOSK else state.appMode
                )
            } else {
                state
            }
        }
        persistCurrentActiveSlideAsync()
        syncAudio()
        if (_uiState.value.appMode == AppMode.KIOSK) startPlaylistRotation()
        localServer.broadcastState()
    }

    private fun persistCurrentActiveSlideAsync() {
        val activeId = _uiState.value.slides.getOrNull(_uiState.value.activeIndex)?.id ?: return
        viewModelScope.launch { repo.saveActiveSlideId(activeId) }
    }

    private var lastKnownServerHost: String = "192.168.2.99:3000"

    private fun sanitizeKioskTargetUrl(rawUrl: String): String {
        var u = OfflineCacheManager.normalizeUrl(rawUrl.trim())
        val selfBase = localServer.getBaseUrl().removePrefix("http://").removePrefix("https://").substringBefore("/")
        val selfIp = selfBase.substringBefore(":")
        val badHosts = listOf("127.0.0.1", "localhost", "0.0.0.0", selfIp).filter { it.isNotBlank() }
        val hostPart = u.removePrefix("http://").removePrefix("https://").substringBefore("/")
        val hostIp = hostPart.substringBefore(":")
        if (hostIp.isNotBlank() && hostIp !in badHosts) {
            lastKnownServerHost = if (":" in hostPart) hostPart else "$hostPart:3000"
            return u
        }
        for (h in badHosts) {
            if (u.contains("://$h:") || u.contains("://$h/")) {
                u = u.replace(Regex("://$h(:\\d+)?"), "://$lastKnownServerHost")
            }
        }
        return u
    }

    fun launchQuickUrl(rawUrl: String, useProxy: Boolean, addToPlaylist: Boolean, customTitle: String = "") {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return
        val isInternalWeather = trimmed == "internal://weather_demo"
        val normalized = if (isInternalWeather) trimmed else sanitizeKioskTargetUrl(trimmed)

        val laneMatch = Regex("""/tv/(\d+)""").find(normalized)
        val laneNum = laneMatch?.groupValues?.getOrNull(1)
        val resolvedTitle = when {
            customTitle.isNotBlank() -> customTitle.trim()
            laneNum != null -> "Дорожка $laneNum"
            else -> normalized.removePrefix("https://").removePrefix("http://").take(36)
        }
        val isLaneUrl = laneNum != null

        val slide = if (isInternalWeather) {
            KioskSlide(
                id = UUID.randomUUID().toString(),
                title = "Демо-табло погоды (HTML5)",
                type = SlideType.HTML5,
                htmlContent = weatherDemoHtml(),
                durationSec = 45,
                useProxy = false,
                cacheOffline = true
            )
        } else {
            KioskSlide(
                id = if (isLaneUrl) "bowsys-lane-$laneNum" else UUID.randomUUID().toString(),
                title = resolvedTitle,
                type = SlideType.URL,
                url = normalized,
                durationSec = if (isLaneUrl) 86400 else 45,
                useProxy = if (isLaneUrl) false else useProxy,
                cacheOffline = !isLaneUrl
            )
        }

        if (addToPlaylist) {
            addSlide(slide)
            showBanner("Слайд добавлен в плейлист")
        } else {
                        if (isLaneUrl) {
                val cleanSlide = slide.copy(useProxy = false, cacheOffline = false, durationSec = 86400)
                _uiState.update {
                    it.copy(
                        slides = listOf(cleanSlide),
                        activeIndex = 0,
                        transientSlide = null,
                        appMode = AppMode.KIOSK,
                        menuGate = MenuGateType.NONE,
                        reloadNonce = it.reloadNonce + 1
                    )
                }
                viewModelScope.launch {
                    repo.saveSlides(_uiState.value.slides)
                    repo.saveActiveSlideId(cleanSlide.id)
                }
            } else {
                _uiState.update {
                    it.copy(
                        transientSlide = slide,
                        appMode = AppMode.KIOSK,
                        menuGate = MenuGateType.NONE
                    )
                }
            }
            syncAudio()
            enterKioskMode()
        }
    }

    fun addSlide(slide: KioskSlide) {
        _uiState.update { state ->
            val updated = state.slides + slide
            state.copy(slides = updated)
        }
        viewModelScope.launch {
            repo.saveSlides(_uiState.value.slides)
            if (slide.cacheOffline && slide.type == SlideType.URL && slide.url.isNotBlank()) {
                precacheSingleUrl(slide.url, slide.title)
            }
        }
        localServer.broadcastState()
    }

    fun updateSlide(updated: KioskSlide) {
        _uiState.update { state ->
            val newList = state.slides.map { if (it.id == updated.id) updated else it }
            val currentActive = newList.getOrNull(state.activeIndex)
            val resolvedIndex = if (currentActive != null && !currentActive.enabled) {
                newList.indexOfFirst { it.enabled }.takeIf { it >= 0 } ?: state.activeIndex
            } else {
                state.activeIndex
            }
            state.copy(
                slides = newList,
                activeIndex = resolvedIndex,
                reloadNonce = state.reloadNonce + 1,
                statusBannerMessage = "Слайд «${updated.title}» обновлён"
            )
        }
        viewModelScope.launch {
            repo.saveSlides(_uiState.value.slides)
            _uiState.value.slides.getOrNull(_uiState.value.activeIndex)?.id?.let { repo.saveActiveSlideId(it) }
            if (updated.cacheOffline && updated.type == SlideType.URL && updated.url.isNotBlank()) {
                precacheSingleUrl(updated.url, updated.title)
            }
        }
        syncAudio()
        localServer.broadcastState()
    }

    fun toggleSlideEnabled(id: String) {
        var newStateLabel = ""
        _uiState.update { state ->
            val newList = state.slides.map { slide ->
                if (slide.id == id) {
                    val toggled = slide.copy(enabled = !slide.enabled)
                    newStateLabel = if (toggled.enabled) "активирован" else "деактивирован"
                    toggled
                } else {
                    slide
                }
            }
            val currentActive = newList.getOrNull(state.activeIndex)
            val resolvedIndex = if (currentActive != null && !currentActive.enabled) {
                newList.indexOfFirst { it.enabled }.takeIf { it >= 0 } ?: state.activeIndex
            } else {
                state.activeIndex
            }
            state.copy(
                slides = newList,
                activeIndex = resolvedIndex,
                statusBannerMessage = if (newStateLabel.isNotEmpty()) "Источник $newStateLabel" else null
            )
        }
        viewModelScope.launch {
            repo.saveSlides(_uiState.value.slides)
            _uiState.value.slides.getOrNull(_uiState.value.activeIndex)?.id?.let { repo.saveActiveSlideId(it) }
        }
        syncAudio()
        localServer.broadcastState()
    }

    fun deleteSlide(id: String) {
        _uiState.update { state ->
            if (state.slides.size <= 1) {
                return@update state.copy(statusBannerMessage = "В плейлисте должен остаться хотя бы 1 слайд")
            }
            val updated = state.slides.filterNot { it.id == id }
            val clampedIdx = state.activeIndex.coerceAtMost(updated.lastIndex)
            val resolvedIdx = if (updated[clampedIdx].enabled) {
                clampedIdx
            } else {
                updated.indexOfFirst { it.enabled }.takeIf { it >= 0 } ?: clampedIdx
            }
            state.copy(slides = updated, activeIndex = resolvedIdx)
        }
        viewModelScope.launch {
            repo.saveSlides(_uiState.value.slides)
            _uiState.value.slides.getOrNull(_uiState.value.activeIndex)?.id?.let { repo.saveActiveSlideId(it) }
        }
        syncAudio()
        localServer.broadcastState()
    }

    fun updateSettings(transform: (KioskSettings) -> KioskSettings) {
        val oldReset = _uiState.value.settings.memoryResetMinutes
        _uiState.update { it.copy(settings = transform(it.settings)) }
        val newReset = _uiState.value.settings.memoryResetMinutes
        viewModelScope.launch { repo.saveSettings(_uiState.value.settings) }
        syncAudio()
        if (oldReset != newReset) {
            startMemoryResetWatcher()
        }
        localServer.broadcastState()
    }

    fun setVolume(volume: Float) {
        updateSettings { it.copy(masterVolume = volume.coerceIn(0f, 1f)) }
    }

    fun toggleMute() {
        updateSettings { it.copy(muted = !it.muted) }
    }

    fun setActiveSlideSoundscape(soundscape: SoundscapeType) {
        _uiState.update { state ->
            val transient = state.transientSlide
            if (transient != null) {
                state.copy(transientSlide = transient.copy(soundscape = soundscape))
            } else {
                val updatedSlides = state.slides.mapIndexed { idx, slide ->
                    if (idx == state.activeIndex) slide.copy(soundscape = soundscape) else slide
                }
                state.copy(slides = updatedSlides)
            }
        }
        viewModelScope.launch { repo.saveSlides(_uiState.value.slides) }
        syncAudio()
        localServer.broadcastState()
    }

    private fun syncAudio() {
        val state = _uiState.value
        val activeSound = state.activeSlide.soundscape
        soundEngine.updateAudioState(
            soundscape = activeSound,
            volume = state.settings.masterVolume,
            isMuted = state.settings.muted
        )
    }

    fun triggerEmergencyAlert(message: String, severity: AlertSeverity, marquee: Boolean) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return
        val newAlert = EmergencyAlert(
            active = true,
            message = trimmed,
            severity = severity,
            marquee = marquee
        )
        _uiState.update { it.copy(alert = newAlert) }
        viewModelScope.launch { repo.saveAlert(newAlert) }
        localServer.broadcastState()
    }

    fun clearEmergencyAlert() {
        val cleared = EmergencyAlert(active = false, message = "", severity = AlertSeverity.INFO, marquee = true)
        _uiState.update { it.copy(alert = cleared) }
        viewModelScope.launch { repo.saveAlert(cleared) }
        localServer.broadcastState()
    }

    fun setStressProfile(profile: StressProfile) {
        _uiState.update { it.copy(stressProfile = profile) }
    }

    fun requestFullscreenReapply() {
        _uiState.update { it.copy(fullscreenRequestedNonce = it.fullscreenRequestedNonce + 1) }
    }

    fun lockKioskWithPin() {
        updateSettings { it.copy(pinEnabled = true) }
        enterKioskMode()
    }

    // --- Offline Cache Actions ---

    fun precacheAllPlaylist() {
        if (_uiState.value.isPrecaching) return
        viewModelScope.launch {
            val urls = _uiState.value.slides
                .filter { it.enabled && it.cacheOffline && it.type == SlideType.URL && it.url.isNotBlank() }
                .distinctBy { it.url }

            if (urls.isEmpty()) {
                showBanner("Нет внешних URL для кэширования (пресеты и HTML5 уже доступны офлайн)")
                return@launch
            }

            _uiState.update { it.copy(isPrecaching = true, precacheProgress = "0 / ${urls.size}") }
            val currentMap = _uiState.value.cacheItems.associateBy { it.url }.toMutableMap()
            var okCount = 0

            urls.forEachIndexed { idx, slide ->
                _uiState.update { it.copy(precacheProgress = "${idx + 1} / ${urls.size}: ${slide.title}") }
                cacheManager.cacheUrl(slide.url, slide.title).onSuccess { item ->
                    currentMap[item.url] = item
                    okCount++
                }
            }

            val updatedList = currentMap.values.sortedByDescending { it.cachedAtEpochMs }
            repo.saveCacheIndex(updatedList)
            _uiState.update {
                it.copy(
                    cacheItems = updatedList,
                    isPrecaching = false,
                    precacheProgress = "",
                    statusBannerMessage = "Кэшировано URL: $okCount из ${urls.size}"
                )
            }
            localServer.broadcastState()
        }
    }

    private suspend fun precacheSingleUrl(url: String, title: String) {
        cacheManager.cacheUrl(url, title).onSuccess { item ->
            val updated = (_uiState.value.cacheItems.filterNot { it.url == item.url } + item)
                .sortedByDescending { it.cachedAtEpochMs }
            repo.saveCacheIndex(updated)
            _uiState.update { it.copy(cacheItems = updated) }
            localServer.broadcastState()
        }
    }

    fun deleteCachedItem(url: String) {
        cacheManager.deleteCachedUrl(url)
        val updated = _uiState.value.cacheItems.filterNot { it.url == url }
        _uiState.update { it.copy(cacheItems = updated) }
        viewModelScope.launch { repo.saveCacheIndex(updated) }
        localServer.broadcastState()
    }

    fun clearAllOfflineCache() {
        cacheManager.clearAllCache()
        _uiState.update {
            it.copy(
                cacheItems = emptyList(),
                statusBannerMessage = "Офлайн-кэш полностью очищен"
            )
        }
        viewModelScope.launch { repo.saveCacheIndex(emptyList()) }
        localServer.broadcastState()
    }

    // --- 6-Level Benchmark Actions ---

    fun selectBenchmarkLevel(level: Int) {
        autoBenchmarkJob?.cancel()
        _uiState.update {
            it.copy(
                benchmark = it.benchmark.copy(
                    activeLevel = level.coerceIn(1, 6),
                    isRunning = true,
                    isAutoSequence = false
                )
            )
        }
        updateSettings { it.copy(selectedBenchmarkLevel = level.coerceIn(1, 6)) }
    }

    fun stopBenchmark() {
        autoBenchmarkJob?.cancel()
        _uiState.update {
            it.copy(
                benchmark = it.benchmark.copy(isRunning = false, isAutoSequence = false, stageSecondsRemaining = 0f)
            )
        }
    }

    fun startAutoBenchmarkSequence() {
        autoBenchmarkJob?.cancel()
        autoBenchmarkJob = viewModelScope.launch {
            val recorded = mutableMapOf<Int, Int>()
            _uiState.update {
                it.copy(
                    benchmark = it.benchmark.copy(
                        isRunning = true,
                        isAutoSequence = true,
                        recordedFpsByLevel = emptyMap(),
                        recommendedCeilingLevel = null
                    )
                )
            }

            for (level in 1..6) {
                if (!isActive) break
                _uiState.update {
                    it.copy(
                        benchmark = it.benchmark.copy(
                            activeLevel = level,
                            autoProgressStage = level,
                            stageSecondsRemaining = 2.4f
                        )
                    )
                }
                // Warmup 0.6s then sample FPS for 1.8s
                delay(600)
                val samples = mutableListOf<Int>()
                repeat(6) { step ->
                    delay(300)
                    samples.add(_uiState.value.benchmark.liveFps)
                    _uiState.update {
                        it.copy(
                            benchmark = it.benchmark.copy(
                                stageSecondsRemaining = ((5 - step) * 0.3f).coerceAtLeast(0f)
                            )
                        )
                    }
                }
                val avg = if (samples.isEmpty()) 60 else (samples.sum() / samples.size)
                recorded[level] = avg
                _uiState.update {
                    it.copy(
                        benchmark = it.benchmark.copy(recordedFpsByLevel = recorded.toMap())
                    )
                }
            }

            // Highest level with FPS >= 45 (fallback level 1)
            val ceiling = recorded.entries
                .filter { it.value >= 45 }
                .maxByOrNull { it.key }
                ?.key ?: 1

            _uiState.update {
                it.copy(
                    benchmark = it.benchmark.copy(
                        activeLevel = ceiling,
                        isRunning = true,
                        isAutoSequence = false,
                        autoProgressStage = 0,
                        stageSecondsRemaining = 0f,
                        recommendedCeilingLevel = ceiling
                    ),
                    statusBannerMessage = "Авто-тест завершён: оптимальный профиль — Уровень $ceiling"
                )
            }
            updateSettings { it.copy(selectedBenchmarkLevel = ceiling) }
        }
    }

    fun applyBenchmarkProfileToEngine(level: Int) {
        val profile = BenchmarkProfiles.firstOrNull { it.level == level } ?: return
        updateSettings {
            it.copy(
                selectedBenchmarkLevel = profile.level,
                fpsLimit = profile.recommendedFpsLimit,
                memoryResetMinutes = profile.recommendedMemoryResetMinutes,
                gpuAcceleration = true
            )
        }
        showBanner("Применены настройки профиля «${profile.shortTitle}»: ${profile.recommendedFpsLimit.labelRu}, сброс каждые ${profile.recommendedMemoryResetMinutes} мин")
    }

    fun runRemoteSlaveBenchmark(auto: Boolean, singleLevel: Int = 3) {
        autoBenchmarkJob?.cancel()
        val currentMode = _uiState.value.appMode
        val savedFpsLimit = _uiState.value.settings.fpsLimit
        if (currentMode != AppMode.SLAVE_BENCHMARK) {
            preBenchmarkMode = when (currentMode) {
                AppMode.KIOSK -> AppMode.KIOSK
                else -> AppMode.SLAVE_QR
            }
        }
        // На время теста снимаем искусственный лимит 30 FPS и выводим экран теста поверх всего
        _uiState.update {
            it.copy(
                appMode = AppMode.SLAVE_BENCHMARK,
                menuGate = MenuGateType.NONE,
                transientSlide = null,
                settings = it.settings.copy(fpsLimit = FpsLimitMode.UNLIMITED, gpuAcceleration = true)
            )
        }
        playlistTimerJob?.cancel()
        autoStartJob?.cancel()
        gateTimeoutJob?.cancel()

        autoBenchmarkJob = viewModelScope.launch {
            val targetLevels = if (auto) (1..6).toList() else listOf(singleLevel.coerceIn(1, 6))
            val recorded = if (auto) {
                mutableMapOf()
            } else {
                _uiState.value.benchmark.recordedFpsByLevel.toMutableMap()
            }

            _uiState.update {
                it.copy(
                    appMode = AppMode.SLAVE_BENCHMARK,
                    menuGate = MenuGateType.NONE,
                    benchmark = it.benchmark.copy(
                        activeLevel = targetLevels.first(),
                        isRunning = true,
                        isAutoSequence = auto,
                        autoProgressStage = if (auto) 1 else 0,
                        recordedFpsByLevel = recorded.toMap(),
                        recommendedCeilingLevel = if (auto) null else it.benchmark.recommendedCeilingLevel
                    )
                )
            }
            localServer.broadcastState()

            for ((idx, level) in targetLevels.withIndex()) {
                if (!isActive) break
                _uiState.update {
                    it.copy(
                        benchmark = it.benchmark.copy(
                            activeLevel = level,
                            autoProgressStage = if (auto) idx + 1 else 0,
                            stageSecondsRemaining = 2.4f
                        )
                    )
                }
                delay(600)
                val samples = mutableListOf<Int>()
                repeat(6) { step ->
                    delay(300)
                    samples.add(_uiState.value.benchmark.liveFps)
                    _uiState.update {
                        it.copy(
                            benchmark = it.benchmark.copy(
                                stageSecondsRemaining = ((5 - step) * 0.3f).coerceAtLeast(0f)
                            )
                        )
                    }
                }
                val avg = if (samples.isEmpty()) 60 else (samples.sum() / samples.size)
                recorded[level] = avg
                _uiState.update {
                    it.copy(
                        benchmark = it.benchmark.copy(recordedFpsByLevel = recorded.toMap())
                    )
                }
                localServer.broadcastState()
            }

            val ceiling = recorded.entries
                .filter { it.value >= 45 }
                .maxByOrNull { it.key }
                ?.key ?: 1

            val returnMode = preBenchmarkMode ?: AppMode.SLAVE_QR
            _uiState.update {
                it.copy(
                    appMode = returnMode,
                    benchmark = it.benchmark.copy(
                        activeLevel = ceiling,
                        isRunning = false,
                        isAutoSequence = false,
                        autoProgressStage = 0,
                        stageSecondsRemaining = 0f,
                        recommendedCeilingLevel = ceiling,
                        completedAtMs = System.currentTimeMillis()
                    ),
                    statusBannerMessage = "Тест производительности завершён: оптимально Уровень $ceiling"
                )
            }
            updateSettings { it.copy(selectedBenchmarkLevel = ceiling, fpsLimit = savedFpsLimit) }
            if (returnMode == AppMode.KIOSK) {
                startPlaylistRotation()
            }
            localServer.broadcastState()
        }
    }

    fun stopRemoteSlaveBenchmark() {
        autoBenchmarkJob?.cancel()
        val returnMode = if (_uiState.value.appMode == AppMode.SLAVE_BENCHMARK) {
            preBenchmarkMode ?: AppMode.SLAVE_QR
        } else {
            _uiState.value.appMode
        }
        _uiState.update {
            it.copy(
                appMode = returnMode,
                benchmark = it.benchmark.copy(
                    isRunning = false,
                    isAutoSequence = false,
                    autoProgressStage = 0,
                    stageSecondsRemaining = 0f
                )
            )
        }
        if (returnMode == AppMode.KIOSK) {
            startPlaylistRotation()
        }
        localServer.broadcastState()
    }

    fun showBanner(msg: String) {
        _uiState.update { it.copy(statusBannerMessage = msg) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    // --- Master / Slave Fleet Actions ---

    fun setDeviceRole(role: DeviceRole) {
        if (isTelevisionDevice() && role == DeviceRole.MASTER) {
            showBanner("На ТВ-панели доступен только режим Слейв (настройки задаются с Мастера или из BoWSys)")
            return
        }
        updateSettings { it.copy(deviceRole = role) }
        if (role == DeviceRole.MASTER) {
            autoStartJob?.cancel()
            playlistTimerJob?.cancel()
            lanDiscovery.stopResponder()
            _uiState.update {
                it.copy(
                    appMode = AppMode.CONTROL_PANEL,
                    statusBannerMessage = "Активирован режим Мастер (поиск и управление Слейвами)"
                )
            }
            startSlavePolling()
        } else {
            slavePollingJob?.cancel()
            autoStartJob?.cancel()
            playlistTimerJob?.cancel()
            lanDiscovery.startResponder { buildServerStateJson() }
            _uiState.update {
                it.copy(
                    appMode = AppMode.SLAVE_QR,
                    menuGate = MenuGateType.NONE,
                    statusBannerMessage = "Активирован режим Слейв (QR-код и поиск в сети)"
                )
            }
            localServer.broadcastState()
        }
    }

    private fun startSlavePolling() {
        slavePollingJob?.cancel()
        slavePollingJob = viewModelScope.launch {
            while (isActive) {
                val slaves = _uiState.value.pairedSlaves
                if (slaves.isNotEmpty() && _uiState.value.settings.deviceRole == DeviceRole.MASTER) {
                    val statuses = fleetClient.fetchAllStatuses(slaves)
                    _uiState.update { it.copy(slaveStatuses = statuses) }
                }
                val anyBenchmarking = _uiState.value.slaveStatuses.values.any { it.benchmarkReport.isRunning }
                delay(if (anyBenchmarking) 900L else 2500L)
            }
        }
    }

    fun refreshAllSlavesNow() {
        viewModelScope.launch {
            val slaves = _uiState.value.pairedSlaves
            if (slaves.isEmpty()) return@launch
            val statuses = fleetClient.fetchAllStatuses(slaves)
            _uiState.update { it.copy(slaveStatuses = statuses) }
        }
    }

    fun discoverSlavesInNetwork() {
        if (_uiState.value.isDiscoveringSlaves) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDiscoveringSlaves = true,
                    statusBannerMessage = "Сканирование локальной сети..."
                )
            }
            val found = lanDiscovery.discoverSlaves(
                selfBaseUrl = localServer.getBaseUrl(),
                slavePort = localServer.boundPort
            )
            _uiState.update {
                it.copy(
                    discoveredSlaves = found,
                    isDiscoveringSlaves = false,
                    statusBannerMessage = if (found.isEmpty()) {
                        "Слейвы в локальной сети не найдены"
                    } else {
                        "Найдено Слейв-устройств: ${found.size}"
                    }
                )
            }
        }
    }

    fun connectDiscoveredSlave(device: DiscoveredSlaveDevice) {
        val paired = PairedSlaveDevice(
            id = device.id,
            name = device.name,
            baseUrl = device.baseUrl,
            token = device.token
        )
        pairSlaveDevice(paired)
    }

    fun connectAllDiscoveredSlaves() {
        val discovered = _uiState.value.discoveredSlaves
        if (discovered.isEmpty()) return
        discovered.forEach { dev ->
            pairSlaveDevice(
                PairedSlaveDevice(
                    id = dev.id,
                    name = dev.name,
                    baseUrl = dev.baseUrl,
                    token = dev.token
                )
            )
        }
        showBanner("Подключены все найденные устройства (${discovered.size})")
    }

    fun addPairedSlaveFromPayload(rawPayload: String, customName: String = "") {
        val parsed = QrUtils.parseSlavePairPayload(rawPayload)
        if (parsed == null) {
            showBanner("Не удалось распознать QR-код или адрес Слейва")
            return
        }
        val finalDevice = if (customName.isNotBlank()) parsed.copy(name = customName.trim()) else parsed
        pairSlaveDevice(finalDevice)
    }

    private fun pairSlaveDevice(finalDevice: PairedSlaveDevice) {
        _uiState.update { state ->
            val withoutDup = state.pairedSlaves.filterNot {
                it.baseUrl.equals(finalDevice.baseUrl, ignoreCase = true)
            }
            state.copy(
                pairedSlaves = withoutDup + finalDevice,
                statusBannerMessage = "Подключён слейв: ${finalDevice.name}"
            )
        }
        viewModelScope.launch {
            repo.savePairedSlaves(_uiState.value.pairedSlaves)
            val registerCmd = JSONObject().apply {
                put("action", "registerMaster")
                put("masterName", _uiState.value.settings.deviceName)
            }
            fleetClient.sendCommand(finalDevice, registerCmd)
            val status = fleetClient.fetchSlaveStatus(finalDevice)
            _uiState.update { state ->
                state.copy(slaveStatuses = state.slaveStatuses + (finalDevice.id to status))
            }
        }
    }

    fun removePairedSlave(id: String) {
        _uiState.update { state ->
            state.copy(
                pairedSlaves = state.pairedSlaves.filterNot { it.id == id },
                slaveStatuses = state.slaveStatuses - id,
                statusBannerMessage = "Устройство отключено"
            )
        }
        viewModelScope.launch { repo.savePairedSlaves(_uiState.value.pairedSlaves) }
    }

    fun renamePairedSlave(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                pairedSlaves = state.pairedSlaves.map {
                    if (it.id == id) it.copy(name = trimmed) else it
                }
            )
        }
        viewModelScope.launch { repo.savePairedSlaves(_uiState.value.pairedSlaves) }
    }

    fun toggleSlaveBroadcastSelection(id: String) {
        _uiState.update { state ->
            state.copy(
                pairedSlaves = state.pairedSlaves.map {
                    if (it.id == id) it.copy(selectedForBroadcast = !it.selectedForBroadcast) else it
                }
            )
        }
        viewModelScope.launch { repo.savePairedSlaves(_uiState.value.pairedSlaves) }
    }

    fun selectAllSlavesForBroadcast(selected: Boolean) {
        _uiState.update { state ->
            state.copy(
                pairedSlaves = state.pairedSlaves.map { it.copy(selectedForBroadcast = selected) }
            )
        }
        viewModelScope.launch { repo.savePairedSlaves(_uiState.value.pairedSlaves) }
    }

    fun sendCommandToSlave(deviceId: String, action: String, extra: JSONObject = JSONObject()) {
        val device = _uiState.value.pairedSlaves.firstOrNull { it.id == deviceId } ?: return
        viewModelScope.launch {
            val cmd = JSONObject(extra.toString()).apply { put("action", action) }
            fleetClient.sendCommand(device, cmd).fold(
                onSuccess = { status ->
                    _uiState.update { state ->
                        state.copy(slaveStatuses = state.slaveStatuses + (device.id to status))
                    }
                },
                onFailure = { err ->
                    showBanner("Ошибка команды для ${device.name}: ${err.message ?: "нет связи"}")
                }
            )
        }
    }

    fun broadcastCommandToSelectedSlaves(action: String, extra: JSONObject = JSONObject()) {
        val targets = _uiState.value.pairedSlaves.filter { it.selectedForBroadcast }
        if (targets.isEmpty()) {
            showBanner("Выберите хотя бы один Слейв для группового управления")
            return
        }
        viewModelScope.launch {
            val cmd = JSONObject(extra.toString()).apply { put("action", action) }
            val results = fleetClient.broadcastCommand(targets, cmd)
            var okCount = 0
            val updatedStatuses = _uiState.value.slaveStatuses.toMutableMap()
            results.forEach { (id, res) ->
                res.onSuccess { status ->
                    okCount++
                    updatedStatuses[id] = status
                }
            }
            _uiState.update {
                it.copy(
                    slaveStatuses = updatedStatuses,
                    statusBannerMessage = "Команда отправлена: $okCount из ${targets.size} устройств"
                )
            }
        }
    }

    fun syncMasterPlaylistToSelectedSlaves() {
        val slidesJson = JSONArray().apply {
            _uiState.value.slides.forEach { put(KioskRepository.serializeSlide(it)) }
        }
        broadcastCommandToSelectedSlaves(
            action = "replacePlaylist",
            extra = JSONObject().put("slides", slidesJson)
        )
    }

    // --- Remote Server JSON Bridge ---

    private fun buildServerStateJson(): JSONObject {
        val state = _uiState.value
        return JSONObject().apply {
            put("deviceId", state.settings.deviceId)
            put("deviceName", state.settings.deviceName)
            put("deviceRole", state.settings.deviceRole.name)
            put("pairToken", state.settings.pairToken)
            put("baseUrl", state.baseUrl)
            put("isOnline", state.isOnline)
            put("activeIndex", state.activeIndex)
            put("activeSlideTitle", state.activeSlide.title)
            put("currentFps", state.currentFps)
            put("cacheCount", state.cacheItems.size)
            put("appMode", state.appMode.name)
            put("remoteUrl", state.remoteUrl)
            put("settings", KioskRepository.serializeSettings(state.settings))
            put("alert", JSONObject().apply {
                put("active", state.alert.active)
                put("message", state.alert.message)
                put("severity", state.alert.severity.name)
                put("marquee", state.alert.marquee)
            })
            put("slides", JSONArray().apply {
                state.slides.forEach { put(KioskRepository.serializeSlide(it)) }
            })
            put("benchmark", JSONObject().apply {
                put("isRunning", state.benchmark.isRunning)
                put("isAutoSequence", state.benchmark.isAutoSequence)
                put("activeLevel", state.benchmark.activeLevel)
                put("autoProgressStage", state.benchmark.autoProgressStage)
                put("liveFps", state.benchmark.liveFps)
                put("recommendedCeilingLevel", state.benchmark.recommendedCeilingLevel ?: JSONObject.NULL)
                put("completedAtMs", state.benchmark.completedAtMs)
                put("recordedFpsByLevel", JSONObject().apply {
                    state.benchmark.recordedFpsByLevel.forEach { (lvl, fps) ->
                        put(lvl.toString(), fps)
                    }
                })
            })
        }
    }

    private suspend fun handleRemoteCommand(cmd: JSONObject): JSONObject {
        when (val action = cmd.optString("action")) {
            "next" -> {
                nextSlide()
                _uiState.value.slides.getOrNull(_uiState.value.activeIndex)?.id?.let { repo.saveActiveSlideId(it) }
            }
            "prev" -> {
                prevSlide()
                _uiState.value.slides.getOrNull(_uiState.value.activeIndex)?.id?.let { repo.saveActiveSlideId(it) }
            }
            "reload" -> reloadActiveSlide()
            "playSlide" -> {
                playSlideById(cmd.optString("id"), switchToKiosk = true)
                _uiState.value.slides.getOrNull(_uiState.value.activeIndex)?.id?.let { repo.saveActiveSlideId(it) }
            }
            "launchUrl" -> launchQuickUrl(
                rawUrl = cmd.optString("url"),
                useProxy = false,
                addToPlaylist = false,
                customTitle = cmd.optString("title", "")
            )
            "addUrlSlide" -> {
                launchQuickUrl(
                    rawUrl = cmd.optString("url"),
                    useProxy = cmd.optBoolean("useProxy", true),
                    addToPlaylist = true
                )
                repo.saveSlides(_uiState.value.slides)
            }
            "toggleFullscreen" -> {
                enterKioskMode()
                requestFullscreenReapply()
            }
            "enterKiosk" -> enterKioskMode()
            "showQrScreen" -> openSlaveQrScreen()
            "openMenu" -> openAfterMenuGate()
            "startRemoteBenchmark" -> runRemoteSlaveBenchmark(
                auto = cmd.optBoolean("auto", true),
                singleLevel = cmd.optInt("level", 3)
            )
            "stopRemoteBenchmark" -> stopRemoteSlaveBenchmark()
            "applyBenchmarkLevel" -> {
                val lvl = cmd.optInt("level", 3).coerceIn(1, 6)
                applyBenchmarkProfileToEngine(lvl)
                repo.saveSettings(_uiState.value.settings)
            }
            "registerMaster" -> {
                val masterName = cmd.optString("masterName").ifBlank { "Мастер-устройство" }
                _uiState.update { state ->
                    val updated = (listOf(masterName) + state.connectedMasters).distinct().take(8)
                    state.copy(connectedMasters = updated)
                }
                repo.saveConnectedMasters(_uiState.value.connectedMasters)
            }
            "addSlide" -> {
                val sObj = cmd.optJSONObject("slide")
                if (sObj != null) {
                    val parsed = KioskRepository.parseSlide(sObj)
                    val withId = if (parsed.id.isBlank()) parsed.copy(id = UUID.randomUUID().toString()) else parsed
                    addSlide(withId)
                    repo.saveSlides(_uiState.value.slides)
                }
            }
            "updateSlide" -> {
                val sObj = cmd.optJSONObject("slide")
                if (sObj != null) {
                    val parsed = KioskRepository.parseSlide(sObj)
                    if (parsed.id.isNotBlank()) {
                        updateSlide(parsed)
                        repo.saveSlides(_uiState.value.slides)
                        _uiState.value.slides.getOrNull(_uiState.value.activeIndex)?.id?.let { repo.saveActiveSlideId(it) }
                    }
                }
            }
            "replacePlaylist" -> {
                val arr = cmd.optJSONArray("slides")
                if (arr != null && arr.length() > 0) {
                    val newSlides = buildList {
                        for (i in 0 until arr.length()) {
                            val parsed = KioskRepository.parseSlide(arr.getJSONObject(i))
                            val cleanUrl = if (parsed.type == SlideType.URL && parsed.url.isNotBlank()) sanitizeKioskTargetUrl(parsed.url) else parsed.url
                            add(parsed.copy(url = cleanUrl, useProxy = false, cacheOffline = false))
                        }
                    }
                    val firstEnabled = newSlides.indexOfFirst { it.enabled }.takeIf { it >= 0 } ?: 0
                    _uiState.update {
                        it.copy(
                            slides = newSlides,
                            activeIndex = firstEnabled,
                            transientSlide = null,
                            reloadNonce = it.reloadNonce + 1,
                            statusBannerMessage = "Плейлист синхронизирован Мастером (${newSlides.size})"
                        )
                    }
                    repo.saveSlides(newSlides)
                    newSlides.getOrNull(firstEnabled)?.id?.let { repo.saveActiveSlideId(it) }
                    syncAudio()
                    localServer.broadcastState()
                }
            }
            "togglePin" -> {
                updateSettings { it.copy(pinEnabled = !it.pinEnabled) }
                repo.saveSettings(_uiState.value.settings)
            }
            "setVolume" -> {
                setVolume(cmd.optDouble("volume", 0.7).toFloat())
                repo.saveSettings(_uiState.value.settings)
            }
            "toggleMute" -> {
                toggleMute()
                repo.saveSettings(_uiState.value.settings)
            }
            "setSoundscape" -> {
                val s = SoundscapeType.entries.firstOrNull { it.name == cmd.optString("soundscape") }
                if (s != null) {
                    setActiveSlideSoundscape(s)
                    repo.saveSlides(_uiState.value.slides)
                }
            }
            "triggerAlert" -> {
                val sev = AlertSeverity.entries.firstOrNull { it.name == cmd.optString("severity") }
                    ?: AlertSeverity.INFO
                triggerEmergencyAlert(
                    message = cmd.optString("message"),
                    severity = sev,
                    marquee = cmd.optBoolean("marquee", true)
                )
                repo.saveAlert(_uiState.value.alert)
            }
            "clearAlert" -> {
                clearEmergencyAlert()
                repo.saveAlert(_uiState.value.alert)
            }
            "toggleSlideEnabled" -> {
                toggleSlideEnabled(cmd.optString("id"))
                repo.saveSlides(_uiState.value.slides)
                _uiState.value.slides.getOrNull(_uiState.value.activeIndex)?.id?.let { repo.saveActiveSlideId(it) }
            }
            "deleteSlide" -> {
                deleteSlide(cmd.optString("id"))
                repo.saveSlides(_uiState.value.slides)
                _uiState.value.slides.getOrNull(_uiState.value.activeIndex)?.id?.let { repo.saveActiveSlideId(it) }
            }
            "precacheAll" -> precacheAllPlaylist()
            "clearCache" -> {
                clearAllOfflineCache()
                repo.saveCacheIndex(emptyList())
            }
            "updateSettings" -> {
                val sObj = cmd.optJSONObject("settings")
                if (sObj != null) {
                    updateSettings { current ->
                        KioskRepository.mergeSettings(current, sObj)
                    }
                    repo.saveSettings(_uiState.value.settings)
                    localServer.broadcastState()
                }
            }
            else -> Unit
        }
        return buildServerStateJson()
    }

    private fun weatherDemoHtml(): String = """<!DOCTYPE html>
<html lang="ru"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0">
<style>
body{margin:0;height:100vh;display:flex;align-items:center;justify-content:center;background:linear-gradient(135deg,#070b14,#0f223d);color:#f1f5f9;font-family:system-ui,sans-serif;}
.box{padding:40px 56px;border-radius:28px;background:rgba(14,21,37,.85);border:1px solid rgba(34,211,238,.3);text-align:center;}
.temp{font-size:4.5rem;font-weight:700;color:#22d3ee;margin:8px 0;}
.city{font-size:1.5rem;letter-spacing:.04em;color:#94a3b8;}
</style></head><body><div class="box"><div class="city">МОСКВА • ЦЕНТР</div><div class="temp">+18°C</div><div>Ясно • Влажность 46% • Давление 752 мм</div></div></body></html>"""

    override fun onCleared() {
        super.onCleared()
        choreographerCallback?.let { Choreographer.getInstance().removeFrameCallback(it) }
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
        lanDiscovery.release()
        localServer.stop()
        soundEngine.release()
    }

    companion object {
        fun resolveInitialAppMode(settings: KioskSettings): AppMode = when {
            settings.deviceRole == DeviceRole.MASTER -> AppMode.CONTROL_PANEL
            settings.autoStart -> AppMode.AUTOSTART
            else -> AppMode.SLAVE_QR
        }

        fun resolveInitialSlideIndex(slides: List<KioskSlide>, savedSlideId: String?): Int {
            val savedIndex = savedSlideId?.let { savedId ->
                slides.indexOfFirst { it.id == savedId && it.enabled }.takeIf { it >= 0 }
            }
            return savedIndex ?: slides.indexOfFirst { it.enabled }.takeIf { it >= 0 } ?: 0
        }
    }
}
