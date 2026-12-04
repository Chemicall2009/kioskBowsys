package com.example

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.DeviceRole
import com.example.model.OrientationMode
import com.example.ui.screens.AutostartScreen
import com.example.ui.screens.ControlPanelScreen
import com.example.ui.screens.KioskPlayerScreen
import com.example.ui.screens.SlaveBenchmarkScreen
import com.example.ui.screens.SlaveQrScreen
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.KioskPlayerProTheme
import com.example.ui.theme.ObsidianBg
import com.example.viewmodel.AppMode
import com.example.viewmodel.KioskViewModel
import com.example.viewmodel.MenuGateType

class MainActivity : ComponentActivity() {
    private var pendingIncomingUrl by mutableStateOf<String?>(null)
    private var pendingIncomingTitle by mutableStateOf("")

    private fun extractIncomingUrl(intent: android.content.Intent?): String? {
        val u = intent?.getStringExtra("url") ?: intent?.dataString
        return u?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncomingUrl(intent)?.let { pendingIncomingUrl = it; pendingIncomingTitle = intent.getStringExtra("title") ?: "" }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        pendingIncomingUrl = extractIncomingUrl(intent)
        pendingIncomingTitle = intent?.getStringExtra("title") ?: ""
        setContent {
            KioskPlayerProTheme {
                KioskAppRoot(incomingUrl = pendingIncomingUrl,
                    incomingTitle = pendingIncomingTitle, onIncomingUrlConsumed = { pendingIncomingUrl = null; pendingIncomingTitle = "" })
            }
        }
    }
}

@Composable
private fun KioskAppRoot(
    viewModel: KioskViewModel = viewModel(),
    incomingUrl: String? = null,
    incomingTitle: String = "",
    onIncomingUrlConsumed: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity

    // Apply immersive fullscreen in Kiosk mode and restore system bars elsewhere
    LaunchedEffect(state.appMode, state.fullscreenRequestedNonce) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (state.appMode == AppMode.KIOSK || state.appMode == AppMode.SLAVE_BENCHMARK) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Apply orientation lock from engine settings
    LaunchedEffect(state.settings.orientation) {
        activity?.requestedOrientation = when (state.settings.orientation) {
            OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }

    LaunchedEffect(state.initialized, incomingUrl) {
        val url = incomingUrl ?: return@LaunchedEffect
        if (state.initialized) {
            viewModel.launchQuickUrl(rawUrl = url, useProxy = false, addToPlaylist = false, customTitle = incomingTitle)
            onIncomingUrlConsumed()
        }
    }
    if (!state.initialized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = CyanPrimary)
        }
        return
    }

    var requestedPanelTab by remember {
        mutableStateOf<com.example.ui.screens.ControlPanelTab?>(null)
    }

    when (state.appMode) {
        AppMode.AUTOSTART -> {
            AutostartScreen(
                deviceName = state.settings.deviceName,
                baseUrl = state.baseUrl,
                secondsRemaining = state.autoStartRemainingSec,
                onOpenSettings = {
                    viewModel.openSlaveQrScreen()
                },
                onOpenQrPairing = {
                    viewModel.openSlaveQrScreen()
                },
                onSwitchToMaster = {
                    requestedPanelTab = com.example.ui.screens.ControlPanelTab.FLEET
                    viewModel.setDeviceRole(DeviceRole.MASTER)
                },
                onLaunchNow = { viewModel.enterKioskMode() }
            )
        }

        AppMode.SLAVE_QR -> {
            SlaveQrScreen(
                state = state,
                onStartPlayback = { viewModel.enterKioskMode() },
                onSwitchToMaster = {
                    requestedPanelTab = com.example.ui.screens.ControlPanelTab.FLEET
                    viewModel.setDeviceRole(DeviceRole.MASTER)
                }
            )
        }

        AppMode.SLAVE_BENCHMARK -> {
            BackHandler {
                viewModel.stopRemoteSlaveBenchmark()
            }
            SlaveBenchmarkScreen(
                state = state,
                onStop = { viewModel.stopRemoteSlaveBenchmark() }
            )
        }

        AppMode.KIOSK -> {
            BackHandler(enabled = state.menuGate != MenuGateType.NONE) {
                viewModel.dismissMenuGate()
            }

            KioskPlayerScreen(
                slide = state.activeSlide,
                settings = state.settings,
                reloadNonce = state.reloadNonce,
                currentFps = state.currentFps,
                isOnline = state.isOnline,
                alert = state.alert,
                menuGate = state.menuGate,
                gateTimeoutSec = state.gateTimeoutSec,
                pinError = state.pinError,
                stressProfile = state.stressProfile,
                localServerPort = state.localServerPort,
                cacheManager = viewModel.cacheManager,
                onSelectStressProfile = viewModel::setStressProfile,
                onHiddenGesture = viewModel::triggerHiddenMenuGesture,
                onDismissGate = viewModel::dismissMenuGate,
                onConfirmOpenMenu = {
                    requestedPanelTab = null
                    viewModel.openAfterMenuGate()
                },
                onSubmitPin = viewModel::submitPin,
                onResetGateTimeout = viewModel::resetGateTimeout,
                onUserInteraction = viewModel::onUserInteraction
            )
        }

        AppMode.CONTROL_PANEL -> {
            if (state.settings.deviceRole == DeviceRole.SLAVE) {
                LaunchedEffect(Unit) { viewModel.openSlaveQrScreen() }
                return
            }
            BackHandler {
                if (state.settings.deviceRole == DeviceRole.SLAVE) {
                    viewModel.openSlaveQrScreen()
                } else {
                    viewModel.enterKioskMode()
                }
            }
            ControlPanelScreen(
                state = state,
                viewModel = viewModel,
                initialTab = requestedPanelTab
            )
        }
    }
}
