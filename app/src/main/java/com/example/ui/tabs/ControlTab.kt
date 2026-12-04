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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AlertSeverity
import com.example.model.DefaultQuickTemplates
import com.example.model.SoundscapeType
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.KioskUiState
import kotlin.math.roundToInt

@Composable
fun ControlTab(
    state: KioskUiState,
    onLaunchQuickUrl: (String, Boolean, Boolean) -> Unit,
    onPrevSlide: () -> Unit,
    onReloadSlide: () -> Unit,
    onNextSlide: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onTogglePin: (Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSoundscapeSelect: (SoundscapeType) -> Unit,
    onTriggerAlert: (String, AlertSeverity, Boolean) -> Unit,
    onClearAlert: () -> Unit
) {
    var urlInput by remember { mutableStateOf("https://ru.wikipedia.org/wiki/Заглавная_страница") }
    var useProxy by remember { mutableStateOf(true) }

    var alertInput by remember(state.alert.message) { mutableStateOf(state.alert.message) }
    var alertSeverity by remember(state.alert.severity) { mutableStateOf(state.alert.severity) }
    var alertMarquee by remember(state.alert.marquee) { mutableStateOf(state.alert.marquee) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick URL launcher
        item {
            SectionCard(title = "Быстрый запуск веб-страницы") {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Адрес сайта (URL)") },
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_url_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Серверный прокси (/api/proxy)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Снимает X-Frame-Options/CSP и внедряет жест выхода",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = useProxy,
                        onCheckedChange = { useProxy = it },
                        modifier = Modifier.testTag("quick_proxy_switch")
                    )
                }

                Text(
                    text = "Быстрые шаблоны:",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DefaultQuickTemplates.forEach { tpl ->
                        FilterChip(
                            selected = urlInput == tpl.url,
                            onClick = {
                                urlInput = tpl.url
                                useProxy = tpl.useProxy
                            },
                            label = { Text(tpl.title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanPrimary.copy(alpha = 0.2f),
                                selectedLabelColor = CyanPrimary
                            )
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onLaunchQuickUrl(urlInput, useProxy, false) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPrimary,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_launch_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Запустить")
                    }
                    OutlinedButton(
                        onClick = { onLaunchQuickUrl(urlInput, useProxy, true) },
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_add_playlist_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("В плейлист")
                    }
                }
            }
        }

        // Real-time Remote Controls
        item {
            SectionCard(title = "Пульт реального времени") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPrevSlide,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("remote_prev_button")
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Предыдущий")
                        Spacer(Modifier.width(4.dp))
                        Text("Назад", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onReloadSlide,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("remote_reload_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Перезагрузить")
                        Spacer(Modifier.width(4.dp))
                        Text("Сброс", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onNextSlide,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("remote_next_button")
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Следующий")
                        Spacer(Modifier.width(4.dp))
                        Text("Далее", maxLines = 1)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = onEnterFullscreen,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldOk,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("remote_fullscreen_button")
                ) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Во весь экран (режим киоска)")
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = CyanPrimary)
                        Column {
                            Text("Защита PIN-кодом", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (state.settings.pinEnabled) "Запрос PIN при входе в меню" else "Простое подтверждение входа",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                    Switch(
                        checked = state.settings.pinEnabled,
                        onCheckedChange = onTogglePin,
                        modifier = Modifier.testTag("remote_pin_switch")
                    )
                }
            }
        }

        // Sound Engine Controls
        item {
            SectionCard(title = "Звуковой движок (Web Audio / PCM)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleMute,
                        border = BorderStroke(
                            1.dp,
                            if (state.settings.muted) CrimsonAlert else SlateBorder
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("audio_mute_button")
                    ) {
                        Icon(
                            imageVector = if (state.settings.muted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = "Mute",
                            tint = if (state.settings.muted) CrimsonAlert else CyanPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.settings.muted) "Без звука" else "Звук вкл.")
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Громкость: ${(state.settings.masterVolume * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Slider(
                            value = state.settings.masterVolume,
                            onValueChange = onVolumeChange,
                            colors = SliderDefaults.colors(
                                thumbColor = CyanPrimary,
                                activeTrackColor = CyanPrimary
                            ),
                            modifier = Modifier.testTag("audio_volume_slider")
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Звуковой ландшафт активного слайда:",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SoundscapeType.entries.forEach { scape ->
                        val selected = state.activeSlide.soundscape == scape
                        FilterChip(
                            selected = selected,
                            onClick = { onSoundscapeSelect(scape) },
                            label = { Text(scape.labelRu) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanPrimary.copy(alpha = 0.2f),
                                selectedLabelColor = CyanPrimary
                            )
                        )
                    }
                }
            }
        }

        // Emergency Alert Banner Controls
        item {
            SectionCard(title = "Экстренное оповещение") {
                OutlinedTextField(
                    value = alertInput,
                    onValueChange = { alertInput = it },
                    label = { Text("Текст объявления") },
                    placeholder = { Text("Внимание: технический перерыв через 10 минут") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alert_message_input")
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AlertSeverity.entries.forEach { sev ->
                        FilterChip(
                            selected = alertSeverity == sev,
                            onClick = { alertSeverity = sev },
                            label = { Text(sev.labelRu) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanPrimary.copy(alpha = 0.2f),
                                selectedLabelColor = CyanPrimary
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Бегущая строка (иначе фиксированный баннер)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = alertMarquee, onCheckedChange = { alertMarquee = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onTriggerAlert(alertInput, alertSeverity, alertMarquee) },
                        enabled = alertInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPrimary,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("alert_show_button")
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Показать")
                    }
                    OutlinedButton(
                        onClick = onClearAlert,
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("alert_clear_button")
                    ) {
                        Text("Снять баннер", color = CrimsonAlert)
                    }
                }
            }
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = CyanPrimary
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
