package com.cemcakmak.hydrotracker.presentation.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

/** The rounded square of the kitten logo: the one shape used behind every icon. */
val LogoShape = RoundedCornerShape(percent = 28)

@Composable
fun LogoBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    color: Color = MaterialTheme.colorScheme.primaryContainer
) {
    Surface(modifier.size(size), shape = LogoShape, color = color, contentColor = contentColorFor(color)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(size * 0.54f))
        }
    }
}

/** Rises softly into place once, each [index] a little after the previous one. */
fun Modifier.riseIn(index: Int): Modifier = composed {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(120L + index * 70L)
        shown.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow))
    }
    graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        translationY = (1f - shown.value) * 40.dp.toPx()
    }
}

/** Horizontal swipes the content did not use itself, such as in a carousel, change screens. */
fun Modifier.swipeScreens(enabled: Boolean = true, onNext: () -> Unit, onPrevious: () -> Unit): Modifier = composed {
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    if (!enabled) this else pointerInput(Unit) {
        var dragged = 0f
        detectHorizontalDragGestures(
            onDragStart = { dragged = 0f },
            onDragEnd = { if (abs(dragged) > 56.dp.toPx()) if (dragged < 0) next() else previous() }
        ) { _, amount -> dragged += amount }
    }
}
