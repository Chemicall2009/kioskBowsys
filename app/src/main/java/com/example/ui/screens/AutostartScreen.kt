package com.example.ui.screens

import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@Composable
fun BowSysProLogo(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(92.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0F2942), Color(0xFF091322)))),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            drawCircle(brush = Brush.radialGradient(listOf(CyanPrimary.copy(alpha = 0.35f), Color.Transparent), center = Offset(w * 0.5f, h * 0.5f), radius = w * 0.48f), radius = w * 0.48f, center = Offset(w * 0.5f, h * 0.5f))
            val bc = Offset(w * 0.44f, h * 0.56f); val br = w * 0.27f
            drawCircle(brush = Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF1D4ED8))), radius = br, center = bc)
            drawCircle(Color(0xFF060D18), radius = w * 0.032f, center = Offset(w * 0.38f, h * 0.48f))
            drawCircle(Color(0xFF060D18), radius = w * 0.032f, center = Offset(w * 0.47f, h * 0.46f))
            drawCircle(Color(0xFF060D18), radius = w * 0.035f, center = Offset(w * 0.43f, h * 0.56f))
            drawCircle(Color(0xFFF8FAFC), radius = w * 0.065f, center = Offset(w * 0.72f, h * 0.30f))
            drawCircle(Color(0xFFF8FAFC), radius = w * 0.095f, center = Offset(w * 0.72f, h * 0.55f))
            drawLine(Color(0xFFEF4444), start = Offset(w * 0.66f, h * 0.39f), end = Offset(w * 0.78f, h * 0.39f), strokeWidth = 5f)
        }
    }
}

@Composable
fun AutostartScreen(
    deviceName: String, baseUrl: String, secondsRemaining: Int,
    onOpenSettings: () -> Unit, onOpenQrPairing: () -> Unit,
    onSwitchToMaster: () -> Unit, onLaunchNow: () -> Unit
) {
    val ctx = LocalContext.current
    val isTv = remember(ctx) {
        val ui = ctx.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        ui == Configuration.UI_MODE_TYPE_TELEVISION || ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }

    Box(modifier = Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF10253E), ObsidianBg))).safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(28.dp), color = SlateSurface.copy(alpha = 0.96f), border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.35f)), modifier = Modifier.widthIn(max = 560.dp)) {
            Column(modifier = Modifier.padding(horizontal = 32.dp, vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BowSysProLogo()

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("БоуСис Про", fontWeight = FontWeight.Black, fontSize = 32.sp, letterSpacing = 0.5.sp, color = TextPrimary)
                    Surface(shape = RoundedCornerShape(8.dp), color = CyanPrimary.copy(alpha = 0.16f), border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.5f))) {
                        Text("2026", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = CyanPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }

                Surface(shape = CircleShape, color = EmeraldOk.copy(alpha = 0.14f), border = BorderStroke(1.dp, EmeraldOk.copy(alpha = 0.45f))) {
                    Text("SLAVE ЭКРАН • $deviceName • $baseUrl", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelMedium, color = EmeraldOk, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp))
                }

                Spacer(Modifier.height(2.dp))
                Text("Автоматический запуск табло дорожки через", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center)
                Text("$secondsRemaining", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Black, fontSize = 52.sp, color = CyanPrimary)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!isTv) {
                        OutlinedButton(onClick = onOpenSettings, border = BorderStroke(1.dp, SlateBorder), contentPadding = PaddingValues(horizontal = 10.dp), modifier = Modifier.weight(1f).height(48.dp).testTag("autostart_settings_button")) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Настройки", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        OutlinedButton(onClick = onOpenQrPairing, border = BorderStroke(1.dp, SlateBorder), contentPadding = PaddingValues(horizontal = 10.dp), modifier = Modifier.weight(1f).height(48.dp).testTag("autostart_qr_button")) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("QR Слейва", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Button(onClick = onLaunchNow, colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg), contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.weight(1.3f).height(48.dp).testTag("autostart_launch_button")) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Запустить табло", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                if (!isTv) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onOpenQrPairing, border = BorderStroke(1.dp, SlateBorder), contentPadding = PaddingValues(horizontal = 10.dp), modifier = Modifier.weight(1f).height(44.dp)) { Text("QR Слейва", maxLines = 1) }
                        OutlinedButton(onClick = onSwitchToMaster, border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.6f)), contentPadding = PaddingValues(horizontal = 10.dp), modifier = Modifier.weight(1f).height(44.dp)) { Text("Режим Мастер", color = CyanPrimary, maxLines = 1) }
                    }
                }

                HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("© 2026 БоуСис Про • Автор: Гасанов Эльбрус", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = TextPrimary.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                    Text("chemicall2009@gmail.com", fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.labelSmall, color = CyanPrimary.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                }
            }
        }
    }
}
