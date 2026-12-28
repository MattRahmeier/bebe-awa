package com.cemcakmak.hydrotracker.ui.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** True while the optional Frutiger Aero look is selected. */
val LocalAero = staticCompositionLocalOf { false }

internal val AeroLightSky = listOf(Color(0xFFBFE6FF), Color(0xFFD9F7F4), Color(0xFFE6F8E4))
internal val AeroDarkSky = listOf(Color(0xFF04263F), Color(0xFF053438), Color(0xFF0B2E1F))

internal val AeroLightColorScheme = HydroLightColorScheme.copy(
    primary = Color(0xFF005A8C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA9DCFF),
    onPrimaryContainer = Color(0xFF001D31),
    secondary = Color(0xFF00605A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB5F0E8),
    onSecondaryContainer = Color(0xFF00201D),
    tertiary = Color(0xFF2E6A30),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFB3F2AC),
    onTertiaryContainer = Color(0xFF002204),
    background = Color(0xFFEEF8FF),
    onBackground = Color(0xFF0B1D2A),
    surface = Color(0xFFEEF8FF),
    onSurface = Color(0xFF0B1D2A),
    surfaceVariant = Color(0xFFD6EAF7),
    onSurfaceVariant = Color(0xFF2F4350),
    surfaceTint = Color(0xFF005A8C),
    outline = Color(0xFF5F7686),
    outlineVariant = Color(0xFFB5CEDD),
    surfaceBright = Color(0xFFEEF8FF),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6FCFF),
    surfaceContainer = Color(0xFFE8F5FF),
    surfaceContainerHigh = Color(0xFFDFF0FC),
    surfaceContainerHighest = Color(0xFFD6EAF7),
)

internal val AeroDarkColorScheme = HydroDarkColorScheme.copy(
    primary = Color(0xFF8FD0FF),
    onPrimary = Color(0xFF00344F),
    primaryContainer = Color(0xFF004B70),
    onPrimaryContainer = Color(0xFFCBE6FF),
    secondary = Color(0xFF7FD8CD),
    onSecondary = Color(0xFF003732),
    secondaryContainer = Color(0xFF00504A),
    onSecondaryContainer = Color(0xFF9DF2E7),
    tertiary = Color(0xFF98D593),
    onTertiary = Color(0xFF00390A),
    tertiaryContainer = Color(0xFF145218),
    onTertiaryContainer = Color(0xFFB3F2AC),
    background = Color(0xFF071C2B),
    onBackground = Color(0xFFE4F3FF),
    surface = Color(0xFF071C2B),
    onSurface = Color(0xFFE4F3FF),
    surfaceVariant = Color(0xFF2A4252),
    onSurfaceVariant = Color(0xFFBCD3E0),
    surfaceTint = Color(0xFF8FD0FF),
    outline = Color(0xFF86A0B0),
    outlineVariant = Color(0xFF2A4252),
    surfaceBright = Color(0xFF2A4252),
    surfaceContainerLowest = Color(0xFF04131F),
    surfaceContainerLow = Color(0xFF0C2435),
    surfaceContainer = Color(0xFF102B3E),
    surfaceContainerHigh = Color(0xFF163447),
    surfaceContainerHighest = Color(0xFF1E3E52),
)

/** Bubble positions as (x fraction, y fraction, radius dp). Static on purpose. */
private val Bubbles = listOf(
    Triple(0.08f, 0.14f, 26f), Triple(0.90f, 0.09f, 44f), Triple(0.80f, 0.34f, 12f),
    Triple(0.05f, 0.52f, 16f), Triple(0.95f, 0.63f, 30f), Triple(0.18f, 0.83f, 40f),
    Triple(0.66f, 0.92f, 18f),
)

/** Screen background: the plain theme colour, or the Aero sky with bubbles. */
@Composable
fun Modifier.homeBackground(): Modifier {
    val base = MaterialTheme.colorScheme.background
    // Pure black (AMOLED) wins over the sky.
    if (!LocalAero.current || base == Color.Black) return background(base)
    val dark = base.luminance() < 0.5f
    val sky = if (dark) AeroDarkSky else AeroLightSky
    val bubble = Color.White.copy(alpha = if (dark) 0.06f else 0.35f)
    return drawBehind {
        drawRect(Brush.verticalGradient(sky))
        Bubbles.forEach { (x, y, radius) ->
            val centre = Offset(size.width * x, size.height * y)
            val r = radius.dp.toPx()
            drawCircle(bubble, r, centre)
            drawCircle(bubble, r, centre, style = Stroke(1.5.dp.toPx()))
            drawCircle(bubble, r * 0.22f, centre - Offset(r * 0.4f, r * 0.4f))
        }
    }
}

/**
 * Glass highlight over the top half, drawn behind the content. Apply after the surface's own
 * background and clip. The alpha is kept low so white-on-primary text stays at 4.5:1.
 */
@Composable
fun Modifier.aeroGloss(): Modifier {
    if (!LocalAero.current) return this
    return drawBehind {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.04f)),
                endY = size.height / 2,
            ),
            size = Size(size.width, size.height / 2),
        )
    }
}
