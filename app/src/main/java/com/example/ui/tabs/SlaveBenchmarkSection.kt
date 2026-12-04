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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BenchmarkProfiles
import com.example.model.PairedSlaveDevice
import com.example.model.RemoteBenchmarkReport
import com.example.model.SlaveLiveStatus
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

@Composable
fun InspectorBenchmarkSection(
    device: PairedSlaveDevice,
    status: SlaveLiveStatus?,
    onSendCommand: (String, JSONObject) -> Unit
) {
    val report = status?.benchmarkReport ?: RemoteBenchmarkReport()
    val isOnline = status?.online == true
    val activeSlaveLevel = status?.settings?.selectedBenchmarkLevel ?: 3
    var inspectedLevel by remember(device.id) {
        mutableIntStateOf(report.recommendedCeilingLevel ?: activeSlaveLevel)
    }

    LaunchedEffect(report.recommendedCeilingLevel) {
        val ceiling = report.recommendedCeilingLevel
        if (ceiling != null) {
            inspectedLevel = ceiling
        }
    }

    val inspectedProfile = BenchmarkProfiles.firstOrNull { it.level == inspectedLevel }
        ?: BenchmarkProfiles[2]

    // Status + Controls Card
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SlateSurfaceHigh,
        border = BorderStroke(1.dp, if (report.isRunning) CyanPrimary else SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Тест производительности на слейве",
                        style = MaterialTheme.typography.titleMedium,
                        color = CyanPrimary
                    )
                    Text(
                        text = when {
                            !isOnline -> "Устройство не в сети"
                            report.isRunning && report.isAutoSequence ->
                                "Выполняется авто-тест: этап ${report.autoProgressStage} / 6 • ${report.liveFps} FPS"
                            report.isRunning ->
                                "Тестируется Уровень ${report.activeLevel} • ${report.liveFps} FPS"
                            report.recommendedCeilingLevel != null ->
                                "Последний тест: максимум Уровень ${report.recommendedCeilingLevel}"
                            else -> "Текущий профиль слейва: Уровень $activeSlaveLevel"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (report.isRunning) EmeraldOk else TextSecondary
                    )
                }

                val displayFps = if (report.isRunning) report.liveFps else (status?.currentFps ?: 0)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SlateSurface,
                    border = BorderStroke(1.dp, if (displayFps >= 45) EmeraldOk else AmberWarn)
                ) {
                    Text(
                        text = "$displayFps FPS",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (displayFps >= 45) EmeraldOk else AmberWarn,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (report.isRunning && report.isAutoSequence) {
                LinearProgressIndicator(
                    progress = { (report.autoProgressStage.coerceIn(0, 6)) / 6f },
                    color = CyanPrimary,
                    trackColor = SlateSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onSendCommand(
                            "startRemoteBenchmark",
                            JSONObject().put("auto", true)
                        )
                    },
                    enabled = isOnline && !report.isRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPrimary,
                        contentColor = ObsidianBg
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("inspector_start_autotest_button")
                ) {
                    Icon(Icons.Rounded.AutoGraph, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Авто-тест 1→6", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                if (report.isRunning) {
                    OutlinedButton(
                        onClick = { onSendCommand("stopRemoteBenchmark", JSONObject()) },
                        border = BorderStroke(1.dp, CrimsonAlert),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("inspector_stop_benchmark_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Стоп", tint = CrimsonAlert)
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            onSendCommand(
                                "startRemoteBenchmark",
                                JSONObject().put("auto", false).put("level", inspectedLevel)
                            )
                        },
                        enabled = isOnline,
                        border = BorderStroke(1.dp, SlateBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("inspector_test_single_level_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ур.$inspectedLevel", maxLines = 1)
                    }
                }
            }
        }
    }

    // Report Card (if any levels recorded)
    if (report.recordedFpsByLevel.isNotEmpty()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SlateSurfaceHigh,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("inspector_benchmark_report_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = CyanPrimary)
                    Text(
                        text = "Отчёт по уровням нагрузки",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                BenchmarkProfiles.forEach { prof ->
                    val fps = report.recordedFpsByLevel[prof.level]
                    if (fps != null) {
                        val statusColor = when {
                            fps >= 55 -> EmeraldOk
                            fps >= 45 -> CyanPrimary
                            fps >= 30 -> AmberWarn
                            else -> CrimsonAlert
                        }
                        val verdict = when {
                            fps >= 55 -> "Отлично"
                            fps >= 45 -> "Стабильно"
                            fps >= 30 -> "Нагрузка"
                            else -> "Просадка"
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${prof.level}. ${prof.shortTitle}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$fps FPS • $verdict",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor,
                                    maxLines = 1
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (fps / 60f).coerceIn(0f, 1f) },
                                color = statusColor,
                                trackColor = SlateSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Recommendation Summary Card
    val recLevel = report.recommendedCeilingLevel
    if (recLevel != null) {
        val recProfile = BenchmarkProfiles.firstOrNull { it.level == recLevel } ?: BenchmarkProfiles[2]
        val recFps = report.recordedFpsByLevel[recLevel]
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = EmeraldOk.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, EmeraldOk.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("inspector_recommendation_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldOk)
                    Text(
                        text = "Рекомендация: ${recProfile.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldOk
                    )
                }
                Text(
                    text = buildString {
                        append("Устройство «${device.name}» уверенно удерживает ≥ 45 FPS вплоть до Уровня $recLevel")
                        if (recFps != null) append(" (замер $recFps FPS)")
                        append(". Для плавной работы 24/7 без фризов рекомендуется ограничить лимит FPS до «${recProfile.recommendedFpsLimit.labelRu}», включить GPU-ускорение и сброс памяти каждые ${recProfile.recommendedMemoryResetMinutes} мин.")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Button(
                    onClick = {
                        onSendCommand("applyBenchmarkLevel", JSONObject().put("level", recLevel))
                    },
                    enabled = isOnline,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldOk,
                        contentColor = ObsidianBg
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("inspector_apply_recommended_button")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Применить Уровень $recLevel на слейв", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    // Graphics Level Selector + Full Level Description
    Text(
        text = "Справочник и выбор уровня графики",
        style = MaterialTheme.typography.titleMedium,
        color = CyanPrimary
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BenchmarkProfiles.forEach { prof ->
            val fps = report.recordedFpsByLevel[prof.level]
            FilterChip(
                selected = inspectedLevel == prof.level,
                onClick = { inspectedLevel = prof.level },
                label = {
                    Text(
                        if (fps != null) "${prof.level}. ${prof.shortTitle} ($fps)" else "${prof.level}. ${prof.shortTitle}"
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CyanPrimary.copy(alpha = 0.22f),
                    selectedLabelColor = CyanPrimary
                )
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateSurfaceHigh,
        border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = inspectedProfile.name,
                style = MaterialTheme.typography.titleLarge,
                color = CyanPrimary
            )
            Text(
                text = "Профиль теста: ${inspectedProfile.nodeCount} частиц • ${inspectedProfile.physicsSubsteps}x физика • радиус ${inspectedProfile.linkRadius.toInt()} • свечение ${inspectedProfile.glowPasses}",
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )

            HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))

            Text("Описание уровня графики и анимаций", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            SpecLine("Целевой FPS", inspectedProfile.animTargetFps)
            SpecLine("Технологии", inspectedProfile.animTechnologies)
            SpecLine("Эффекты и blur", inspectedProfile.animEffectsAndBlur)
            SpecLine("Частицы и слои", inspectedProfile.animParticlesAndLayers)

            HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))

            Text("Требования к веб-страницам", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            SpecLine("DOM и структура", inspectedProfile.webDomLimit)
            SpecLine("Скрипты и CPU", inspectedProfile.webScriptRequirements)
            SpecLine("Медиа и видео", inspectedProfile.webMediaRequirements)
            SpecLine("Разрешение и iframe", inspectedProfile.webResolutionAndIframes)

            HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                Text("Что избегать", style = MaterialTheme.typography.titleMedium, color = CrimsonAlert)
            }
            inspectedProfile.avoidList.forEach { item ->
                Text("• $item", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }

            HorizontalDivider(color = SlateBorder.copy(alpha = 0.5f))

            Text(
                text = "Настройки слейва для этого уровня: ${inspectedProfile.recommendedFpsLimit.labelRu}, GPU вкл., сброс памяти каждые ${inspectedProfile.recommendedMemoryResetMinutes} мин",
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )

            Button(
                onClick = {
                    onSendCommand("applyBenchmarkLevel", JSONObject().put("level", inspectedProfile.level))
                },
                enabled = isOnline,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanPrimary,
                    contentColor = ObsidianBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("inspector_apply_selected_level_button")
            ) {
                Text("Настроить слейв под Уровень ${inspectedProfile.level}")
            }
        }
    }
}

@Composable
private fun SpecLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}
