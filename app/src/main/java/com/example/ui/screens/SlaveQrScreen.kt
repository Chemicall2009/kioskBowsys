package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.qr.QrUtils
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.KioskUiState

/**
 * Clean, minimal Slave standby screen showing only the pairing QR code,
 * LAN discoverability status, and quick actions to start playback or switch to Master.
 * Full configuration and control happen from the Master device.
 */
@Composable
fun SlaveQrScreen(
    state: KioskUiState,
    onStartPlayback: () -> Unit,
    onSwitchToMaster: () -> Unit
) {
    val pairUri = remember(
        state.baseUrl,
        state.settings.deviceId,
        state.settings.deviceName,
        state.settings.pairToken
    ) {
        QrUtils.buildSlavePairUri(
            baseUrl = state.baseUrl,
            deviceId = state.settings.deviceId,
            deviceName = state.settings.deviceName,
            token = state.settings.pairToken
        )
    }

    val qrBitmap = remember(pairUri) {
        QrUtils.generateQrBitmap(pairUri, sizePx = 620)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(SlateSurfaceHigh, ObsidianBg)
                )
            )
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = SlateSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SlateSurfaceHigh,
                    border = BorderStroke(
                        1.dp,
                        if (state.isOnline) EmeraldOk.copy(alpha = 0.6f) else AmberWarn.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = if (state.isOnline) EmeraldOk else AmberWarn,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (state.isOnline) "Слейв в сети • доступен для поиска" else "Локальный режим (нет Wi-Fi)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.isOnline) EmeraldOk else AmberWarn
                        )
                    }
                }

                Text(
                    text = state.settings.deviceName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Отсканируйте QR-код или найдите это устройство из режима «Мастер» в локальной сети. Вся настройка и управление выполняются с Мастера.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                // Main Scannable QR Code
                Box(
                    modifier = Modifier
                        .size(256.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White)
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "QR-код подключения Слейва",
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("slave_standby_qr")
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = ObsidianBg,
                            modifier = Modifier.size(96.dp)
                        )
                    }
                }

                Text(
                    text = state.baseUrl,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = CyanPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "ID: ${state.settings.deviceId} • Слайдов: ${state.slides.count { it.enabled }}",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )

                if (state.connectedMasters.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldOk.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, EmeraldOk.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldOk)
                            Text(
                                text = "Мастер подключён: ${state.connectedMasters.first()}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EmeraldOk
                            )
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                Button(
                    onClick = onStartPlayback,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPrimary,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("slave_start_playback_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Запустить экран")
                }

                val ctx = androidx.compose.ui.platform.LocalContext.current
                val isTv = remember(ctx) {
                    val ui = ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK
                    ui == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION ||
                        ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
                }
                if (!isTv) {
                    OutlinedButton(
                        onClick = onSwitchToMaster,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("slave_switch_to_master_button")
                    ) {
                        Icon(Icons.Rounded.Devices, contentDescription = null, tint = CyanPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Переключить в режим Мастер")
                    }
                }
            }
        }
    }
}
