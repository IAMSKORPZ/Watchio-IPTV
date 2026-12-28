package com.iamskorpz.watchioiptv.ui.theme

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun NewYearSky(animate: Boolean, home: Boolean = false) {
    val preset = WatchioBuiltInThemes.NewYearsEve.colors
    val gold = preset.accent.toComposeColor()
    val champagne = preset.focusOutline.toComposeColor()
    val sky = remember {
        Brush.verticalGradient(listOf(Color(0xFF101E40), preset.appBackground.toComposeColor(), Color(0xFF090E20)))
    }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(sky).drawWithCache {
        val stars = List(72) { i ->
            Offset(size.width * ((i * 37 + 5) % 101) / 101, size.height * ((i * 61 + 9) % 103) / 103)
        }
        onDrawBehind {
            stars.forEachIndexed { i, point ->
                drawCircle(champagne, if (i % 5 == 0) 1.6f else 1f, point, alpha = 0.4f)
            }
        }
    }) {
        val edge = minOf(maxWidth, maxHeight) * 0.53f
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val running = animate && LocalWindowInfo.current.isWindowFocused
        // Inactive bursts clear once, then keep the same phase until their next launch.
        val leftPhase = remember(running) { mutableFloatStateOf(0.55f) }
        val rightPhase = remember(running) { mutableFloatStateOf(0.55f) }
        if (running) LaunchedEffect(lifecycle) {
            val motion = coroutineContext[MotionDurationScale]
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val start = SystemClock.uptimeMillis()
                while (isActive) {
                    if ((motion?.scaleFactor ?: 1f) <= 0f) {
                        leftPhase.floatValue = 0.55f
                        rightPhase.floatValue = 0.55f
                        delay(1000)
                    } else {
                        val elapsed = SystemClock.uptimeMillis() - start
                        leftPhase.floatValue = burstPhase(elapsed, 0L)
                        rightPhase.floatValue = burstPhase(elapsed, 3000L)
                        delay(64)
                    }
                }
            }
        }
        val left = if (home) BiasAlignment(-0.45f, -0.9f) else Alignment.TopStart
        val right = if (home) BiasAlignment(0.45f, 0.85f) else Alignment.BottomEnd
        Burst(Modifier.align(left).size(edge), gold, champagne, home) { leftPhase.floatValue }
        Burst(Modifier.align(right).size(edge), Color(0xFFACA1FF), champagne, home) { rightPhase.floatValue }
    }
}

internal fun burstPhase(elapsedMs: Long, offsetMs: Long): Float =
    ((elapsedMs + offsetMs) % 6000L).coerceAtMost(2900L) / 2900f

@Composable
private fun Burst(modifier: Modifier, tint: Color, highlight: Color, home: Boolean, readPhase: () -> Float) {
    Box(modifier.graphicsLayer().drawWithCache {
        val rays = List(28) { i ->
            val angle = i * 2 * Math.PI / 28 + 0.12
            val radius = size.minDimension * (0.31f + (i * 7 % 11) * 0.014f)
            Offset(cos(angle).toFloat(), sin(angle).toFloat()) * radius
        }
        val glow = Brush.radialGradient(listOf(tint.copy(alpha = 0.16f), Color.Transparent),
            Offset(size.width / 2, size.height / 2), size.minDimension / 2)
        val stroke = (size.minDimension / (if (home) 155f else 210f)).coerceAtLeast(1f)
        onDrawBehind {
            val phase = readPhase()
            if (phase >= 1f) return@onDrawBehind
            val spread = phase * (2f - phase)
            val fade = (phase * 6f).coerceAtMost(1f) * (if (home) 1f - phase * phase else 1f - phase)
            val origin = center + Offset(0f, size.height * (phase * phase * 0.12f - 0.055f))
            drawRect(glow, alpha = fade)
            rays.forEachIndexed { i, ray ->
                val color = if (i % 3 == 0) highlight else tint
                val tip = origin + ray * spread
                drawLine(color, origin + ray * (spread * 0.65f), tip, stroke, StrokeCap.Round, alpha = fade * 0.56f)
                drawCircle(color, stroke * 1.3f, tip, alpha = fade * 0.92f)
            }
        }
    })
}

internal const val NewYearHomeOpacity = 0.72f

enum class BrowseLayer(val opacity: Float) {
    OuterPanel(NewYearHomeOpacity),
    Panel(NewYearHomeOpacity),
    // A nested row already has the panel behind it. Avoid stacking two dark fills.
    Row(0.24f),
}

internal fun Color.browseFill(
    presetId: String,
    layer: BrowseLayer?,
    focused: Boolean = false,
    selected: Boolean = false,
): Color {
    if (layer == null || presetId != WatchioBuiltInThemes.NewYearsEve.id) return this
    return copy(alpha = when {
        focused -> 1f
        selected -> 0.84f
        else -> layer.opacity
    })
}

@Composable
internal fun Color.browsePanel(focused: Boolean = false, selected: Boolean = false): Color {
    val id = LocalWatchioAppearance.current.id
    if (id != WatchioBuiltInThemes.NewYearsEve.id) return this
    val colors = LocalWatchioColors.current
    val base = when {
        focused -> colors.focusedSurface
        selected -> colors.selectedCardSurface
        else -> this
    }
    return base.browseFill(id, BrowseLayer.Panel, focused, selected)
}

internal fun Modifier.newYearHomeTrim(
    enabled: Boolean,
    radiusDp: androidx.compose.ui.unit.Dp = WatchioBuiltInThemes.NewYearsEve.controls.cornerRadiusDp.dp,
    sparkles: Boolean = true,
): Modifier = if (!enabled) this else drawWithCache {
    val gold = WatchioBuiltInThemes.NewYearsEve.colors.accent.toComposeColor()
    val rim = Brush.linearGradient(listOf(gold.copy(alpha = 0.8f), gold.copy(alpha = 0.12f), gold.copy(alpha = 0.72f)))
    val line = 1.dp.toPx()
    val radius = CornerRadius((radiusDp.toPx() - line).coerceAtLeast(0f))
    val stroke = Stroke(2 * line)
    val bounds = androidx.compose.ui.geometry.Size(size.width - stroke.width, size.height - stroke.width)
    val points = listOf(Offset(size.width * 0.18f, 3 * line), Offset(size.width * 0.83f, size.height - 3 * line))
    onDrawWithContent {
        drawContent()
        if (bounds.width <= 0f || bounds.height <= 0f) return@onDrawWithContent
        drawRoundRect(rim, topLeft = Offset(line, line), size = bounds, cornerRadius = radius, style = stroke)
        if (!sparkles) return@onDrawWithContent
        for (point in points) {
            val dx = Offset(6 * line, 0f)
            val dy = Offset(0f, 4 * line)
            drawCircle(gold, 6 * line, point, alpha = 0.15f)
            drawLine(gold, point - dx, point + dx, line, StrokeCap.Round)
            drawLine(gold, point - dy, point + dy, line, StrokeCap.Round)
        }
    }
}
