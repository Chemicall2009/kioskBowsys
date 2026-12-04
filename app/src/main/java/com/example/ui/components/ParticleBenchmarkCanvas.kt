package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.sqrt
import kotlin.random.Random

private class SimNode(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val colorIndex: Int
)

/**
 * Reusable high-performance particle physics canvas supporting configurable
 * node counts, physics substeps, link radius, glow passes, and FPS capping.
 */
@Composable
fun ParticleBenchmarkCanvas(
    nodeCount: Int,
    physicsSubsteps: Int,
    linkRadius: Float,
    glowPasses: Int,
    targetFpsLimit: Int = 60,
    isActive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = remember {
        listOf(
            Color(0xFF22D3EE),
            Color(0xFF60A5FA),
            Color(0xFFA78BFA),
            Color(0xFF34D399)
        )
    }

    val nodes = remember(nodeCount) {
        val rng = Random(42)
        Array(nodeCount.coerceIn(10, 2000)) { i ->
            SimNode(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                vx = (rng.nextFloat() - 0.5f) * 0.0022f,
                vy = (rng.nextFloat() - 0.5f) * 0.0022f,
                radius = 2.2f + rng.nextFloat() * 2.6f,
                colorIndex = i % palette.size
            )
        }
    }

    var frameTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isActive, nodeCount, physicsSubsteps, targetFpsLimit) {
        if (!isActive) return@LaunchedEffect
        val minFrameIntervalNs = if (targetFpsLimit >= 120) 0L else (1_000_000_000L / targetFpsLimit.coerceAtLeast(15))
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (now - lastFrameNs >= minFrameIntervalNs) {
                    lastFrameNs = now
                    val stepScale = 1f / physicsSubsteps.coerceAtLeast(1)
                    repeat(physicsSubsteps.coerceAtLeast(1)) {
                        for (n in nodes) {
                            n.x += n.vx * stepScale
                            n.y += n.vy * stepScale
                            if (n.x < 0.01f) { n.x = 0.01f; n.vx = -n.vx }
                            if (n.x > 0.99f) { n.x = 0.99f; n.vx = -n.vx }
                            if (n.y < 0.01f) { n.y = 0.01f; n.vy = -n.vy }
                            if (n.y > 0.99f) { n.y = 0.99f; n.vy = -n.vy }
                        }
                    }
                    frameTick = now
                }
            }
        }
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            // Isolate GPU compositing layer
        }
    ) {
        // Read frameTick so DrawScope invalidates cleanly each step
        val tickRead = frameTick
        if (tickRead < 0L) return@Canvas

        val w = size.width
        val h = size.height
        val linkSq = linkRadius * linkRadius

        // Spatial grid optimization to keep 1600-node link checks smooth
        val cellSize = linkRadius.coerceAtLeast(25f)
        val cols = (w / cellSize).toInt().coerceAtLeast(1) + 1
        val rows = (h / cellSize).toInt().coerceAtLeast(1) + 1
        val grid = HashMap<Int, MutableList<Int>>(nodes.size)

        for (i in nodes.indices) {
            val px = nodes[i].x * w
            val py = nodes[i].y * h
            val gx = (px / cellSize).toInt().coerceIn(0, cols - 1)
            val gy = (py / cellSize).toInt().coerceIn(0, rows - 1)
            val key = gy * cols + gx
            grid.getOrPut(key) { mutableListOf() }.add(i)
        }

        // Draw neighbor links
        for (i in nodes.indices) {
            val ax = nodes[i].x * w
            val ay = nodes[i].y * h
            val gx = (ax / cellSize).toInt().coerceIn(0, cols - 1)
            val gy = (ay / cellSize).toInt().coerceIn(0, rows - 1)

            for (ny in (gy - 1).coerceAtLeast(0)..(gy + 1).coerceAtMost(rows - 1)) {
                for (nx in (gx - 1).coerceAtLeast(0)..(gx + 1).coerceAtMost(cols - 1)) {
                    val bucket = grid[ny * cols + nx] ?: continue
                    for (j in bucket) {
                        if (j <= i) continue
                        val bx = nodes[j].x * w
                        val by = nodes[j].y * h
                        val dx = ax - bx
                        val dy = ay - by
                        val distSq = dx * dx + dy * dy
                        if (distSq < linkSq) {
                            val alpha = (1f - sqrt(distSq) / linkRadius) * 0.28f
                            drawLine(
                                color = palette[nodes[i].colorIndex].copy(alpha = alpha),
                                start = Offset(ax, ay),
                                end = Offset(bx, by),
                                strokeWidth = 1.1f
                            )
                        }
                    }
                }
            }
        }

        // Draw nodes and optional multi-pass glow
        for (n in nodes) {
            val pos = Offset(n.x * w, n.y * h)
            val baseColor = palette[n.colorIndex]
            if (glowPasses > 0) {
                for (pass in 1..glowPasses.coerceAtMost(4)) {
                    drawCircle(
                        color = baseColor.copy(alpha = 0.08f / pass),
                        radius = n.radius * (1.8f + pass * 1.1f),
                        center = pos
                    )
                }
            }
            drawCircle(
                color = baseColor.copy(alpha = 0.88f),
                radius = n.radius,
                center = pos
            )
        }
    }
}
