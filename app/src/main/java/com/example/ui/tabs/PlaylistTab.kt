package com.example.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.OfflineCacheManager
import com.example.model.DEFAULT_HTML5_WIDGET_TEMPLATE
import com.example.model.KioskSlide
import com.example.model.PresetType
import com.example.model.ScaleMode
import com.example.model.SlideType
import com.example.model.SoundscapeType
import com.example.ui.theme.AmberWarn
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

@Composable
fun PlaylistTab(
    state: KioskUiState,
    onPlaySlide: (String) -> Unit,
    onToggleSlideEnabled: (String) -> Unit,
    onUpdateSlide: (KioskSlide) -> Unit,
    onDeleteSlide: (String) -> Unit,
    onAddSlide: (KioskSlide) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingSlide by remember { mutableStateOf<KioskSlide?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(state.slides, key = { _, slide -> slide.id }) { index, slide ->
                val isActive = state.transientSlide == null && index == state.activeIndex
                val isCached = slide.type != SlideType.URL ||
                    state.cacheItems.any { it.url == OfflineCacheManager.normalizeUrl(slide.url) }
                val sourceSubtitle = when (slide.type) {
                    SlideType.URL -> slide.url
                    SlideType.MEDIA -> slide.mediaUrl.ifBlank { "Медиапоток не указан" }
                    SlideType.PRESET -> slide.presetType?.subtitleRu ?: ""
                    SlideType.HTML5 -> "Пользовательский HTML5-виджет"
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SlateSurface,
                    border = BorderStroke(
                        1.dp,
                        when {
                            isActive && slide.enabled -> CyanPrimary
                            !slide.enabled -> SlateBorder.copy(alpha = 0.45f)
                            else -> SlateBorder
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (slide.enabled) 1f else 0.62f)
                        .testTag("playlist_item_${slide.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${index + 1}. ${slide.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isActive && slide.enabled) CyanPrimary else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (sourceSubtitle.isNotBlank()) {
                                    Text(
                                        text = sourceSubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Switch(
                                checked = slide.enabled,
                                onCheckedChange = { onToggleSlideEnabled(slide.id) },
                                modifier = Modifier.testTag("toggle_slide_${slide.id}")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SlideBadge(
                                    text = if (slide.enabled) "Активен" else "Отключён",
                                    accent = if (slide.enabled) EmeraldOk else AmberWarn
                                )
                                SlideBadge(text = slide.type.labelRu, accent = CyanPrimary)
                                SlideBadge(text = "${slide.durationSec} с", accent = TextSecondary)
                                if (slide.soundscape != SoundscapeType.NONE) {
                                    SlideBadge(
                                        text = slide.soundscape.labelRu,
                                        accent = EmeraldOk,
                                        icon = {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = null,
                                                tint = EmeraldOk,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    )
                                }
                                if (isCached) {
                                    SlideBadge(
                                        text = "Офлайн-кэш",
                                        accent = EmeraldOk,
                                        icon = {
                                            Icon(
                                                Icons.Rounded.CloudDone,
                                                contentDescription = null,
                                                tint = EmeraldOk,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onPlaySlide(slide.id) },
                                    modifier = Modifier.testTag("play_slide_${slide.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Включить слайд",
                                        tint = CyanPrimary
                                    )
                                }
                                IconButton(
                                    onClick = { editingSlide = slide },
                                    modifier = Modifier.testTag("edit_slide_${slide.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Редактировать слайд",
                                        tint = TextPrimary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteSlide(slide.id) },
                                    modifier = Modifier.testTag("delete_slide_${slide.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Удалить слайд",
                                        tint = CrimsonAlert
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = CyanPrimary,
            contentColor = ObsidianBg,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_slide_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Добавить слайд")
        }
    }

    if (showAddDialog) {
        SlideEditorModal(
            initialSlide = null,
            onDismiss = { showAddDialog = false },
            onSave = { slide ->
                onAddSlide(slide)
                showAddDialog = false
            }
        )
    }

    editingSlide?.let { target ->
        SlideEditorModal(
            initialSlide = target,
            onDismiss = { editingSlide = null },
            onSave = { updated ->
                onUpdateSlide(updated)
                editingSlide = null
            }
        )
    }
}

@Composable
private fun SlideBadge(
    text: String,
    accent: androidx.compose.ui.graphics.Color,
    icon: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SlateSurfaceHigh,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) icon()
            Text(text = text, style = MaterialTheme.typography.labelSmall, color = accent)
        }
    }
}

@Composable
fun SlideEditorModal(
    initialSlide: KioskSlide?,
    onDismiss: () -> Unit,
    onSave: (KioskSlide) -> Unit
) {
    val isEditing = initialSlide != null
    var selectedType by remember(initialSlide) { mutableStateOf(initialSlide?.type ?: SlideType.URL) }
    var title by remember(initialSlide) { mutableStateOf(initialSlide?.title ?: "") }
    var selectedPreset by remember(initialSlide) {
        mutableStateOf(initialSlide?.presetType ?: PresetType.COSMIC_PARTICLES)
    }
    var url by remember(initialSlide) { mutableStateOf(initialSlide?.url?.ifBlank { "https://" } ?: "https://") }
    var htmlCode by remember(initialSlide) {
        mutableStateOf(initialSlide?.htmlContent?.ifBlank { DEFAULT_HTML5_WIDGET_TEMPLATE } ?: DEFAULT_HTML5_WIDGET_TEMPLATE)
    }
    var mediaUrl by remember(initialSlide) { mutableStateOf(initialSlide?.mediaUrl ?: "") }
    var durationSec by remember(initialSlide) { mutableIntStateOf(initialSlide?.durationSec ?: 30) }
    var scaleMode by remember(initialSlide) { mutableStateOf(initialSlide?.scaleMode ?: ScaleMode.COVER) }
    var useProxy by remember(initialSlide) { mutableStateOf(initialSlide?.useProxy ?: true) }
    var soundscape by remember(initialSlide) { mutableStateOf(initialSlide?.soundscape ?: SoundscapeType.NONE) }
    var cacheOffline by remember(initialSlide) { mutableStateOf(initialSlide?.cacheOffline ?: true) }
    var enabled by remember(initialSlide) { mutableStateOf(initialSlide?.enabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = {
            Text(
                if (isEditing) "Редактировать слайд" else "Добавить новый слайд",
                color = CyanPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Активен в плейлисте", style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        modifier = Modifier.testTag("editor_slide_enabled_switch")
                    )
                }

                Text("Тип контента", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SlideType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.labelRu) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanPrimary.copy(alpha = 0.2f),
                                selectedLabelColor = CyanPrimary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название слайда") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_slide_title_input")
                )

                when (selectedType) {
                    SlideType.PRESET -> {
                        Text("Выберите пресет", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        PresetType.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedPreset == preset,
                                onClick = {
                                    selectedPreset = preset
                                    if (title.isBlank()) title = preset.titleRu
                                },
                                label = { Text(preset.titleRu) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    SlideType.URL -> {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("URL веб-страницы") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_slide_url_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Серверный прокси",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Switch(checked = useProxy, onCheckedChange = { useProxy = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Кэшировать для офлайн",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Switch(checked = cacheOffline, onCheckedChange = { cacheOffline = it })
                        }
                    }

                    SlideType.HTML5 -> {
                        OutlinedTextField(
                            value = htmlCode,
                            onValueChange = { htmlCode = it },
                            label = { Text("HTML5 / CSS / JS код") },
                            minLines = 4,
                            maxLines = 7,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    SlideType.MEDIA -> {
                        OutlinedTextField(
                            value = mediaUrl,
                            onValueChange = { mediaUrl = it },
                            label = { Text("URL видео или медиапотока (MP4/HLS)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Text("Длительность показа: $durationSec сек", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = durationSec.toFloat(),
                    onValueChange = { durationSec = it.toInt().coerceIn(5, 180) },
                    valueRange = 5f..180f
                )

                Text("Масштаб", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ScaleMode.entries.forEach { sm ->
                        FilterChip(
                            selected = scaleMode == sm,
                            onClick = { scaleMode = sm },
                            label = { Text(sm.labelRu) }
                        )
                    }
                }

                Text("Звуковой ландшафт", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SoundscapeType.entries.forEach { sc ->
                        FilterChip(
                            selected = soundscape == sc,
                            onClick = { soundscape = sc },
                            label = { Text(sc.labelRu) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolvedTitle = title.ifBlank {
                        when (selectedType) {
                            SlideType.PRESET -> selectedPreset.titleRu
                            SlideType.URL -> url.removePrefix("https://").removePrefix("http://").take(32)
                            SlideType.HTML5 -> "HTML5-виджет"
                            SlideType.MEDIA -> "Видеопоток"
                        }
                    }
                    val base = initialSlide ?: KioskSlide(title = resolvedTitle, type = selectedType)
                    onSave(
                        base.copy(
                            title = resolvedTitle,
                            type = selectedType,
                            presetType = if (selectedType == SlideType.PRESET) selectedPreset else null,
                            url = if (selectedType == SlideType.URL) OfflineCacheManager.normalizeUrl(url) else "",
                            htmlContent = if (selectedType == SlideType.HTML5) htmlCode else "",
                            mediaUrl = if (selectedType == SlideType.MEDIA) mediaUrl.trim() else "",
                            durationSec = durationSec,
                            useProxy = useProxy,
                            scaleMode = scaleMode,
                            soundscape = soundscape,
                            cacheOffline = cacheOffline,
                            enabled = enabled
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanPrimary,
                    contentColor = ObsidianBg
                ),
                modifier = Modifier.testTag("editor_slide_save_button")
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}
