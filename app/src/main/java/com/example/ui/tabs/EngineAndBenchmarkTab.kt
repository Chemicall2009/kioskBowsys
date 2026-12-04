package com.example.ui.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BenchmarkProfileSpec
import com.example.model.BenchmarkProfiles
import com.example.model.FpsLimitMode
import com.example.model.KioskSettings
import com.example.model.OrientationMode
import com.example.model.ResolutionMode
import com.example.ui.components.ParticleBenchmarkCanvas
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
import kotlin.math.roundToInt

@Composable
fun EngineAndBenchmarkTab(
    state: KioskUiState,
    onUpdateSettings: ((KioskSettings) -> KioskSettings) -> Unit,
    onLockKioskWithPin: () -> Unit,
    onSelectBenchmarkLevel: (Int) -> Unit,
    onStopBenchmark: () -> Unit,
    onStartAutoBenchmark: () -> Unit,
    onApplyProfileSettings: (Int) -> Unit
) {
    val settings = state.settings
    var pinDraft by remember(settings.pinCode) { mutableStateOf(settings.pinCode) }
    val selectedProfile = BenchmarkProfiles.firstOrNull { it.level == state.benchmark.activeLevel }
        ?: BenchmarkProfiles[2]

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Autostart & Rendering Engine Settings
        item {
            SectionCard(title = "Движок рендеринга и автозапуск") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Автозапуск при старте", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Показывать отсчёт и запускать полный экран автоматически",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = settings.autoStart,
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(autoStart = enabled) } },
                        modifier = Modifier.testTag("engine_autostart_switch")
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Время отсчёта автозапуска: ${settings.autoStartDelaySec} сек",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = settings.autoStartDelaySec.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(autoStartDelaySec = v.roundToInt().coerceIn(1, 15)) } },
                    valueRange = 1f..15f
                )

                HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Аппаратное GPU-ускорение", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Изоляция композитных слоёв и аппаратный WebView-рендеринг",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = settings.gpuAcceleration,
                        onCheckedChange = { gpu -> onUpdateSettings { it.copy(gpuAcceleration = gpu) } },
                        modifier = Modifier.testTag("engine_gpu_switch")
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text("Целевой лимит FPS", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FpsLimitMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.fpsLimit == mode,
                            onClick = { onUpdateSettings { it.copy(fpsLimit = mode) } },
                            label = { Text(mode.labelRu) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanPrimary.copy(alpha = 0.2f),
                                selectedLabelColor = CyanPrimary
                            )
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Интервал сброса памяти WebView (24/7): ${settings.memoryResetMinutes} мин",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = settings.memoryResetMinutes.toFloat(),
                    onValueChange = { v ->
                        onUpdateSettings { it.copy(memoryResetMinutes = v.roundToInt().coerceIn(5, 180)) }
                    },
                    valueRange = 5f..180f
                )

                Spacer(Modifier.height(8.dp))
                Text("Ориентация экрана", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OrientationMode.entries.forEach { ori ->
                        FilterChip(
                            selected = settings.orientation == ori,
                            onClick = { onUpdateSettings { it.copy(orientation = ori) } },
                            label = { Text(ori.labelRu) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Целевое разрешение", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResolutionMode.entries.forEach { res ->
                        FilterChip(
                            selected = settings.resolution == res,
                            onClick = { onUpdateSettings { it.copy(resolution = res) } },
                            label = { Text(res.labelRu) }
                        )
                    }
                }
            }
        }

        // Security & PIN Settings
        item {
            SectionCard(title = "Безопасность и PIN-блокировка") {
                OutlinedTextField(
                    value = pinDraft,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }.take(6)
                        pinDraft = digits
                        if (digits.length >= 4) {
                            onUpdateSettings { it.copy(pinCode = digits) }
                        }
                    },
                    label = { Text("PIN-код (4–6 цифр)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("engine_pin_input")
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onLockKioskWithPin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPrimary,
                        contentColor = ObsidianBg
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("engine_lock_kiosk_button")
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Заблокировать киоск PIN-кодом", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "По умолчанию: 0000. При включении блокировки вход в меню из режима киоска требует ввод PIN.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // 6-Level Device Performance Benchmark
        item {
            SectionCard(title = "Тест производительности устройства (6 уровней)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedProfile.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${selectedProfile.nodeCount} узлов • ${selectedProfile.physicsSubsteps}x физика • радиус ${selectedProfile.linkRadius.toInt()} • свечение ${selectedProfile.glowPasses}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SlateSurfaceHigh,
                        border = BorderStroke(
                            1.dp,
                            if (state.benchmark.liveFps >= 45) EmeraldOk else AmberWarn
                        )
                    ) {
                        Text(
                            text = "${state.benchmark.liveFps} FPS",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (state.benchmark.liveFps >= 45) EmeraldOk else AmberWarn,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Live Canvas Benchmark Viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianBg)
                ) {
                    ParticleBenchmarkCanvas(
                        nodeCount = selectedProfile.nodeCount,
                        physicsSubsteps = selectedProfile.physicsSubsteps,
                        linkRadius = selectedProfile.linkRadius,
                        glowPasses = selectedProfile.glowPasses,
                        targetFpsLimit = 120,
                        isActive = state.benchmark.isRunning,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (!state.benchmark.isRunning) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateSurface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Text(
                                text = "Выберите уровень 1–6 или запустите авто-тест",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    } else if (state.benchmark.isAutoSequence) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SlateSurface.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, CyanPrimary),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Авто-тест: этап ${state.benchmark.autoProgressStage} / 6",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // 6 Level Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BenchmarkProfiles.forEach { prof ->
                        val active = state.benchmark.activeLevel == prof.level
                        val recorded = state.benchmark.recordedFpsByLevel[prof.level]
                        FilterChip(
                            selected = active,
                            onClick = { onSelectBenchmarkLevel(prof.level) },
                            label = {
                                Text(
                                    if (recorded != null) {
                                        "${prof.level}. ${prof.shortTitle} (${recorded} FPS)"
                                    } else {
                                        "${prof.level}. ${prof.shortTitle}"
                                    }
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanPrimary.copy(alpha = 0.22f),
                                selectedLabelColor = CyanPrimary
                            ),
                            modifier = Modifier.testTag("benchmark_level_${prof.level}")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onStartAutoBenchmark,
                        enabled = !state.benchmark.isAutoSequence,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPrimary,
                            contentColor = ObsidianBg
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("benchmark_autotest_button")
                    ) {
                        Icon(Icons.Rounded.AutoGraph, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Авто-тест (1 → 6)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    if (state.benchmark.isRunning) {
                        OutlinedButton(
                            onClick = onStopBenchmark,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("benchmark_stop_button")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Стоп")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onSelectBenchmarkLevel(selectedProfile.level) },
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Запуск")
                        }
                    }
                }

                if (state.benchmark.recommendedCeilingLevel != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldOk.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, EmeraldOk.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldOk)
                            Text(
                                text = "Комфортный потолок (≥ 45 FPS): Уровень ${state.benchmark.recommendedCeilingLevel}",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldOk
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                ProfileRequirementsCard(
                    profile = selectedProfile,
                    onApply = { onApplyProfileSettings(selectedProfile.level) }
                )
            }
        }
    }
}

@Composable
private fun ProfileRequirementsCard(
    profile: BenchmarkProfileSpec,
    onApply: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateSurfaceHigh,
        border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("benchmark_requirements_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Требования профиля: ${profile.name}",
                style = MaterialTheme.typography.titleLarge,
                color = CyanPrimary
            )

            RequirementGroupTitle("Требования к веб-странице")
            RequirementRow("DOM-узлы и структура", profile.webDomLimit)
            RequirementRow("Скрипты и CPU", profile.webScriptRequirements)
            RequirementRow("Медиа, шрифты и видео", profile.webMediaRequirements)
            RequirementRow("Разрешение и iframe", profile.webResolutionAndIframes)

            HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))

            RequirementGroupTitle("Требования к анимациям")
            RequirementRow("Целевой FPS", profile.animTargetFps)
            RequirementRow("Технологии анимации", profile.animTechnologies)
            RequirementRow("Эффекты, тени и blur", profile.animEffectsAndBlur)
            RequirementRow("Частицы и слои", profile.animParticlesAndLayers)

            HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))

            Text(
                text = "Что избегать",
                style = MaterialTheme.typography.titleMedium,
                color = CrimsonAlert
            )
            profile.avoidList.forEach { antiPattern ->
                Text(
                    text = "• $antiPattern",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateSurface,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Рекомендуемые параметры движка",
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanPrimary
                    )
                    Text(
                        text = "Лимит FPS: ${profile.recommendedFpsLimit.labelRu} • Сброс памяти iframe: каждые ${profile.recommendedMemoryResetMinutes} мин",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }

            Button(
                onClick = onApply,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanPrimary,
                    contentColor = ObsidianBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("apply_profile_settings_button")
            ) {
                Text("Применить параметры профиля к движку")
            }
        }
    }
}

@Composable
private fun RequirementGroupTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary
    )
}

@Composable
private fun RequirementRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}
