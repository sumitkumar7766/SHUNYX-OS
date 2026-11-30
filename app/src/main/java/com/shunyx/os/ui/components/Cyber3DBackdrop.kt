package com.shunyx.os.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.shunyx.os.core.theme.ShunyxTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight GPU-accelerated 3D hacker backdrop rendered in a single Canvas pass:
 * 1) 3D perspective cyberspace floor & ceiling grid
 * 2) Rotating 3D wireframe octahedron with perspective projection
 * 3) Subtle holographic laser scanline sweep
 */
@Composable
fun Cyber3DBackdrop(
    enabled: Boolean = true,
    batterySaverProfile: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!enabled || batterySaverProfile) return

    val colors = ShunyxTheme.colors
    val transition = rememberInfiniteTransition(label = "cyber3d")

    val rotationAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation3d"
    )

    val gridPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gridPhase"
    )

    val scanProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanLine"
    )

    // Pre-allocated octahedron vertices and edges (zero GC churn per frame)
    val vertices = remember {
        arrayOf(
            floatArrayOf(0f, -1.25f, 0f),
            floatArrayOf(1f, 0f, 0f),
            floatArrayOf(0f, 0f, 1f),
            floatArrayOf(-1f, 0f, 0f),
            floatArrayOf(0f, 0f, -1f),
            floatArrayOf(0f, 1.25f, 0f)
        )
    }
    val edges = remember {
        arrayOf(
            intArrayOf(0, 1), intArrayOf(0, 2), intArrayOf(0, 3), intArrayOf(0, 4),
            intArrayOf(5, 1), intArrayOf(5, 2), intArrayOf(5, 3), intArrayOf(5, 4),
            intArrayOf(1, 2), intArrayOf(2, 3), intArrayOf(3, 4), intArrayOf(4, 1)
        )
    }
    val projectedX = remember { FloatArray(6) }
    val projectedY = remember { FloatArray(6) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.42f
        val vanishX = w * 0.5f
        val neon = colors.cyberGreen

        // 1. 3D Perspective Cyberspace Floor & Ceiling Grid
        val rays = 8
        for (i in -rays..rays) {
            val spread = i.toFloat() / rays.toFloat()
            val bottomX = vanishX + spread * w * 1.45f
            drawLine(
                color = neon.copy(alpha = 0.08f),
                start = Offset(vanishX, horizonY),
                end = Offset(bottomX, h),
                strokeWidth = 1f
            )
            drawLine(
                color = neon.copy(alpha = 0.05f),
                start = Offset(vanishX, horizonY),
                end = Offset(bottomX, 0f),
                strokeWidth = 1f
            )
        }

        val depthSteps = 7
        for (step in 0 until depthSteps) {
            val t = ((step + gridPhase) / depthSteps.toFloat()).coerceIn(0f, 1f)
            // Exponential perspective spacing
            val depth = t * t
            val floorY = horizonY + depth * (h - horizonY)
            val ceilY = horizonY - depth * horizonY
            val alpha = 0.04f + 0.09f * depth

            drawLine(
                color = neon.copy(alpha = alpha),
                start = Offset(0f, floorY),
                end = Offset(w, floorY),
                strokeWidth = 1f
            )
            drawLine(
                color = neon.copy(alpha = alpha * 0.7f),
                start = Offset(0f, ceilY),
                end = Offset(w, ceilY),
                strokeWidth = 1f
            )
        }

        // 2. Rotating 3D Wireframe Octahedron
        val cosY = cos(rotationAngle)
        val sinY = sin(rotationAngle)
        val tiltX = 0.45f + 0.15f * sin(rotationAngle)
        val cosX = cos(tiltX)
        val sinX = sin(tiltX)
        val scale = minOf(w, h) * 0.28f
        val centerX = w * 0.5f
        val centerY = h * 0.36f
        val camDist = 3.2f

        for (i in vertices.indices) {
            val vx = vertices[i][0]
            val vy = vertices[i][1]
            val vz = vertices[i][2]

            // Rotate around Y
            val x1 = vx * cosY - vz * sinY
            val z1 = vx * sinY + vz * cosY

            // Rotate around X
            val y2 = vy * cosX - z1 * sinX
            val z2 = vy * sinX + z1 * cosX

            val perspective = camDist / (camDist + z2)
            projectedX[i] = centerX + x1 * scale * perspective
            projectedY[i] = centerY + y2 * scale * perspective
        }

        for (edge in edges) {
            val a = edge[0]
            val b = edge[1]
            drawLine(
                color = neon.copy(alpha = 0.16f),
                start = Offset(projectedX[a], projectedY[a]),
                end = Offset(projectedX[b], projectedY[b]),
                strokeWidth = 1.4f
            )
        }

        // 3. Holographic Laser Scanline Sweep
        val scanY = h * scanProgress
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    neon.copy(alpha = 0.10f),
                    Color.Transparent
                ),
                startY = (scanY - 28f).coerceAtLeast(0f),
                endY = (scanY + 28f).coerceAtMost(h)
            ),
            topLeft = Offset(0f, (scanY - 28f).coerceAtLeast(0f)),
            size = androidx.compose.ui.geometry.Size(w, 56f)
        )
    }
}
