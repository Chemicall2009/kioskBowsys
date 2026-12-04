package com.example.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DeviceRole
import com.example.qr.QrUtils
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

@Composable
fun SlavePairingTab(
    state: KioskUiState,
    onSelectRole: (DeviceRole) -> Unit,
    onUpdateDeviceName: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var nameDraft by remember(state.settings.deviceName) { mutableStateOf(state.settings.deviceName) }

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
        QrUtils.generateQrBitmap(pairUri, sizePx = 560)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Role switcher card
        item {
            SectionCard(title = "Режим работы устройства") {
                Text(
                    text = "Выберите роль этого устройства в сети: Слейв транслирует контент и выдаёт QR-код, Мастер управляет группой слейв-экранов.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeviceRole.entries.forEach { role ->
                        val selected = state.settings.deviceRole == role
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) CyanPrimary.copy(alpha = 0.14f) else SlateSurfaceHigh,
                            border = BorderStroke(1.dp, if (selected) CyanPrimary else SlateBorder),
                            onClick = { onSelectRole(role) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("role_option_${role.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (role == DeviceRole.SLAVE) Icons.Rounded.Tv else Icons.Rounded.Devices,
                                    contentDescription = null,
                                    tint = if (selected) CyanPrimary else TextSecondary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = role.labelRu,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) CyanPrimary else TextPrimary
                                    )
                                    Text(
                                        text = role.subtitleRu,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Активно",
                                        tint = CyanPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Device Identity
        item {
            SectionCard(title = "Идентификация устройства") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Название экрана") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("slave_device_name_input")
                    )
                    Button(
                        onClick = {
                            if (nameDraft.isNotBlank()) {
                                onUpdateDeviceName(nameDraft.trim())
                                onShowMessage("Имя устройства сохранено")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPrimary,
                            contentColor = ObsidianBg
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Сохранить", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "ID: ${state.settings.deviceId} • Токен: ${state.settings.pairToken}",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }

        // Slave QR Pairing Card
        item {
            SectionCard(title = "QR-код для подключения к Мастеру") {
                if (state.settings.deviceRole != DeviceRole.SLAVE) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SlateSurfaceHigh,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Сейчас устройство работает в режиме «Мастер». Переключитесь в «Слейв», чтобы этот экран принимал команды.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(230.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap,
                                contentDescription = "QR-код подключения слейв-устройства",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("slave_qr_image")
                            )
                        } else {
                            Icon(
                                Icons.Rounded.QrCode2,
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
                        text = "Откройте приложение на другом устройстве в режиме «Мастер», нажмите «Сканировать QR слейва» и наведите камеру на этот код.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(state.baseUrl))
                                onShowMessage("Адрес скопирован: ${state.baseUrl}")
                            },
                            border = BorderStroke(1.dp, SlateBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_slave_url_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Копир. IP", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(pairUri))
                                onShowMessage("Код подключения скопирован")
                            },
                            border = BorderStroke(1.dp, SlateBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_slave_uri_button")
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Код пары", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Connected Masters indicator
        item {
            SectionCard(title = "Подключённые Мастер-контроллеры") {
                if (state.connectedMasters.isEmpty()) {
                    Text(
                        text = "Пока нет подключений от Мастер-устройств. После сканирования QR-кода подключённый Мастер появится здесь.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.connectedMasters.forEach { master ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SlateSurfaceHigh,
                                border = BorderStroke(1.dp, EmeraldOk.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldOk)
                                    Text(
                                        text = master,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
