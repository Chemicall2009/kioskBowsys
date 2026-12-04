package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DeviceRole
import com.example.ui.tabs.ControlTab
import com.example.ui.tabs.EngineAndBenchmarkTab
import com.example.ui.tabs.MasterFleetTab
import com.example.ui.tabs.OfflineCacheTab
import com.example.ui.tabs.PlaylistTab
import com.example.ui.tabs.SlavePairingTab
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.KioskUiState
import com.example.viewmodel.KioskViewModel

enum class ControlPanelTab(val titleRu: String, val icon: ImageVector) {
    CONTROL("Пульт", Icons.Rounded.SettingsRemote),
    FLEET("Экраны", Icons.Rounded.Devices),
    PLAYLIST("Плейлист", Icons.AutoMirrored.Rounded.PlaylistPlay),
    PAIRING("Роль / QR", Icons.Rounded.QrCode2),
    ENGINE("Движок", Icons.Rounded.Tune),
    OFFLINE("Кэш", Icons.Rounded.CloudOff)
}

@Composable
fun ControlPanelScreen(
    state: KioskUiState,
    viewModel: KioskViewModel,
    initialTab: ControlPanelTab? = null
) {
    val isMaster = state.settings.deviceRole == DeviceRole.MASTER
    val visibleTabs = remember(isMaster) {
        if (isMaster) {
            listOf(
                ControlPanelTab.FLEET,
                ControlPanelTab.PLAYLIST,
                ControlPanelTab.PAIRING,
                ControlPanelTab.ENGINE
            )
        } else {
            listOf(
                ControlPanelTab.CONTROL,
                ControlPanelTab.PLAYLIST,
                ControlPanelTab.PAIRING,
                ControlPanelTab.ENGINE,
                ControlPanelTab.OFFLINE
            )
        }
    }

    var selectedTab by remember(initialTab) {
        mutableStateOf(
            initialTab?.takeIf { it in visibleTabs }
                ?: if (isMaster) ControlPanelTab.FLEET else ControlPanelTab.CONTROL
        )
    }

    LaunchedEffect(visibleTabs) {
        if (selectedTab !in visibleTabs) {
            selectedTab = visibleTabs.first()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(state.statusBannerMessage) {
        val msg = state.statusBannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                ControlPanelHeader(
                    state = state,
                    onCopyRemoteLink = {
                        clipboard.setText(AnnotatedString(state.remoteUrl))
                        viewModel.showBanner("Ссылка пульта скопирована: ${state.remoteUrl}")
                    },
                    onToggleRoleQuick = {
                        val target = if (isMaster) DeviceRole.SLAVE else DeviceRole.MASTER
                        viewModel.setDeviceRole(target)
                        selectedTab = if (target == DeviceRole.MASTER) {
                            ControlPanelTab.FLEET
                        } else {
                            ControlPanelTab.PAIRING
                        }
                    },
                    onOpenQrTab = { selectedTab = ControlPanelTab.PAIRING },
                    onEnterKiosk = { viewModel.enterKioskMode() }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = SlateSurface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        visibleTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.titleRu) },
                                label = {
                                    Text(
                                        text = tab.titleRu,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        visibleTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.titleRu) },
                                label = { Text(tab.titleRu) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedTab) {
                        ControlPanelTab.CONTROL -> ControlTab(
                            state = state,
                            onLaunchQuickUrl = viewModel::launchQuickUrl,
                            onPrevSlide = viewModel::prevSlide,
                            onReloadSlide = viewModel::reloadActiveSlide,
                            onNextSlide = viewModel::nextSlide,
                            onEnterFullscreen = {
                                viewModel.enterKioskMode()
                                viewModel.requestFullscreenReapply()
                            },
                            onTogglePin = { enabled ->
                                viewModel.updateSettings { it.copy(pinEnabled = enabled) }
                            },
                            onToggleMute = viewModel::toggleMute,
                            onVolumeChange = viewModel::setVolume,
                            onSoundscapeSelect = viewModel::setActiveSlideSoundscape,
                            onTriggerAlert = viewModel::triggerEmergencyAlert,
                            onClearAlert = viewModel::clearEmergencyAlert
                        )

                        ControlPanelTab.FLEET -> MasterFleetTab(
                            state = state,
                            onDiscoverLan = viewModel::discoverSlavesInNetwork,
                            onConnectDiscoveredSlave = viewModel::connectDiscoveredSlave,
                            onConnectAllDiscovered = viewModel::connectAllDiscoveredSlaves,
                            onAddSlavePayload = viewModel::addPairedSlaveFromPayload,
                            onRemoveSlave = viewModel::removePairedSlave,
                            onRenameSlave = viewModel::renamePairedSlave,
                            onToggleBroadcastSelection = viewModel::toggleSlaveBroadcastSelection,
                            onSelectAllBroadcast = viewModel::selectAllSlavesForBroadcast,
                            onRefreshAll = viewModel::refreshAllSlavesNow,
                            onSendCommandToSlave = viewModel::sendCommandToSlave,
                            onBroadcastCommand = viewModel::broadcastCommandToSelectedSlaves,
                            onSyncPlaylistToSelected = viewModel::syncMasterPlaylistToSelectedSlaves
                        )

                        ControlPanelTab.PLAYLIST -> PlaylistTab(
                            state = state,
                            onPlaySlide = { id -> viewModel.playSlideById(id, switchToKiosk = true) },
                            onToggleSlideEnabled = viewModel::toggleSlideEnabled,
                            onUpdateSlide = viewModel::updateSlide,
                            onDeleteSlide = viewModel::deleteSlide,
                            onAddSlide = viewModel::addSlide
                        )

                        ControlPanelTab.PAIRING -> SlavePairingTab(
                            state = state,
                            onSelectRole = { role ->
                                viewModel.setDeviceRole(role)
                            },
                            onUpdateDeviceName = { name ->
                                viewModel.updateSettings { it.copy(deviceName = name) }
                            },
                            onShowMessage = viewModel::showBanner
                        )

                        ControlPanelTab.ENGINE -> EngineAndBenchmarkTab(
                            state = state,
                            onUpdateSettings = viewModel::updateSettings,
                            onLockKioskWithPin = viewModel::lockKioskWithPin,
                            onSelectBenchmarkLevel = viewModel::selectBenchmarkLevel,
                            onStopBenchmark = viewModel::stopBenchmark,
                            onStartAutoBenchmark = viewModel::startAutoBenchmarkSequence,
                            onApplyProfileSettings = viewModel::applyBenchmarkProfileToEngine
                        )

                        ControlPanelTab.OFFLINE -> OfflineCacheTab(
                            state = state,
                            onPrecacheAll = viewModel::precacheAllPlaylist,
                            onDeleteItem = viewModel::deleteCachedItem,
                            onClearAll = viewModel::clearAllOfflineCache
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlPanelHeader(
    state: KioskUiState,
    onCopyRemoteLink: () -> Unit,
    onToggleRoleQuick: () -> Unit,
    onOpenQrTab: () -> Unit,
    onEnterKiosk: () -> Unit
) {
    val isMaster = state.settings.deviceRole == DeviceRole.MASTER

    Surface(
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isMaster) "Мастер-центр • ${state.settings.deviceName}" else "Слейв-киоск • ${state.settings.deviceName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = CyanPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isMaster) {
                            "Подключённых устройств: ${state.pairedSlaves.size}"
                        } else {
                            "Веб-пульт: ${state.remoteUrl}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SlateSurfaceHigh,
                    border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.6f)),
                    onClick = onToggleRoleQuick,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .height(42.dp)
                        .testTag("header_role_switch_badge")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = if (isMaster) "МАСТЕР ⇄" else "СЛЕЙВ ⇄",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanPrimary
                        )
                    }
                }
            }

            // Top Status Bar Badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusBadge(
                    label = if (state.isOnline) "Онлайн" else "Офлайн",
                    accent = if (state.isOnline) EmeraldOk else AmberWarn,
                    icon = Icons.Rounded.Wifi
                )
                if (isMaster) {
                    val onlineSlaves = state.pairedSlaves.count { state.slaveStatuses[it.id]?.online == true }
                    val selectedSlaves = state.pairedSlaves.count { it.selectedForBroadcast }
                    StatusBadge(
                        label = "Слейвы: $onlineSlaves / ${state.pairedSlaves.size}",
                        accent = CyanPrimary,
                        icon = Icons.Rounded.Devices
                    )
                    StatusBadge(
                        label = "Выбрано: $selectedSlaves",
                        accent = TextPrimary,
                        icon = Icons.Rounded.QrCode2
                    )
                } else {
                    StatusBadge(
                        label = "Слайд: ${state.activeSlide.title}",
                        accent = CyanPrimary,
                        icon = Icons.Rounded.PlayArrow
                    )
                    StatusBadge(
                        label = "${state.currentFps} FPS",
                        accent = if (state.currentFps >= 45) EmeraldOk else AmberWarn,
                        icon = Icons.Rounded.Speed
                    )
                    StatusBadge(
                        label = "Кэш: ${state.cacheItems.size}",
                        accent = TextPrimary,
                        icon = Icons.Rounded.CloudOff
                    )
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isMaster) {
                    OutlinedButton(
                        onClick = onOpenQrTab,
                        border = BorderStroke(1.dp, SlateBorder),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Роль / QR", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenQrTab,
                        border = BorderStroke(1.dp, SlateBorder),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_slave_qr_button")
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("QR Слейва", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (!isMaster) {
                    OutlinedButton(
                        onClick = onCopyRemoteLink,
                        border = BorderStroke(1.dp, SlateBorder),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("copy_remote_link_button")
                    ) {
                        Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Веб-пульт", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Button(
                    onClick = onEnterKiosk,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPrimary,
                        contentColor = ObsidianBg
                    ),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("launch_kiosk_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isMaster) "Превью экрана" else "В киоск",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    icon: ImageVector
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = SlateSurfaceHigh,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = accent, maxLines = 1)
        }
    }
}
