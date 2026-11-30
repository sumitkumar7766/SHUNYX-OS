package com.shunyx.os.ui.components

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.domain.model.MatrixPowerMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val MATRIX_GLYPHS = "01SHUNYX<>[]{}/+=*"
private const val MAX_COLUMNS = 18

@Composable
fun MatrixBackground(
    enabled: Boolean,
    powerMode: MatrixPowerMode = MatrixPowerMode.LOW,
    batterySaverProfile: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val effectivelyEnabled = enabled && !batterySaverProfile && powerMode != MatrixPowerMode.OFF

    var isForeground by remember(lifecycleOwner) {
        mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isForeground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    if (!effectivelyEnabled) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.backgroundPrimary)
        )
        return
    }

    val activeColumns = if (powerMode == MatrixPowerMode.LOW) 11 else MAX_COLUMNS
    val trailLength = if (powerMode == MatrixPowerMode.LOW) 4 else 5
    val frameIntervalMs = if (powerMode == MatrixPowerMode.LOW) 85L else 55L
    val maxAlpha = if (powerMode == MatrixPowerMode.LOW) 0.11f else 0.18f

    val textMeasurer = rememberTextMeasurer()
    val glyphColor = colors.cyberGreen
    val glyphLayouts: List<TextLayoutResult> = remember(textMeasurer, glyphColor) {
        val style = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = glyphColor
        )
        MATRIX_GLYPHS.map { ch ->
            textMeasurer.measure(text = ch.toString(), style = style)
        }
    }

    val columnOffsets = remember {
        FloatArray(MAX_COLUMNS) { idx -> ((idx * 37) % 100) / 100f }
    }
    val columnSpeeds = remember {
        FloatArray(MAX_COLUMNS) { idx -> 0.0045f + (idx % 5) * 0.0014f }
    }
    val columnSeeds = remember {
        IntArray(MAX_COLUMNS) { idx -> (idx * 7 + 3) % MATRIX_GLYPHS.length }
    }

    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(effectivelyEnabled, isForeground, reduceMotion, isInspection, frameIntervalMs, activeColumns) {
        if (!effectivelyEnabled || !isForeground || reduceMotion || isInspection) return@LaunchedEffect
        while (isActive) {
            delay(frameIntervalMs)
            for (col in 0 until activeColumns) {
                var next = columnOffsets[col] + columnSpeeds[col]
                if (next > 1.25f) {
                    next = -0.2f
                    columnSeeds[col] = (columnSeeds[col] + 5) % MATRIX_GLYPHS.length
                }
                columnOffsets[col] = next
            }
            frameTick = (frameTick + 1) and 0x3FFFFFFF
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary)
    ) {
        val tickSnapshot = frameTick
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val colSpacing = width / activeColumns
        val stepY = 22.dp.toPx()

        for (col in 0 until activeColumns) {
            val x = col * colSpacing + colSpacing * 0.3f
            val headY = columnOffsets[col] * height
            val baseSeed = columnSeeds[col] + (tickSnapshot / 8)

            for (trail in 0 until trailLength) {
                val y = headY - trail * stepY
                if (y < -stepY || y > height) continue

                val glyphIndex = (baseSeed + trail * 3) % glyphLayouts.size
                val alpha = when (trail) {
                    0 -> maxAlpha
                    1 -> maxAlpha * 0.7f
                    2 -> maxAlpha * 0.45f
                    else -> maxAlpha * 0.25f
                }
                val tint: Color = if (trail == 0) colors.cyberGreen else colors.cyberGreenDim
                drawText(
                    textLayoutResult = glyphLayouts[glyphIndex],
                    color = tint.copy(alpha = alpha),
                    topLeft = Offset(x, y)
                )
            }
        }
    }
}
