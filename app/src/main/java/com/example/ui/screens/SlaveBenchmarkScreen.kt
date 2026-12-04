package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BenchmarkProfiles
import com.example.ui.components.ParticleBenchmarkCanvas
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.KioskUiState

@Composable
fun SlaveBenchmarkScreen(
    state: KioskUiState,
    onStop: () -> Unit
) {
    val profile = BenchmarkProfiles.firstOrNull { it.level == state.benchmark.activeLevel }
        ?: BenchmarkProfiles[2]
    val liveFps = state.benchmark.liveFps

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        ParticleBenchmarkCanvas(
            nodeCount = profile.nodeCount,
            physicsSubsteps = profile.physicsSubsteps,
            linkRadius = profile.linkRadius,
            glowPasses = profile.glowPasses,
            targetFpsLimit = 120,
            isActive = true,
            modifier = Modifier.fillMaxSize()
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SlateSurface.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.5f)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = CyanPrimary)
                        Column {
                            Text(
                                text = "Тест производительности с Мастера",
                                style = MaterialTheme.typography.titleMedium,
                                color = CyanPrimary
                            )
                            Text(
                                text = if (state.benchmark.isAutoSequence) {
                                    "Этап ${state.benchmark.autoProgressStage} / 6 • ${profile.name}"
                                } else {
                                    profile.name
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, if (liveFps >= 45) EmeraldOk else AmberWarn)
                    ) {
                        Text(
                            text = "$liveFps FPS",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (liveFps >= 45) EmeraldOk else AmberWarn,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Text(
                    text = "${profile.nodeCount} узлов • ${profile.physicsSubsteps}x физика • свечение ${profile.glowPasses}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )

                if (state.benchmark.recordedFpsByLevel.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.benchmark.recordedFpsByLevel.toSortedMap().forEach { (lvl, fps) ->
                            val ok = fps >= 45
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = (if (ok) EmeraldOk else AmberWarn).copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, if (ok) EmeraldOk else AmberWarn)
                            ) {
                                Text(
                                    text = "Ур.$lvl: $fps FPS",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ok) EmeraldOk else AmberWarn,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onStop,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier
                        .align(Alignment.End)
                        .height(40.dp)
                        .testTag("slave_benchmark_stop_button")
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, tint = TextPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Прервать")
                }
            }
        }
    }
}
