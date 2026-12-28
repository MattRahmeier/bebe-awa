package com.cemcakmak.hydrotracker.presentation.home

import android.animation.ValueAnimator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.cemcakmak.hydrotracker.ui.theme.LocalAero
import kotlin.math.PI
import kotlin.math.sin

private const val TWO_PI = (2 * PI).toFloat()

/** A tumbler filled with water up to [progress], with [content] on top of it. */
@Composable
internal fun WaterGlass(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val aero = LocalAero.current
    // "Remove animations" leaves the water still.
    val animate = remember { ValueAnimator.areAnimatorsEnabled() }
    val phase = if (animate) {
        rememberInfiniteTransition(label = "water_wave").animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(tween(durationMillis = 6000, easing = LinearEasing)),
            label = "water_wave_phase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    // Containers are light in light theme and deep in dark theme, so onSurface text reads on both.
    val water = MaterialTheme.colorScheme.primaryContainer
    val backWater = lerp(water, MaterialTheme.colorScheme.primary, 0.2f)
    val empty = MaterialTheme.colorScheme.surfaceContainerLow
    val rim = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .width(184.dp)
            .heightIn(min = 192.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val glass = glassPath(size)
            drawPath(glass, empty)
            clipPath(glass) {
                val fraction = progress().coerceIn(0f, 1f)
                if (fraction > 0f) {
                    val level = size.height * (1f - 0.94f * fraction)
                    val amplitude = 5.dp.toPx()
                    drawWave(level - 2.dp.toPx(), amplitude, phase.value + PI.toFloat(), backWater)
                    drawWave(level + 2.dp.toPx(), amplitude, phase.value, water)
                }
                if (aero) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.18f),
                        topLeft = Offset(size.width * 0.12f, size.height * 0.07f),
                        size = Size(size.width * 0.08f, size.height * 0.75f),
                        cornerRadius = CornerRadius(size.width * 0.04f),
                    )
                }
            }
            drawPath(glass, rim, style = Stroke(3.dp.toPx()))
        }
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

private fun DrawScope.glassPath(size: Size): Path {
    val w = size.width
    val h = size.height
    val taper = w * 0.09f
    val r = 28.dp.toPx()
    return Path().apply {
        moveTo(0f, 0f)
        lineTo(w, 0f)
        lineTo(w - taper, h - r)
        quadraticTo(w - taper - r * 0.1f, h, w - taper - r, h)
        lineTo(taper + r, h)
        quadraticTo(taper + r * 0.1f, h, taper, h - r)
        close()
    }
}

private fun DrawScope.drawWave(level: Float, amplitude: Float, phase: Float, color: Color) {
    val path = Path().apply {
        moveTo(0f, size.height)
        val steps = 32
        for (i in 0..steps) {
            val x = size.width * i / steps
            lineTo(x, level + amplitude * sin(TWO_PI * i / steps + phase))
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}
