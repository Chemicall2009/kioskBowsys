package com.example.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.KioskRepository
import com.example.model.AlertSeverity
import com.example.model.DeviceRole
import com.example.model.FpsLimitMode
import com.example.model.KioskSettings
import com.example.model.KioskSlide
import com.example.model.OrientationMode
import com.example.model.PairedSlaveDevice
import com.example.model.ResolutionMode
import com.example.model.SlaveLiveStatus
import com.example.model.SoundscapeType
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import org.json.JSONObject
import kotlin.math.roundToInt

private enum class InspectorTab(val titleRu: String) {
    CONTROL("Экран и звук"),
    PLAYLIST("Плейлист"),
    SETTINGS("Настройки"),
    BENCHMARK("Тест и графика")
}

@Composable
fun SlaveInspectorDialog(
    device: PairedSlaveDevice,
    status: SlaveLiveStatus?,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onSendCommand: (String, JSONObject) -> Unit
) {
    var selectedTab by remember { mutableStateOf(InspectorTab.CONTROL) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = SlateSurface,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .heightIn(max = 720.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = device.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = CyanPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val isOnline = status?.online == true
                        Text(
                            text = if (isOnline) {
                                "${device.baseUrl} • В сети (${status?.currentFps ?: 0} FPS)"
                            } else {
                                "${device.baseUrl} • Не в сети"
                            },
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) EmeraldOk else AmberWarn
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = TextSecondary)
                    }
                }

                ScrollableTabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    containerColor = SlateSurfaceHigh,
                    contentColor = CyanPrimary,
                    edgePadding = 8.dp
                ) {
                    InspectorTab.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            text = { Text(tab.titleRu, maxLines = 1) },
                            modifier = Modifier.testTag("inspector_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider(color = SlateBorder)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedTab) {
                        InspectorTab.CONTROL -> InspectorControlSection(
                            status = status,
                            onSendCommand = onSendCommand
                        )
                        InspectorTab.PLAYLIST -> InspectorPlaylistSection(
                            status = status,
                            onSendCommand = onSendCommand
                        )
                        InspectorTab.SETTINGS -> InspectorSettingsSection(
                            device = device,
                            status = status,
                            onRename = onRename,
                            onSendCommand = onSendCommand
                        )
                        InspectorTab.BENCHMARK -> InspectorBenchmarkSection(
                            device = device,
                            status = status,
                            onSendCommand = onSendCommand
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorControlSection(
    status: SlaveLiveStatus?,
    onSendCommand: (String, JSONObject) -> Unit
) {
    var quickUrl by remember { mutableStateOf("http://192.168.2.20:3000/tv/1/") }
    var volumeDraft by remember(status?.masterVolume) {
        mutableStateOf(status?.masterVolume ?: 0.7f)
    }
    var alertText by remember { mutableStateOf("") }
    var alertSev by remember { mutableStateOf(AlertSeverity.INFO) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = { onSendCommand("enterKiosk", JSONObject()) },
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk, contentColor = ObsidianBg),
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("inspector_enter_kiosk_button")
        ) {
            Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(5.dp))
            Text("В киоск", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
            onClick = { onSendCommand("showQrScreen", JSONObject()) },
            border = BorderStroke(1.dp, SlateBorder),
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("inspector_show_qr_button")
        ) {
            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(5.dp))
            Text("QR-код", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = { onSendCommand("prev", JSONObject()) },
            border = BorderStroke(1.dp, SlateBorder),
            contentPadding = PaddingValues(horizontal = 6.dp),
            modifier = Modifier.weight(1f).height(46.dp)
        ) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(3.dp))
            Text("Назад", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
            onClick = { onSendCommand("reload", JSONObject()) },
            border = BorderStroke(1.dp, SlateBorder),
            contentPadding = PaddingValues(horizontal = 6.dp),
            modifier = Modifier.weight(1f).height(46.dp)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(3.dp))
            Text("Сброс", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
            onClick = { onSendCommand("next", JSONObject()) },
            border = BorderStroke(1.dp, SlateBorder),
            contentPadding = PaddingValues(horizontal = 6.dp),
            modifier = Modifier.weight(1f).height(46.dp)
        ) {
            Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(3.dp))
            Text("Далее", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    OutlinedTextField(
        value = quickUrl,
        onValueChange = { quickUrl = it },
        label = { Text("Быстрый запуск URL на слейве") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        onClick = {
            if (quickUrl.isNotBlank()) {
                onSendCommand("launchUrl", JSONObject().put("url", quickUrl).put("useProxy", true))
            }
        },
        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Открыть URL прямо сейчас", maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

    HorizontalDivider(color = SlateBorder)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Громкость: ${(volumeDraft * 100).roundToInt()}%",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(
            onClick = { onSendCommand("toggleMute", JSONObject()) },
            border = BorderStroke(1.dp, SlateBorder),
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier.height(44.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (status?.muted == true) "Вкл. звук" else "Без звука", maxLines = 1)
        }
    }
    Slider(
        value = volumeDraft,
        onValueChange = { volumeDraft = it },
        onValueChangeFinished = {
            onSendCommand("setVolume", JSONObject().put("volume", volumeDraft.toDouble()))
        }
    )

    Text("Звуковой фон слайда", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SoundscapeType.entries.forEach { sc ->
            FilterChip(
                selected = false,
                onClick = { onSendCommand("setSoundscape", JSONObject().put("soundscape", sc.name)) },
                label = { Text(sc.labelRu) }
            )
        }
    }

    HorizontalDivider(color = SlateBorder)

    OutlinedTextField(
        value = alertText,
        onValueChange = { alertText = it },
        label = { Text("Экстренный баннер на экране слейва") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AlertSeverity.entries.forEach { sev ->
            FilterChip(
                selected = alertSev == sev,
                onClick = { alertSev = sev },
                label = { Text(sev.labelRu) }
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = {
                if (alertText.isNotBlank()) {
                    onSendCommand(
                        "triggerAlert",
                        JSONObject()
                            .put("message", alertText)
                            .put("severity", alertSev.name)
                            .put("marquee", true)
                    )
                }
            },
            enabled = alertText.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = AmberWarn, contentColor = ObsidianBg),
            modifier = Modifier.weight(1f).height(46.dp)
        ) {
            Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Показать")
        }
        OutlinedButton(
            onClick = { onSendCommand("clearAlert", JSONObject()) },
            border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
            modifier = Modifier.weight(1f).height(46.dp)
        ) {
            Text("Снять", color = CrimsonAlert)
        }
    }
}

@Composable
private fun InspectorPlaylistSection(
    status: SlaveLiveStatus?,
    onSendCommand: (String, JSONObject) -> Unit
) {
    var showAddModal by remember { mutableStateOf(false) }
    var editingSlide by remember { mutableStateOf<KioskSlide?>(null) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = { showAddModal = true },
            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("inspector_add_slide_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(5.dp))
            Text("Новый слайд", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
            onClick = { onSendCommand("precacheAll", JSONObject()) },
            border = BorderStroke(1.dp, SlateBorder),
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
        ) {
            Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = EmeraldOk, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(5.dp))
            Text("Кэш (${status?.cacheCount ?: 0})", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    if (status == null || !status.online) {
        Text(
            text = "Плейлист недоступен: слейв не в сети.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    } else if (status.slides.isEmpty()) {
        Text(
            text = "Плейлист слейва пуст.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    } else {
        status.slides.forEachIndexed { idx, s ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateSurfaceHigh,
                border = BorderStroke(1.dp, if (idx == status.activeIndex) CyanPrimary else SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. ${s.title}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (s.enabled) TextPrimary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (s.url.isNotBlank()) {
                                Text(
                                    text = s.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Switch(
                            checked = s.enabled,
                            onCheckedChange = {
                                onSendCommand("toggleSlideEnabled", JSONObject().put("id", s.id))
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${s.type.labelRu} • ${s.durationSec} с • ${if (s.enabled) "Активен" else "Отключён"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (s.enabled) EmeraldOk else AmberWarn,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row {
                            IconButton(onClick = { onSendCommand("playSlide", JSONObject().put("id", s.id)) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Включить", tint = CyanPrimary)
                            }
                            IconButton(onClick = { editingSlide = s }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Изменить", tint = TextPrimary)
                            }
                            IconButton(onClick = { onSendCommand("deleteSlide", JSONObject().put("id", s.id)) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Удалить", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    OutlinedButton(
        onClick = { onSendCommand("clearCache", JSONObject()) },
        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Text("Очистить офлайн-кэш слейва", color = CrimsonAlert, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

    if (showAddModal) {
        SlideEditorModal(
            initialSlide = null,
            onDismiss = { showAddModal = false },
            onSave = { slide ->
                showAddModal = false
                onSendCommand("addSlide", JSONObject().put("slide", KioskRepository.serializeSlide(slide)))
            }
        )
    }

    editingSlide?.let { target ->
        SlideEditorModal(
            initialSlide = target,
            onDismiss = { editingSlide = null },
            onSave = { updated ->
                editingSlide = null
                onSendCommand("updateSlide", JSONObject().put("slide", KioskRepository.serializeSlide(updated)))
            }
        )
    }
}

@Composable
private fun InspectorSettingsSection(
    device: PairedSlaveDevice,
    status: SlaveLiveStatus?,
    onRename: (String) -> Unit,
    onSendCommand: (String, JSONObject) -> Unit
) {
    val remoteSettings = status?.settings
    var loadedFromRemote by remember(device.id) { mutableStateOf(false) }

    var deviceName by remember(device.id) { mutableStateOf(device.name) }
    var autoStart by remember(device.id) { mutableStateOf(remoteSettings?.autoStart ?: true) }
    var autoStartDelay by remember(device.id) { mutableIntStateOf(remoteSettings?.autoStartDelaySec ?: 3) }
    var gpuAccel by remember(device.id) { mutableStateOf(remoteSettings?.gpuAcceleration ?: true) }
    var fpsLimit by remember(device.id) { mutableStateOf(remoteSettings?.fpsLimit ?: FpsLimitMode.FPS_60) }
    var memResetMin by remember(device.id) { mutableIntStateOf(remoteSettings?.memoryResetMinutes ?: 45) }
    var orientation by remember(device.id) { mutableStateOf(remoteSettings?.orientation ?: OrientationMode.AUTO) }
    var resolution by remember(device.id) { mutableStateOf(remoteSettings?.resolution ?: ResolutionMode.FILL) }
    var pinEnabled by remember(device.id) { mutableStateOf(remoteSettings?.pinEnabled ?: false) }
    var pinCode by remember(device.id) { mutableStateOf(remoteSettings?.pinCode ?: "0000") }
    var saveSubmitted by remember(device.id) { mutableStateOf(false) }

    LaunchedEffect(status?.online) {
        if (!loadedFromRemote && status?.online == true) {
            val s = status.settings
            deviceName = s.deviceName.ifBlank { device.name }
            autoStart = s.autoStart
            autoStartDelay = s.autoStartDelaySec
            gpuAccel = s.gpuAcceleration
            fpsLimit = s.fpsLimit
            memResetMin = s.memoryResetMinutes
            orientation = s.orientation
            resolution = s.resolution
            pinEnabled = s.pinEnabled
            pinCode = s.pinCode
            loadedFromRemote = true
        }
    }

    OutlinedTextField(
        value = deviceName,
        onValueChange = { deviceName = it },
        label = { Text("Имя киоск-устройства") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Автозапуск киоск-экрана",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(checked = autoStart, onCheckedChange = { autoStart = it })
    }
    if (autoStart) {
        Text("Задержка автозапуска: $autoStartDelay сек", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = autoStartDelay.toFloat(),
            onValueChange = { autoStartDelay = it.roundToInt().coerceIn(1, 30) },
            valueRange = 1f..15f
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Аппаратное ускорение GPU",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(checked = gpuAccel, onCheckedChange = { gpuAccel = it })
    }

    Text("Целевой лимит FPS", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FpsLimitMode.entries.forEach { mode ->
            FilterChip(
                selected = fpsLimit == mode,
                onClick = { fpsLimit = mode },
                label = { Text(mode.labelRu) }
            )
        }
    }

    Text("Авто-сброс памяти каждые: $memResetMin мин", style = MaterialTheme.typography.labelLarge)
    Slider(
        value = memResetMin.toFloat(),
        onValueChange = { memResetMin = it.roundToInt().coerceIn(5, 180) },
        valueRange = 5f..180f
    )

    Text("Ориентация экрана", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OrientationMode.entries.forEach { mode ->
            FilterChip(
                selected = orientation == mode,
                onClick = { orientation = mode },
                label = { Text(mode.labelRu) }
            )
        }
    }

    Text("Разрешение рендера", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ResolutionMode.entries.forEach { mode ->
            FilterChip(
                selected = resolution == mode,
                onClick = { resolution = mode },
                label = { Text(mode.labelRu) }
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Защита выхода PIN-кодом",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(checked = pinEnabled, onCheckedChange = { pinEnabled = it })
    }
    if (pinEnabled) {
        OutlinedTextField(
            value = pinCode,
            onValueChange = { v -> pinCode = v.filter { it.isDigit() }.take(6) },
            label = { Text("PIN-код (4–6 цифр)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (status?.online == true) {
        val persisted = status.settings
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (saveSubmitted) EmeraldOk.copy(alpha = 0.14f) else SlateSurfaceHigh,
            border = BorderStroke(
                1.dp,
                if (saveSubmitted) EmeraldOk.copy(alpha = 0.6f) else SlateBorder
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = buildString {
                    append(if (saveSubmitted) "Сохранено на слейве: " else "Текущее на слейве: ")
                    append(if (persisted.autoStart) "автозапуск Вкл (${persisted.autoStartDelaySec}с)" else "автозапуск Выкл")
                    append(" • ${persisted.fpsLimit.labelRu}")
                    append(" • PIN ${if (persisted.pinEnabled) "Вкл" else "Выкл"}")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (saveSubmitted) EmeraldOk else TextSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }

    Button(
        onClick = {
            val cleanName = deviceName.trim().ifBlank { device.name }
            val validPin = pinCode.filter { it.isDigit() }.take(6).let {
                if (it.length >= 4) it else "0000"
            }
            pinCode = validPin
            onRename(cleanName)
            val base = remoteSettings ?: KioskSettings()
            val payloadSettings = base.copy(
                deviceName = cleanName,
                autoStart = autoStart,
                autoStartDelaySec = autoStartDelay,
                gpuAcceleration = gpuAccel,
                fpsLimit = fpsLimit,
                memoryResetMinutes = memResetMin,
                orientation = orientation,
                resolution = resolution,
                pinEnabled = pinEnabled,
                pinCode = validPin,
                deviceRole = DeviceRole.SLAVE
            )
            saveSubmitted = true
            onSendCommand(
                "updateSettings",
                JSONObject().put("settings", KioskRepository.serializeSettings(payloadSettings))
            )
        },
        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("inspector_save_settings_button")
    ) {
        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Применить настройки на слейв", maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
