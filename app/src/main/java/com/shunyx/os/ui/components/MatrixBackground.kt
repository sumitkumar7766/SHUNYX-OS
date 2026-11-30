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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shunyx.os.core.theme.ShunyxTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val MATRIX_GLYPHS = "01SHUNYX<>[]{}/+=*"
private const val COLUMN_COUNT = 16
private const val TRAIL_LENGTH = 5
private const val FRAME_INTERVAL_MS = 55L

@Composable
fun MatrixBackground(
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val lifecycleOwner = LocalLifecycleOwner.current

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

    if (!enabled) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.backgroundPrimary)
        )
        return
    }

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
        FloatArray(COLUMN_COUNT) { idx -> ((idx * 37) % 100) / 100f }
    }
    val columnSpeeds = remember {
        FloatArray(COLUMN_COUNT) { idx -> 0.0045f + (idx % 5) * 0.0014f }
    }
    val columnSeeds = remember {
        IntArray(COLUMN_COUNT) { idx -> (idx * 7 + 3) % MATRIX_GLYPHS.length }
    }

    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(enabled, isForeground, reduceMotion, isInspection) {
        if (!enabled || !isForeground || reduceMotion || isInspection) return@LaunchedEffect
        while (isActive) {
            delay(FRAME_INTERVAL_MS)
            for (col in 0 until COLUMN_COUNT) {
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
        // Read frameTick inside draw scope so only Canvas redraws each tick.
        val tickSnapshot = frameTick
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val colSpacing = width / COLUMN_COUNT
        val stepY = 22.dp.toPx()

        for (col in 0 until COLUMN_COUNT) {
            val x = col * colSpacing + colSpacing * 0.3f
            val headY = columnOffsets[col] * height
            val baseSeed = columnSeeds[col] + (tickSnapshot / 8)

            for (trail in 0 until TRAIL_LENGTH) {
                val y = headY - trail * stepY
                if (y < -stepY || y > height) continue

                val glyphIndex = (baseSeed + trail * 3) % glyphLayouts.size
                val alpha = when (trail) {
                    0 -> 0.16f
                    1 -> 0.11f
                    2 -> 0.08f
                    else -> 0.045f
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
