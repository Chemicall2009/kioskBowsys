package com.example.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AlertSeverity
import com.example.model.BenchmarkProfiles
import com.example.model.DiscoveredSlaveDevice
import com.example.model.PairedSlaveDevice
import com.example.model.SlaveLiveStatus
import com.example.ui.components.QrScannerDialog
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
import com.example.viewmodel.KioskUiState
import org.json.JSONObject

@Composable
fun MasterFleetTab(
    state: KioskUiState,
    onDiscoverLan: () -> Unit,
    onConnectDiscoveredSlave: (DiscoveredSlaveDevice) -> Unit,
    onConnectAllDiscovered: () -> Unit,
    onAddSlavePayload: (String, String) -> Unit,
    onRemoveSlave: (String) -> Unit,
    onRenameSlave: (String, String) -> Unit,
    onToggleBroadcastSelection: (String) -> Unit,
    onSelectAllBroadcast: (Boolean) -> Unit,
    onRefreshAll: () -> Unit,
    onSendCommandToSlave: (String, String, JSONObject) -> Unit,
    onBroadcastCommand: (String, JSONObject) -> Unit,
    onSyncPlaylistToSelected: () -> Unit
) {
    var showQrScanner by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var inspectingSlaveId by remember { mutableStateOf<String?>(null) }

    var broadcastUrl by remember { mutableStateOf("http://192.168.2.20:3000/tv/1/") }
    var broadcastAlertMsg by remember { mutableStateOf("") }
    var broadcastAlertSev by remember { mutableStateOf(AlertSeverity.INFO) }

    val selectedCount = state.pairedSlaves.count { it.selectedForBroadcast }
    val onlineCount = state.pairedSlaves.count { state.slaveStatuses[it.id]?.online == true }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Connect Slaves Header Card
        item {
            SectionCard(title = "Подключение Слейв-устройств") {
                Text(
                    text = "Подключено устройств: ${state.pairedSlaves.size} • В сети: $onlineCount • Выбрано: $selectedCount",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = onDiscoverLan,
                    enabled = !state.isDiscoveringSlaves,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldOk,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("master_discover_lan_button")
                ) {
                    if (state.isDiscoveringSlaves) {
                        CircularProgressIndicator(
                            color = ObsidianBg,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Поиск в локальной сети...")
                    } else {
                        Icon(Icons.Rounded.Radar, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Найти Слейвы в сети")
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showQrScanner = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPrimary,
                            contentColor = ObsidianBg
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("master_scan_qr_button")
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Скан QR", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = { showManualDialog = true },
                        border = BorderStroke(1.dp, SlateBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("master_add_manual_button")
                    ) {
                        Icon(Icons.Rounded.AddLink, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("По IP / URL", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(
                            onClick = { onSelectAllBroadcast(true) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Выбрать все", color = CyanPrimary, maxLines = 1)
                        }
                        TextButton(
                            onClick = { onSelectAllBroadcast(false) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Снять", color = TextSecondary, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onRefreshAll,
                        border = BorderStroke(1.dp, SlateBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Опрос", maxLines = 1)
                    }
                }
            }
        }

        // Discovered Slaves in LAN
        if (state.discoveredSlaves.isNotEmpty()) {
            item {
                SectionCard(title = "Найдены в локальной сети (${state.discoveredSlaves.size})") {
                    val pairedUrls = remember(state.pairedSlaves) {
                        state.pairedSlaves.map { it.baseUrl.trimEnd('/').lowercase() }.toSet()
                    }
                    state.discoveredSlaves.forEach { dev ->
                        val alreadyPaired = dev.baseUrl.trimEnd('/').lowercase() in pairedUrls
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateSurfaceHigh,
                            border = BorderStroke(1.dp, if (alreadyPaired) EmeraldOk.copy(alpha = 0.5f) else CyanPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dev.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${dev.baseUrl} • ${dev.currentFps} FPS",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Слайд: ${dev.activeSlideTitle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (alreadyPaired) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldOk, modifier = Modifier.size(18.dp))
                                        Text("В списке", style = MaterialTheme.typography.labelMedium, color = EmeraldOk, maxLines = 1)
                                    }
                                } else {
                                    Button(
                                        onClick = { onConnectDiscoveredSlave(dev) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Text("Добавить", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    if (state.discoveredSlaves.size > 1) {
                        Button(
                            onClick = onConnectAllDiscovered,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk, contentColor = ObsidianBg),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Подключить все найденные (${state.discoveredSlaves.size})")
                        }
                    }
                }
            }
        }

        // Paired Slaves List
        if (state.pairedSlaves.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SlateSurface,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Devices,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Нет подключённых слейвов",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Нажмите «Найти Слейвы в сети», отсканируйте QR-код со слейв-устройства или введите его IP-адрес вручную.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(state.pairedSlaves, key = { it.id }) { slave ->
                val status = state.slaveStatuses[slave.id]
                SlaveDeviceCard(
                    device = slave,
                    status = status,
                    onToggleSelect = { onToggleBroadcastSelection(slave.id) },
                    onPrev = { onSendCommandToSlave(slave.id, "prev", JSONObject()) },
                    onReload = { onSendCommandToSlave(slave.id, "reload", JSONObject()) },
                    onNext = { onSendCommandToSlave(slave.id, "next", JSONObject()) },
                    onFullscreen = { onSendCommandToSlave(slave.id, "enterKiosk", JSONObject()) },
                    onInspect = { inspectingSlaveId = slave.id },
                    onDelete = { onRemoveSlave(slave.id) }
                )
            }
        }

        // Broadcast Controls for Selected Slaves
        if (state.pairedSlaves.isNotEmpty()) {
            item {
                SectionCard(title = "Групповое управление ($selectedCount устр.)") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onBroadcastCommand("prev", JSONObject()) },
                            border = BorderStroke(1.dp, SlateBorder),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Назад", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onBroadcastCommand("reload", JSONObject()) },
                            border = BorderStroke(1.dp, SlateBorder),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Сброс", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onBroadcastCommand("next", JSONObject()) },
                            border = BorderStroke(1.dp, SlateBorder),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Далее", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onBroadcastCommand("enterKiosk", JSONObject()) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldOk,
                                contentColor = ObsidianBg
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("В киоск", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = onSyncPlaylistToSelected,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanPrimary,
                                contentColor = ObsidianBg
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("master_sync_playlist_button")
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Плейлист ⇄", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            onBroadcastCommand("startRemoteBenchmark", JSONObject().put("auto", true))
                        },
                        border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("master_broadcast_benchmark_button")
                    ) {
                        Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Тест FPS на выбранных", color = CyanPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = broadcastUrl,
                        onValueChange = { broadcastUrl = it },
                        label = { Text("Запустить URL на выбранных слейвах") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (broadcastUrl.isNotBlank()) {
                                onBroadcastCommand(
                                    "launchUrl",
                                    JSONObject().put("url", broadcastUrl).put("useProxy", true)
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPrimary,
                            contentColor = ObsidianBg
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Открыть URL на выбранных", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onBroadcastCommand("toggleMute", JSONObject()) },
                            border = BorderStroke(1.dp, SlateBorder),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Звук / Mute", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onBroadcastCommand("clearAlert", JSONObject()) },
                            border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Text("Снять баннер", color = CrimsonAlert, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = broadcastAlertMsg,
                        onValueChange = { broadcastAlertMsg = it },
                        label = { Text("Оповещение на выбранные экраны") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AlertSeverity.entries.forEach { sev ->
                            FilterChip(
                                selected = broadcastAlertSev == sev,
                                onClick = { broadcastAlertSev = sev },
                                label = { Text(sev.labelRu) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            if (broadcastAlertMsg.isNotBlank()) {
                                onBroadcastCommand(
                                    "triggerAlert",
                                    JSONObject()
                                        .put("message", broadcastAlertMsg)
                                        .put("severity", broadcastAlertSev.name)
                                        .put("marquee", true)
                                )
                            }
                        },
                        enabled = broadcastAlertMsg.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberWarn,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Отправить оповещение на выбранные")
                    }
                }
            }
        }
    }

    if (showQrScanner) {
        QrScannerDialog(
            onDismiss = { showQrScanner = false },
            onQrDecoded = { payload ->
                showQrScanner = false
                onAddSlavePayload(payload, "")
            }
        )
    }

    if (showManualDialog) {
        AddSlaveManualDialog(
            onDismiss = { showManualDialog = false },
            onAdd = { url, name ->
                showManualDialog = false
                onAddSlavePayload(url, name)
            }
        )
    }

    inspectingSlaveId?.let { id ->
        val device = state.pairedSlaves.firstOrNull { it.id == id }
        val status = state.slaveStatuses[id]
        if (device != null) {
            SlaveInspectorDialog(
                device = device,
                status = status,
                onDismiss = { inspectingSlaveId = null },
                onRename = { newName -> onRenameSlave(device.id, newName) },
                onSendCommand = { action, extra -> onSendCommandToSlave(device.id, action, extra) }
            )
        }
    }
}

@Composable
private fun SlaveDeviceCard(
    device: PairedSlaveDevice,
    status: SlaveLiveStatus?,
    onToggleSelect: () -> Unit,
    onPrev: () -> Unit,
    onReload: () -> Unit,
    onNext: () -> Unit,
    onFullscreen: () -> Unit,
    onInspect: () -> Unit,
    onDelete: () -> Unit
) {
    val isOnline = status?.online == true

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateSurface,
        border = BorderStroke(
            1.dp,
            if (isOnline) EmeraldOk.copy(alpha = 0.5f) else SlateBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("slave_card_${device.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(
                    checked = device.selectedForBroadcast,
                    onCheckedChange = { onToggleSelect() },
                    colors = CheckboxDefaults.colors(checkedColor = CyanPrimary)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = device.baseUrl,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = (if (isOnline) EmeraldOk else AmberWarn).copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, if (isOnline) EmeraldOk else AmberWarn)
                ) {
                    Text(
                        text = if (isOnline) "В сети • ${status?.currentFps ?: 0} FPS" else "Недоступен",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOnline) EmeraldOk else AmberWarn,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (isOnline && status != null) {
                Text(
                    text = "Активный слайд: ${status.activeSlideTitle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CyanPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val s = status.settings
                Text(
                    text = if (s.autoStart) {
                        "Автозапуск: Вкл (${s.autoStartDelaySec}с) • Ур.${s.selectedBenchmarkLevel} • ${s.fpsLimit.labelRu}"
                    } else {
                        "Автозапуск: Выкл • Ур.${s.selectedBenchmarkLevel} • ${s.fpsLimit.labelRu}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (s.autoStart) EmeraldOk else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val bench = status.benchmarkReport
                if (bench.isRunning) {
                    Text(
                        text = "Идёт тест производительности: этап ${bench.autoProgressStage}/6 • ${bench.liveFps} FPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberWarn
                    )
                } else if (bench.recommendedCeilingLevel != null) {
                    val recProf = BenchmarkProfiles.firstOrNull { it.level == bench.recommendedCeilingLevel }
                    Text(
                        text = "Отчёт теста: рекомендуется Ур.${bench.recommendedCeilingLevel} (${recProf?.shortTitle ?: ""})",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldOk
                    )
                }
            } else if (status?.errorMessage != null) {
                Text(
                    text = "Статус: ${status.errorMessage}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onPrev) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Предыдущий", tint = TextPrimary)
                    }
                    IconButton(onClick = onReload) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Перезагрузить", tint = TextPrimary)
                    }
                    IconButton(onClick = onNext) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Следующий", tint = TextPrimary)
                    }
                    IconButton(onClick = onFullscreen) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = "Киоск-режим", tint = EmeraldOk)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Удалить", tint = CrimsonAlert)
                }
            }

            OutlinedButton(
                onClick = onInspect,
                border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("slave_inspect_button_${device.id}")
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Настройка, плейлист и тест FPS", color = CyanPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun AddSlaveManualDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit
) {
    var url by remember { mutableStateOf("http://192.168.2.20:3000") }
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = { Text("Добавить Слейв вручную", color = CyanPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Адрес слейв-устройства (IP:порт)") },
                    placeholder = { Text("http://192.168.2.20:3000") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_slave_url_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название (необязательно)") },
                    placeholder = { Text("Экран-Холл") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_slave_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(url, name) },
                enabled = url.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                modifier = Modifier.testTag("manual_slave_confirm_button")
            ) {
                Text("Подключить")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}
