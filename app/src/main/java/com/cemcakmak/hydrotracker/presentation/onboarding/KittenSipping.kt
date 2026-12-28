package com.cemcakmak.hydrotracker.presentation.onboarding

import com.cemcakmak.hydrotracker.presentation.common.LogoShape
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.sin

private fun path(data: String) = PathParser().parsePathString(data).toPath()

/** Same shapes and colours as drawable/ic_launcher_foreground.xml: change both together. */
private class Kitten {
    val body = path("M38,55C31,66 28,80 28,125H80C80,80 77,66 70,55Z")
    val ears = path("M33.5,43L32,22.5Q32.3,19.4 35.2,20.8L50,29.5ZM74.5,43L76,22.5Q75.7,19.4 72.8,20.8L58,29.5Z")
    val innerEars = path("M36.6,34L35.8,25.6L43.5,30ZM71.4,34L72.2,25.6L64.5,30Z")
    val head = path("M54,27C67,27 77,34.5 77,45C77,56 66,61.5 54,61.5C42,61.5 31,56 31,45C31,34.5 41,27 54,27Z")
    val patches = path("M51.2,27.1C39.5,28 31,35 31,45C31,47.6 31.7,49.9 32.9,51.8C41,52 48.5,47.5 50.2,39.5C51,35.5 51.3,31 51.2,27.1ZM56.8,27.1C68.5,28 77,35 77,45C77,47.6 76.3,49.9 75.1,51.8C67,52 59.5,47.5 57.8,39.5C57,35.5 56.7,31 56.8,27.1Z")
    val stripes = path("M41.5,29.5Q43.2,33 42.6,36M36.2,33.2Q38.6,36 38.6,39M66.5,29.5Q64.8,33 65.4,36M71.8,33.2Q69.4,36 69.4,39")
    val closedEyes = path("M37.5,44.5Q41.5,48.8 45.8,45M70.5,44.5Q66.5,48.8 62.2,45")
    val nose = path("M51.2,50.6H56.8Q57.4,50.9 57,51.5L54.6,53.8Q54,54.3 53.4,53.8L51,51.5Q50.6,50.9 51.2,50.6Z")
    val cup = path("M47,70H77L74.4,96.5Q74.2,98.5 72.2,98.5H51.8Q49.8,98.5 49.6,96.5Z")
    val cupOutline = path("M47,70L49.6,96.5Q49.8,98.5 51.8,98.5H72.2Q74.2,98.5 74.4,96.5L77,70") // open at the top
    val shine = path("M54.8,83.5L55.5,91")
    val straw = path("M54,56.2L60.2,59.2Q62.6,60.4 62.7,63L63.8,91")
    val strawFromCup = PathMeasure().apply { setPath(path("M63.8,91L62.7,63Q62.6,60.4 60.2,59.2L54,56.2"), false) }
    val toes = path("M50.4,80.8H53M50.4,84.2H53")
}

private val Fur = Color(0xFF4F6076)
private val Slate = Color(0xFF9CACBE)
private val Coral = Color(0xFFF6BBAE)
private val Straw = Color(0xFFE98F7E)
private val Water = Color(0x9E4F9AA8) // translucent, so the straw shows through
private val Glass = Color(0xFFE4F1F6)
private val Sky = Color(0xFFA5CADF)

/**
 * The logo coming alive: the kitten looks on, lifts the cup into view and drinks through the straw.
 * Tapping plays it again. With system animations off it is simply the logo.
 */
@Composable
internal fun KittenSipping(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val still = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val kitten = remember { Kitten() }
    val lift = remember { Animatable(if (still) 1f else 0f) }
    val sip = remember { Animatable(0f) }
    var plays by remember { mutableIntStateOf(0) }

    LaunchedEffect(plays) {
        if (still) return@LaunchedEffect
        sip.snapTo(0f)
        lift.snapTo(0f)
        lift.animateTo(1f, tween(1400, delayMillis = 700, easing = FastOutSlowInEasing))
        sip.animateTo(1f, tween(4000, delayMillis = 250, easing = LinearEasing))
    }

    Canvas(
        modifier
            .clip(LogoShape)
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = !still) { plays++ }
    ) {
        drawRect(Sky)
        // the launcher shows the central 72 of 108 units, with the drawing scaled by 0.86
        val unit = size.minDimension / 72f * 0.86f
        withTransform({
            translate(center.x - 54f * unit, center.y - 54f * unit)
            scale(unit, unit, Offset.Zero)
        }) {
            drawKitten(kitten, closed = ((lift.value - 0.75f) * 4f).coerceIn(0f, 1f))
            withTransform({
                translate(0f, (1f - lift.value) * 48f)
                rotate((1f - lift.value) * 14f, Offset(62f, 98f))
            }) { drawCup(kitten, sip.value) }
        }
    }
}

private fun line(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.drawKitten(k: Kitten, closed: Float) {
    drawPath(k.body, Color.White)
    drawPath(k.ears, Fur)
    drawPath(k.innerEars, Coral)
    drawPath(k.head, Color.White)
    drawPath(k.patches, Fur)
    drawPath(k.stripes, Slate, style = line(1.8f))
    // round eyes looking at the cup, which close as the straw reaches the mouth
    for (x in floatArrayOf(41.6f, 66.4f)) {
        val h = 8.4f * (1f - closed)
        if (h > 1f) {
            drawOval(Color.White, Offset(x - 4f, 45.4f - h / 2), Size(8f, h))
            drawOval(Color(0xFF24364A), Offset(x - 2f, 46.4f - h * 0.32f), Size(5f, h * 0.64f))
        }
    }
    drawPath(k.closedEyes, Color.White, alpha = ((closed - 0.8f) * 5f).coerceIn(0f, 1f), style = line(2.2f))
    drawPath(k.nose, Coral)
}

private fun DrawScope.drawCup(k: Kitten, sip: Float) {
    drawPath(k.cup, Glass)
    drawPath(k.straw, Straw, style = line(3.6f))
    if (sip > 0f && sip < 1f) drawSippedWater(k, sip)
    clipPath(k.cup) {
        val level = 79.5f + sip * 11f
        val wave = Path().apply {
            moveTo(46f, 99f)
            for (i in 0..16) {
                val x = 46f + i * 2f
                lineTo(x, level + sin(x / 26f * 2 * PI + sip * 4 * PI).toFloat() * 1.1f)
            }
            lineTo(78f, 99f)
            close()
        }
        drawPath(wave, Water)
    }
    drawPath(k.shine, Color.White, style = line(2.4f))
    drawPath(k.cupOutline, Fur, style = line(1.8f))
    val paw = Offset(41.5f, 77.1f)
    val pawSize = Size(12.8f, 10.8f)
    val round = CornerRadius(6.4f, 5.4f)
    drawRoundRect(Color.White, paw, pawSize, round)
    drawRoundRect(Slate, paw, pawSize, round, style = Stroke(1.2f))
    drawPath(k.toes, Slate, style = line(1.2f))
}

/** Water climbing inside the straw, then draining at the end. */
private fun DrawScope.drawSippedWater(k: Kitten, sip: Float) {
    val length = k.strawFromCup.length
    val inStraw = Path()
    k.strawFromCup.getSegment(
        length * ((sip - 0.88f) / 0.12f).coerceIn(0f, 1f),
        length * (sip / 0.15f).coerceIn(0f, 1f),
        inStraw, true
    )
    drawPath(inStraw, Glass, style = line(1.5f))
}
