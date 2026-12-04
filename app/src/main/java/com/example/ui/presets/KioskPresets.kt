package com.example.ui.presets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PresetType
import com.example.model.StressProfile
import com.example.ui.components.ParticleBenchmarkCanvas
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BlueSecondary
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletTertiary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun PresetRenderer(
    presetType: PresetType,
    fpsLimit: Int,
    currentFps: Int,
    stressProfile: StressProfile,
    onSelectStressProfile: (StressProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    when (presetType) {
        PresetType.COSMIC_PARTICLES -> CosmicParticlesPreset(fpsLimit = fpsLimit, modifier = modifier)
        PresetType.SIGNAGE_HUD -> DigitalSignageHudPreset(currentFps = currentFps, modifier = modifier)
        PresetType.TRANSIT_BOARD -> TransitBoardPreset(modifier = modifier)
        PresetType.HARDWARE_STRESS -> HardwareStressPreset(
            fpsLimit = fpsLimit,
            currentFps = currentFps,
            stressProfile = stressProfile,
            onSelectStressProfile = onSelectStressProfile,
            modifier = modifier
        )
    }
}

private data class OrbitParticle(
    val orbitRadiusFactor: Float,
    val baseAngle: Float,
    val speed: Float,
    val size: Float,
    val color: Color,
    val eccentricity: Float
)

@Composable
private fun CosmicParticlesPreset(
    fpsLimit: Int,
    modifier: Modifier = Modifier
) {
    val particles = remember {
        val rng = Random(108)
        val colors = listOf(
            Color(0xFF38BDF8),
            Color(0xFF818CF8),
            Color(0xFFC084FC),
            Color(0xFF2DD4BF)
        )
        List(160) { idx ->
            OrbitParticle(
                orbitRadiusFactor = 0.08f + rng.nextFloat() * 0.44f,
                baseAngle = rng.nextFloat() * (2f * PI.toFloat()),
                speed = (0.08f + rng.nextFloat() * 0.22f) * if (idx % 2 == 0) 1f else -1f,
                size = 2f + rng.nextFloat() * 3.5f,
                color = colors[idx % colors.size],
                eccentricity = 0.72f + rng.nextFloat() * 0.45f
            )
        }
    }

    var timeSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(fpsLimit) {
        val minIntervalNs = if (fpsLimit >= 120) 0L else (1_000_000_000L / fpsLimit.coerceAtLeast(15))
        var lastNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (now - lastNs >= minIntervalNs) {
                    lastNs = now
                    timeSec = now / 1_000_000L
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0E1B36), Color(0xFF060A14), Color(0xFF03050A))
                )
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { }
        ) {
            val t = timeSec / 1000f
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val maxR = size.minDimension * 0.92f

            // Calm orbital core halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF22D3EE).copy(alpha = 0.14f),
                        Color(0xFF818CF8).copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = maxR * 0.48f
                ),
                center = Offset(cx, cy),
                radius = maxR * 0.48f
            )

            for (p in particles) {
                val r = p.orbitRadiusFactor * maxR
                // Draw delicate 5-step fading orbital trail
                for (trail in 4 downTo 0) {
                    val dt = t - trail * 0.14f
                    val angle = p.baseAngle + dt * p.speed
                    val x = cx + cos(angle) * r
                    val y = cy + sin(angle) * r * p.eccentricity
                    val alpha = if (trail == 0) 0.85f else (0.28f / (trail + 1))
                    val rad = if (trail == 0) p.size else p.size * (1f - trail * 0.14f)
                    drawCircle(
                        color = p.color.copy(alpha = alpha),
                        radius = rad,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}

private data class HudMetric(
    val label: String,
    val value: String,
    val note: String,
    val accent: Color
)

@Composable
private fun DigitalSignageHudPreset(
    currentFps: Int,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var metricIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(4500)
            metricIndex = (metricIndex + 1) % 4
        }
    }

    val ruLocale = remember { Locale.forLanguageTag("ru-RU") }
    val timeStr = remember(nowMs / 1000) {
        SimpleDateFormat("HH:mm:ss", ruLocale).format(Date(nowMs))
    }
    val dateStr = remember(nowMs / 60000) {
        SimpleDateFormat("EEEE, d MMMM yyyy", ruLocale).format(Date(nowMs))
            .replaceFirstChar { it.uppercase(ruLocale) }
    }

    val metrics = remember(currentFps) {
        listOf(
            HudMetric("СТАБИЛЬНОСТЬ РЕНДЕРА", "$currentFps FPS", "Аппаратный композитинг активен", CyanPrimary),
            HudMetric("РЕЖИМ РАБОТЫ 24/7", "99.98%", "Автовосстановление памяти включено", EmeraldOk),
            HudMetric("СЕТЕВОЙ КАНАЛ", "100 Мбит/с", "Локальный кэш синхронизирован", BlueSecondary),
            HudMetric("ЭНЕРГОПРОФИЛЬ", "ОПТИМУМ", "Плавные GPU-слои без просадок", VioletTertiary)
        )
    }

    val infinite = rememberInfiniteTransition(label = "hud_marquee")
    val marqueeFrac by infinite.animateFloat(
        initialValue = 1f,
        targetValue = -1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "marquee_pos"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF070C17), Color(0xFF0C1527), Color(0xFF060A12))
                )
            )
            .padding(32.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DIGITAL SIGNAGE HUD",
                    style = MaterialTheme.typography.labelLarge,
                    color = CyanPrimary,
                    letterSpacing = 2.sp
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = timeStr,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 72.sp,
                    color = TextPrimary,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(24.dp))
                AnimatedContent(
                    targetState = metrics[metricIndex],
                    transitionSpec = {
                        fadeIn(tween(1000)) togetherWith fadeOut(tween(1000))
                    },
                    label = "hud_metric_switch"
                ) { metric ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SlateSurfaceHigh.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, metric.accent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(0.85f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = metric.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = metric.accent,
                                letterSpacing = 1.5.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = metric.value,
                                style = MaterialTheme.typography.displayMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = metric.note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Calm bottom marquee bar
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .background(SlateSurface.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                    .padding(vertical = 12.dp)
            ) {
                val widthPx = constraints.maxWidth
                Text(
                    text = "Добро пожаловать • Система визуального информирования работает в штатном режиме • Круглосуточная трансляция и локальное кэширование • ",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.offset {
                        IntOffset((marqueeFrac * widthPx).toInt(), 0)
                    }
                )
            }
        }
    }
}

private data class TransitRow(
    val code: String,
    val destination: String,
    val time: String,
    val gate: String,
    val status: String,
    val statusColor: Color
)

@Composable
private fun TransitBoardPreset(modifier: Modifier = Modifier) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }
    val clockStr = remember(nowMs / 1000) {
        SimpleDateFormat("HH:mm", Locale.forLanguageTag("ru-RU")).format(Date(nowMs))
    }

    val rows = remember {
        listOf(
            TransitRow("SU 104", "Санкт-Петербург • Пулково", "19:40", "A12", "Посадка", CyanPrimary),
            TransitRow("S7 215", "Сочи • Адлер", "19:55", "B04", "Выход открыт", BlueSecondary),
            TransitRow("АЭ 018", "Шереметьево • Экспресс", "20:05", "ПЛ-2", "По расписанию", EmeraldOk),
            TransitRow("UT 408", "Казань • Международный", "20:20", "C07", "Задержан", AmberWarn),
            TransitRow("DP 312", "Екатеринбург • Кольцово", "20:35", "A09", "По расписанию", EmeraldOk),
            TransitRow("FV 602", "Калининград • Храброво", "20:50", "B11", "По расписанию", EmeraldOk)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "ТАБЛО ОТПРАВЛЕНИЙ",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CyanPrimary
                )
                Text(
                    text = "Оперативное расписание рейсов и экспрессов",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateSurfaceHigh,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Text(
                    text = clockStr,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Table Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("РЕЙС", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.weight(0.18f))
            Text("НАПРАВЛЕНИЕ", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.weight(0.36f))
            Text("ВРЕМЯ", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.weight(0.14f))
            Text("ВЫХОД", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.weight(0.12f))
            Text("СТАТУС", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.weight(0.20f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SlateSurface,
                    border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = row.code,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary,
                            modifier = Modifier.weight(0.18f)
                        )
                        Text(
                            text = row.destination,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            modifier = Modifier.weight(0.36f)
                        )
                        Text(
                            text = row.time,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 14.sp,
                            color = CyanPrimary,
                            modifier = Modifier.weight(0.14f)
                        )
                        Text(
                            text = row.gate,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            color = TextSecondary,
                            modifier = Modifier.weight(0.12f)
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = row.statusColor.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, row.statusColor.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(0.20f)
                        ) {
                            Text(
                                text = row.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = row.statusColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HardwareStressPreset(
    fpsLimit: Int,
    currentFps: Int,
    stressProfile: StressProfile,
    onSelectStressProfile: (StressProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val fpsHistory = remember { mutableStateListOf<Int>() }

    LaunchedEffect(currentFps) {
        fpsHistory.add(currentFps)
        if (fpsHistory.size > 40) fpsHistory.removeAt(0)
    }

    val (substeps, linkRadius, glow) = when (stressProfile) {
        StressProfile.NORMAL -> Triple(1, 45f, 0)
        StressProfile.HIGH -> Triple(2, 65f, 2)
        StressProfile.EXTREME -> Triple(2, 80f, 4)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        ParticleBenchmarkCanvas(
            nodeCount = stressProfile.nodeCount,
            physicsSubsteps = substeps,
            linkRadius = linkRadius,
            glowPasses = glow,
            targetFpsLimit = fpsLimit,
            modifier = Modifier.fillMaxSize()
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SlateSurface.copy(alpha = 0.86f),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp)
                .fillMaxWidth(0.92f)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "СТРЕСС-ТЕСТ ОБОРУДОВАНИЯ",
                            style = MaterialTheme.typography.labelLarge,
                            color = CyanPrimary
                        )
                        Text(
                            text = "Профиль: ${stressProfile.labelRu} • ${stressProfile.nodeCount} узлов",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = "$currentFps FPS",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = if (currentFps >= 45) EmeraldOk else AmberWarn
                    )
                }

                // Real-time FPS stability graph
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(ObsidianBg.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                ) {
                    if (fpsHistory.size >= 2) {
                        val path = Path()
                        val stepX = size.width / (fpsHistory.size - 1).coerceAtLeast(1)
                        fpsHistory.forEachIndexed { idx, fps ->
                            val x = idx * stepX
                            val y = size.height - (fps.coerceIn(0, 65) / 65f) * (size.height - 8f) - 4f
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = CyanPrimary,
                            style = Stroke(width = 3f, cap = StrokeCap.Round)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StressProfile.entries.forEach { profile ->
                        val selected = profile == stressProfile
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) CyanPrimary.copy(alpha = 0.2f) else SlateSurfaceHigh,
                            border = BorderStroke(1.dp, if (selected) CyanPrimary else SlateBorder),
                            modifier = Modifier
                                .testTag("stress_profile_${profile.name.lowercase()}")
                                .clickable { onSelectStressProfile(profile) }
                        ) {
                            Text(
                                text = "${profile.labelRu} (${profile.nodeCount})",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) CyanPrimary else TextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
