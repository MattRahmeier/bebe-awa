package com.cemcakmak.hydrotracker.presentation.drink

import androidx.compose.ui.res.painterResource
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.cemcakmak.hydrotracker.R
import com.cemcakmak.hydrotracker.data.models.VolumeUnit
import com.cemcakmak.hydrotracker.data.repository.UserRepository
import com.cemcakmak.hydrotracker.utils.VolumeUnitConverter
import kotlin.math.roundToInt
import kotlin.random.Random

private val DeepWater = Color(0xFF04202E)
private val Abyss = Color(0xFF020C16)
private val Aqua = Color(0xFF7FE3F5)

private val VESSEL_NAMES = intArrayOf(
    R.string.drink_vessel_glass,
    R.string.drink_vessel_bottle,
    R.string.drink_vessel_gallon,
    R.string.drink_vessel_mug,
    R.string.drink_vessel_carafe,
)

/**
 * The "loading screen" shown after logging a drink. Progress values are fractions of the daily goal.
 * It never dismisses itself: only the button or system Back do.
 */
@Composable
fun DrinkScene(amountMl: Double, progressBefore: Float, progressAfter: Float, onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)
    LightSystemBarIcons()

    val context = LocalContext.current
    val profile by remember { UserRepository(context).userProfile }.collectAsState(initial = null)
    val amount = VolumeUnitConverter.format(context, amountMl, profile?.volumeUnit ?: VolumeUnit.MILLILITRES)

    val still = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val progress = remember { Animatable(if (still) progressAfter else progressBefore) }
    LaunchedEffect(progressAfter) {
        if (still) progress.snapTo(progressAfter)
        else progress.animateTo(progressAfter, tween(8000, delayMillis = 300, easing = FastOutSlowInEasing))
    }
    // read only while drawing, so a new frame redraws without recomposing
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        if (still) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time.floatValue = (it - start) / 1e9f }
    }
    val filling by remember(progressAfter) { derivedStateOf { progress.value != progressAfter } }
    val percent by remember { derivedStateOf { (progress.value * 100).roundToInt() } }

    val vessel = rememberSaveable { Random.nextInt(VESSELS.size) }
    val renderer = remember(vessel) { VesselRenderer(VESSELS[vessel]) }
    val description = stringResource(
        R.string.drink_scene_description,
        stringResource(VESSEL_NAMES[vessel]),
        (progressAfter * 100).roundToInt(),
    )

    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(lerp(DeepWater, primary, 0.2f), DeepWater, Abyss)))
            // nothing behind the scene may receive taps
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Bubbles(time = { time.floatValue })

        val object3d: @Composable (Modifier) -> Unit = { modifier ->
            Canvas(modifier.semantics { contentDescription = description }) {
                val t = time.floatValue
                drawIntoCanvas {
                    renderer.draw(
                        it.nativeCanvas, size.width, size.height,
                        // one turn every 16 s; the still pose shows the label and handle
                        angle = 0.6f + t * 0.39f, level = progress.value, time = t,
                    )
                }
            }
        }
        val header: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.drink_amount_added, amount),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.drink_goal_percent, percent),
                    style = MaterialTheme.typography.titleLarge,
                    color = Aqua,
                    textAlign = TextAlign.Center,
                )
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            if (maxWidth > maxHeight) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    object3d(Modifier.weight(1f).fillMaxHeight())
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Column(
                            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            header()
                            TipCard(filling, Modifier.padding(top = 12.dp))
                        }
                        ContinueButton(onDismiss)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    header()
                    object3d(Modifier.weight(1f).fillMaxWidth())
                    // capped so large fonts scroll the tip instead of squeezing out the object
                    Column(Modifier.heightIn(max = this@BoxWithConstraints.maxHeight * 0.5f).verticalScroll(rememberScrollState())) {
                        TipCard(filling)
                    }
                    ContinueButton(onDismiss)
                }
            }
        }
    }
}

@Composable
private fun TipCard(filling: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val silly = stringArrayResource(R.array.drink_tips_silly)
    val facts = stringArrayResource(R.array.drink_tips_facts)
    // The texts come with the app; the videos need internet, so offline they are left out.
    val online = remember { isOnline(context) }
    val texts = silly.size + facts.size
    val total = texts + if (online) WATER_MUSIC.size else 0
    var index by rememberSaveable { mutableIntStateOf(Random.nextInt(total)) }

    Surface(
        modifier = modifier.widthIn(max = 520.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Color.White.copy(alpha = 0.10f),
        contentColor = Color.White,
    ) {
        Row(Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(if (filling) R.string.drink_filling else R.string.drink_filled), style = MaterialTheme.typography.labelLarge, color = Aqua)
            val tip = when {
                index < silly.size -> silly[index]
                index < texts -> facts[index - silly.size]
                else -> stringResource(R.string.drink_music_invite)
            }
            Text(tip, style = MaterialTheme.typography.bodyLarge)
            WATER_MUSIC.getOrNull(index - texts)?.let { video -> key(video) { TipVideo(video) } }
        }
        IconButton(onClick = { index = (index + 1 + Random.nextInt(total - 1)) % total }) {
            Icon(painterResource(R.drawable.double_chevron_right), stringResource(R.string.drink_next_tip), tint = Aqua)
        }
        }
    }
}

@Composable
private fun ColumnScope.ContinueButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .padding(top = 12.dp)
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = DeepWater),
    ) {
        Text(stringResource(R.string.drink_continue), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Bubbles(time: () -> Float) {
    Canvas(Modifier.fillMaxSize()) {
        val t = time()
        for (i in 0 until 24) {
            // cheap fixed scatter from the golden ratio
            val seed = (i * 0.618034f) % 1f
            val radius = (2 + i % 5 * 1.5f).dp.toPx()
            val y = 1f - (seed * 7f + t * (0.025f + seed * 0.035f)) % 1f
            drawCircle(
                Color.White.copy(alpha = 0.10f),
                radius,
                Offset(seed * size.width, y * (size.height + 2 * radius) - radius),
            )
        }
    }
}

/** White status and navigation bar icons over the dark water, restored on leave. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        var context = view.context
        while (context is ContextWrapper && context !is Activity) context = context.baseContext
        val controller = (context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        val status = controller?.isAppearanceLightStatusBars
        val navigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (status != null) controller?.isAppearanceLightStatusBars = status
            if (navigation != null) controller?.isAppearanceLightNavigationBars = navigation
        }
    }
}
