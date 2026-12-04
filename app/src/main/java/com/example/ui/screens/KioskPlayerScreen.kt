package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.OfflineCacheManager
import com.example.model.AlertSeverity
import com.example.model.EmergencyAlert
import com.example.model.KioskSettings
import com.example.model.KioskSlide
import com.example.model.PresetType
import com.example.model.ResolutionMode
import com.example.model.SlideType
import com.example.model.StressProfile
import com.example.ui.presets.PresetRenderer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.MenuGateType
import java.io.ByteArrayInputStream
import java.net.URLEncoder

/**
 * Zero-Chrome fullscreen Kiosk Playback screen.
 * No player controls, timers, or borders are shown during playback.
 * Hidden entry gesture: hold >= 1000ms OR triple tap < 650ms anywhere (including inside WebViews).
 */
@Composable
fun KioskPlayerScreen(
    slide: KioskSlide,
    settings: KioskSettings,
    reloadNonce: Int,
    currentFps: Int,
    isOnline: Boolean,
    alert: EmergencyAlert,
    menuGate: MenuGateType,
    gateTimeoutSec: Int,
    pinError: String?,
    stressProfile: StressProfile,
    localServerPort: Int,
    cacheManager: OfflineCacheManager,
    onSelectStressProfile: (StressProfile) -> Unit,
    onHiddenGesture: () -> Unit,
    onDismissGate: () -> Unit,
    onConfirmOpenMenu: () -> Unit,
    onSubmitPin: (String) -> Unit,
    onResetGateTimeout: () -> Unit,
    onUserInteraction: () -> Unit
) {
    val contentModifier = when (settings.resolution) {
        ResolutionMode.FILL -> Modifier.fillMaxSize()
        ResolutionMode.HD_1080P -> Modifier
            .fillMaxSize()
            .aspectRatio(16f / 9f, matchHeightConstraintsFirst = false)
        ResolutionMode.UHD_4K -> Modifier
            .fillMaxSize()
            .aspectRatio(16f / 9f, matchHeightConstraintsFirst = false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val tapTimes = mutableListOf<Long>()
                    while (true) {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        onUserInteraction()
                        val downTime = System.currentTimeMillis()
                        val startPos = down.position
                        var heldTriggered = false
                        var movedTooMuch = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val dist = (change.position - startPos).getDistance()
                            if (dist > 36f) movedTooMuch = true

                            val elapsed = System.currentTimeMillis() - downTime
                            if (!heldTriggered && !movedTooMuch && elapsed >= 1000L && change.pressed) {
                                heldTriggered = true
                                onHiddenGesture()
                            }
                            if (!change.pressed) {
                                if (!heldTriggered && !movedTooMuch && elapsed < 450L) {
                                    val now = System.currentTimeMillis()
                                    tapTimes.removeAll { now - it > 650L }
                                    tapTimes.add(now)
                                    if (tapTimes.size >= 3) {
                                        tapTimes.clear()
                                        onHiddenGesture()
                                    }
                                }
                                break
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = contentModifier.graphicsLayer {
                // Hardware GPU layer isolation when enabled
                if (settings.gpuAcceleration) {
                    clip = true
                }
            }
        ) {
            when (slide.type) {
                SlideType.PRESET -> {
                    PresetRenderer(
                        presetType = slide.presetType ?: PresetType.COSMIC_PARTICLES,
                        fpsLimit = settings.fpsLimit.targetFps,
                        currentFps = currentFps,
                        stressProfile = stressProfile,
                        onSelectStressProfile = onSelectStressProfile,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                SlideType.URL -> {
                    KioskWebView(
                        url = slide.url,
                        htmlContent = null,
                        useProxy = slide.useProxy,
                        gpuAcceleration = settings.gpuAcceleration,
                        isOnline = isOnline,
                        reloadNonce = reloadNonce,
                        localServerPort = localServerPort,
                        cacheManager = cacheManager,
                        onMenuGesture = onHiddenGesture,
                        onInteraction = onUserInteraction,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                SlideType.HTML5 -> {
                    KioskWebView(
                        url = "https://kiosk.local/widget/${slide.id}",
                        htmlContent = OfflineCacheManager.injectBaseAndGestureScript(
                            slide.htmlContent,
                            "https://kiosk.local/"
                        ),
                        useProxy = false,
                        gpuAcceleration = settings.gpuAcceleration,
                        isOnline = isOnline,
                        reloadNonce = reloadNonce,
                        localServerPort = localServerPort,
                        cacheManager = cacheManager,
                        onMenuGesture = onHiddenGesture,
                        onInteraction = onUserInteraction,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                SlideType.MEDIA -> {
                    KioskMediaPlayer(
                        mediaUrl = slide.mediaUrl,
                        reloadNonce = reloadNonce,
                        muted = settings.muted,
                        volume = settings.masterVolume,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Emergency Alert Banner (only shown if triggered via control panel or remote)
        if (alert.active && alert.message.isNotBlank()) {
            EmergencyAlertBanner(
                alert = alert,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        // Hidden Menu Entry Confirmation or PIN Gate
        when (menuGate) {
            MenuGateType.CONFIRM -> {
                MenuConfirmModal(
                    secondsLeft = gateTimeoutSec,
                    onCancel = onDismissGate,
                    onConfirm = onConfirmOpenMenu
                )
            }
            MenuGateType.PIN -> {
                PinGateModal(
                    secondsLeft = gateTimeoutSec,
                    error = pinError,
                    onCancel = onDismissGate,
                    onDigitInput = onResetGateTimeout,
                    onSubmitPin = onSubmitPin
                )
            }
            MenuGateType.NONE -> Unit
        }
    }
}

private class GestureInterceptLayout(
    context: Context,
    private val onMenuGesture: () -> Unit,
    private val onInteraction: () -> Unit
) : FrameLayout(context) {
    private val handler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var moved = false
    private var holdFired = false
    private val tapTimestamps = mutableListOf<Long>()

    private val holdRunnable = Runnable {
        if (!moved) {
            holdFired = true
            onMenuGesture()
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                onInteraction()
                downX = ev.x
                downY = ev.y
                downTime = System.currentTimeMillis()
                moved = false
                holdFired = false
                handler.removeCallbacks(holdRunnable)
                handler.postDelayed(holdRunnable, 1000L)
            }
            MotionEvent.ACTION_MOVE -> {
                if (kotlin.math.hypot((ev.x - downX).toDouble(), (ev.y - downY).toDouble()) > touchSlop * 2) {
                    moved = true
                    handler.removeCallbacks(holdRunnable)
                }
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(holdRunnable)
                val duration = System.currentTimeMillis() - downTime
                if (!holdFired && !moved && duration < 450L) {
                    val now = System.currentTimeMillis()
                    tapTimestamps.removeAll { now - it > 650L }
                    tapTimestamps.add(now)
                    if (tapTimestamps.size >= 3) {
                        tapTimestamps.clear()
                        onMenuGesture()
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(holdRunnable)
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun KioskWebView(
    url: String,
    htmlContent: String?,
    useProxy: Boolean,
    gpuAcceleration: Boolean,
    isOnline: Boolean,
    reloadNonce: Int,
    localServerPort: Int,
    cacheManager: OfflineCacheManager,
    onMenuGesture: () -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            val container = GestureInterceptLayout(context, onMenuGesture, onInteraction)
            val webView = WebView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(AndroidColor.BLACK)
                setLayerType(
                    if (gpuAcceleration) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_SOFTWARE,
                    null
                )
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    cacheMode = if (isOnline) WebSettings.LOAD_DEFAULT else WebSettings.LOAD_CACHE_ELSE_NETWORK
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onMenuGesture() {
                            mainHandler.post { onMenuGesture() }
                        }
                    },
                    "KioskBridge"
                )
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                        super.onPageFinished(view, loadedUrl)
                        view?.evaluateJavascript(OfflineCacheManager.KIOSK_GESTURE_JS, null)
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString() ?: return null
                        if (!isOnline) {
                            val cached = cacheManager.getCachedHtml(reqUrl)
                            if (cached != null) {
                                return WebResourceResponse(
                                    "text/html",
                                    "utf-8",
                                    ByteArrayInputStream(cached.toByteArray(Charsets.UTF_8))
                                )
                            }
                        }
                        return super.shouldInterceptRequest(view, request)
                    }
                }
            }
            webViewRef = webView
            container.addView(webView)
            container
        },
        update = { container ->
            val webView = container.getChildAt(0) as? WebView ?: return@AndroidView
            webView.setLayerType(
                if (gpuAcceleration) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_SOFTWARE,
                null
            )
            webView.settings.cacheMode =
                if (isOnline) WebSettings.LOAD_DEFAULT else WebSettings.LOAD_CACHE_ELSE_NETWORK

            val tagKey = "$url|$htmlContent|$useProxy|$reloadNonce|$isOnline"
            if (webView.tag != tagKey) {
                webView.tag = tagKey
                if (htmlContent != null) {
                    webView.loadDataWithBaseURL(url, htmlContent, "text/html", "UTF-8", null)
                } else {
                    val cached = cacheManager.getCachedHtml(url)
                    if (!isOnline && cached != null) {
                        webView.loadDataWithBaseURL(url, cached, "text/html", "UTF-8", url)
                    } else if (useProxy) {
                        val encoded = URLEncoder.encode(url, "UTF-8")
                        webView.loadUrl("http://127.0.0.1:$localServerPort/api/proxy?url=$encoded")
                    } else {
                        webView.loadUrl(url)
                    }
                }
            }
        }
    )
}

@Composable
private fun KioskMediaPlayer(
    mediaUrl: String,
    reloadNonce: Int,
    muted: Boolean,
    volume: Float,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        if (mediaUrl.isBlank()) {
            Text(
                text = "Медиапоток не указан",
                style = MaterialTheme.typography.titleLarge,
                color = TextSecondary
            )
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            val vol = if (muted) 0f else volume
                            mp.setVolume(vol, vol)
                            start()
                        }
                    }
                },
                update = { view ->
                    val tagKey = "$mediaUrl|$reloadNonce"
                    if (view.tag != tagKey) {
                        view.tag = tagKey
                        view.setVideoPath(mediaUrl)
                    }
                }
            )
        }
    }
}

@Composable
private fun EmergencyAlertBanner(
    alert: EmergencyAlert,
    modifier: Modifier = Modifier
) {
    val bgColor = when (alert.severity) {
        AlertSeverity.INFO -> Color(0xFF0E7490)
        AlertSeverity.WARNING -> Color(0xFFB45309)
        AlertSeverity.CRITICAL -> CrimsonAlert
    }
    val icon = when (alert.severity) {
        AlertSeverity.INFO -> Icons.Rounded.NotificationsActive
        AlertSeverity.WARNING -> Icons.Rounded.Warning
        AlertSeverity.CRITICAL -> Icons.Rounded.Warning
    }

    val infinite = rememberInfiniteTransition(label = "alert_marquee")
    val frac by infinite.animateFloat(
        initialValue = 1f,
        targetValue = -1f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "alert_scroll"
    )

    Surface(
        color = bgColor.copy(alpha = 0.96f),
        shadowElevation = 8.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = alert.severity.labelRu, tint = Color.White)
            if (alert.marquee) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .clipToBounds()
                ) {
                    val widthPx = constraints.maxWidth
                    Text(
                        text = "${alert.severity.labelRu.uppercase()}: ${alert.message}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.offset { IntOffset((frac * widthPx).toInt(), 0) }
                    )
                }
            } else {
                Text(
                    text = "${alert.severity.labelRu.uppercase()}: ${alert.message}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MenuConfirmModal(
    secondsLeft: Int,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = CyanPrimary,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "Открыть меню управления?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Автозакрытие через $secondsLeft сек бездействия",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gate_cancel_button")
                    ) {
                        Text("Отмена")
                    }
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPrimary,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gate_confirm_button")
                    ) {
                        Text("Войти")
                    }
                }
            }
        }
    }
}

@Composable
private fun PinGateModal(
    secondsLeft: Int,
    error: String?,
    onCancel: () -> Unit,
    onDigitInput: () -> Unit,
    onSubmitPin: (String) -> Unit
) {
    var entered by remember { mutableStateOf("") }

    LaunchedEffect(error) {
        if (error != null) entered = ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.76f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.widthIn(max = 380.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = CyanPrimary,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "Введите PIN-код",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Автозакрытие через $secondsLeft сек",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                // PIN Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    repeat(6) { idx ->
                        val filled = idx < entered.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(
                                    color = if (filled) CyanPrimary else SlateSurfaceHigh,
                                    shape = CircleShape
                                )
                        )
                    }
                }

                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrimsonAlert
                    )
                }

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                rows.forEach { rowDigits ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowDigits.forEach { digit ->
                            PinKeyButton(
                                label = digit,
                                onClick = {
                                    onDigitInput()
                                    if (entered.length < 6) entered += digit
                                }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SlateSurfaceHigh,
                        border = BorderStroke(1.dp, SlateBorder),
                        onClick = {
                            onDigitInput()
                            if (entered.isNotEmpty()) entered = entered.dropLast(1)
                        },
                        modifier = Modifier.size(68.dp, 54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = "Стереть",
                                tint = TextPrimary
                            )
                        }
                    }
                    PinKeyButton(
                        label = "0",
                        onClick = {
                            onDigitInput()
                            if (entered.length < 6) entered += "0"
                        }
                    )
                    Button(
                        onClick = { if (entered.length >= 4) onSubmitPin(entered) },
                        enabled = entered.length >= 4,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPrimary,
                            contentColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .size(68.dp, 54.dp)
                            .testTag("pin_submit_button")
                    ) {
                        Text("OK", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Закрыть")
                }
            }
        }
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SlateSurfaceHigh,
        border = BorderStroke(1.dp, SlateBorder),
        onClick = onClick,
        modifier = Modifier
            .size(68.dp, 54.dp)
            .testTag("pin_key_$label")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = TextPrimary
            )
        }
    }
}
