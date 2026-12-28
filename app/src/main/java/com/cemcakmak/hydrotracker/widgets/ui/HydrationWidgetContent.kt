package com.cemcakmak.hydrotracker.widgets.ui

import com.cemcakmak.hydrotracker.memes.Memes
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.ContentScale
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.cemcakmak.hydrotracker.MainActivity
import com.cemcakmak.hydrotracker.R
import com.cemcakmak.hydrotracker.utils.VolumeUnitConverter
import com.cemcakmak.hydrotracker.widgets.HydrationWidgetLayout
import com.cemcakmak.hydrotracker.widgets.HydroWidgetColors
import com.cemcakmak.hydrotracker.widgets.HydroWidgetState
import com.cemcakmak.hydrotracker.widgets.resolveHydrationWidgetLayout

/** Adaptive content for the original hydration provider. */
@Composable
internal fun HydrationWidgetContent(state: HydroWidgetState) {
    when (resolveHydrationWidgetLayout(LocalSize.current)) {
        HydrationWidgetLayout.RING_ONLY -> RingOnlyContent(state)
        HydrationWidgetLayout.LINEAR_ONLY -> LinearOnlyContent(state)
        HydrationWidgetLayout.LINEAR_WITH_ACTION -> LinearWithActionContent(state)
        HydrationWidgetLayout.RING_WITH_TWO_ACTIONS -> RingWithTwoActionsContent(state)
        HydrationWidgetLayout.RING_WITH_THREE_ACTIONS -> RingWithThreeActionsContent(state)
    }
}

@Composable
private fun hydrationSurfaceModifier(state: HydroWidgetState): GlanceModifier = GlanceModifier
    .widgetSurface(
        transparent = state.useTransparentBackground,
        pureBlack = state.usePureBlack,
        pureWhite = state.usePureWhite,
    )
    .clickable(actionStartActivity<MainActivity>())

/** The meme of the latest reminder. */
@Composable
private fun MemeTile(state: HydroWidgetState, size: Dp) {
    val context = LocalContext.current
    // Small on purpose: the launcher limits how much bitmap memory a widget may use.
    val bitmap = remember(state.memeKey) { Memes.currentBitmap(context, maxSide = 320) }
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = context.getString(R.string.alarm_meme_description),
        contentScale = ContentScale.Crop,
        modifier = GlanceModifier.size(size).cornerRadius(6.dp),
    )
}

/** Meme and ring next to each other, as large as the area allows. */
@Composable
private fun MemeAndRing(state: HydroWidgetState, width: Dp, height: Dp) {
    val gap = 8.dp
    val side = minOf(height, (width - gap) / 2).coerceAtLeast(24.dp)
    Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
        MemeTile(state, side)
        Spacer(GlanceModifier.width(gap))
        HydrationProgressRing(state = state, size = side, showArcTexts = false)
    }
}

/** 1x1: the ring itself is the first quick-add action. */
@Composable
private fun RingOnlyContent(state: HydroWidgetState) {
    val context = LocalContext.current
    val size = LocalSize.current
    val card = quickAddCardModels(state, count = 1).first()
    val padding = (minOf(size.width, size.height) * 0.06f).coerceIn(2.dp, 8.dp)
    val ringSize = (minOf(size.width, size.height) - (padding * 2)).coerceAtLeast(24.dp)
    val actionDescription = "${hydrationProgressDescription(context, state)}. " +
        quickAddContentDescription(context, state, card)

    Box(
        modifier = GlanceModifier
            .widgetSurface(
                transparent = state.useTransparentBackground,
                pureBlack = state.usePureBlack,
                pureWhite = state.usePureWhite,
            )
            .clickable(quickAddAction(card))
            .padding(padding),
        contentAlignment = Alignment.Center,
    ) {
        HydrationProgressRing(
            state = state,
            size = ringSize,
            showArcTexts = false,
            contentDescription = actionDescription,
        )
    }
}

/** Short two-cell layout: branded header with end-aligned intake/goal, then bar and percentage. */
@Composable
private fun LinearOnlyContent(state: HydroWidgetState) {
    val size = LocalSize.current
    val horizontalPadding = (size.width * 0.04f).coerceIn(6.dp, 14.dp)
    val verticalPadding = linearVerticalPadding(size.height)
    val compactHeader = size.height < 80.dp
    val showHeader = !state.useTransparentBackground
    val contentWidth = size.width - (horizontalPadding * 2)

    Column(
        modifier = hydrationSurfaceModifier(state).padding(
            horizontal = horizontalPadding,
            vertical = verticalPadding,
        ),
    ) {
        if (showHeader) {
            LinearHeader(
                state = state,
                compact = compactHeader,
                availableWidth = contentWidth,
            )
            Spacer(GlanceModifier.height(if (compactHeader) 4.dp else 8.dp))
        }
        Box(
            modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
            contentAlignment = Alignment.Center,
        ) {
            LinearProgressWithPercentage(state, contentWidth)
        }
    }
}

/** Short roomy layout: the same information hierarchy plus the first quick-add action. */
@Composable
private fun LinearWithActionContent(state: HydroWidgetState) {
    val size = LocalSize.current
    val card = quickAddCardModels(state, count = 1).first()
    val horizontalPadding = (size.width * 0.035f).coerceIn(6.dp, 14.dp)
    val verticalPadding = linearVerticalPadding(size.height)
    val compactHeader = size.height < 80.dp
    val contentWidth = size.width - (horizontalPadding * 2)
    val showStatus = size.height >= 100.dp
    val showHeader = !showStatus && !state.useTransparentBackground
    val headerBlock = if (showStatus) {
        statusBlockHeight(state, contentWidth)
    } else {
        linearHeaderBlock(showHeader, compactHeader)
    }
    val bodyHeight = (size.height - (verticalPadding * 2) - headerBlock).coerceAtLeast(16.dp)
    val actionHeight = bodyHeight.coerceAtMost(64.dp)
    val actionWidth = (size.width * 0.28f).coerceIn(72.dp, 120.dp)
    val actionGap = 8.dp
    val progressWidth = contentWidth - actionWidth - actionGap

    Column(
        modifier = hydrationSurfaceModifier(state).padding(
            horizontal = horizontalPadding,
            vertical = verticalPadding,
        ),
    ) {
        if (showStatus) {
            StatusBlock(state, contentWidth)
        } else if (showHeader) {
            LinearHeader(
                state = state,
                compact = compactHeader,
                availableWidth = contentWidth,
            )
            Spacer(GlanceModifier.height(if (compactHeader) 4.dp else 8.dp))
        }
        Row(
            modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                LinearProgressWithPercentage(state, progressWidth)
            }
            Spacer(GlanceModifier.width(actionGap))
            Box(
                modifier = GlanceModifier.width(actionWidth).height(actionHeight),
                contentAlignment = Alignment.Center,
            ) {
                CompactQuickAddCard(
                    card = card,
                    state = state,
                    height = actionHeight,
                    vertical = actionHeight >= 56.dp && actionWidth < 100.dp,
                    availableWidth = actionWidth,
                )
            }
        }
    }
}

private fun linearVerticalPadding(height: Dp): Dp = if (height < 64.dp) {
    2.dp
} else {
    (height * 0.04f).coerceIn(3.dp, 8.dp)
}

private fun linearHeaderBlock(showHeader: Boolean, compact: Boolean): Dp = when {
    !showHeader -> 0.dp
    compact -> WIDGET_COMPACT_HEADER_BLOCK
    else -> WIDGET_HEADER_BLOCK
}

/** Branded header with intake/goal aligned to the opposite end when both labels fit. */
@Composable
private fun LinearHeader(
    state: HydroWidgetState,
    compact: Boolean,
    availableWidth: Dp,
) {
    val context = LocalContext.current
    val compactTypography = compact || availableWidth < 200.dp
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Box(modifier = GlanceModifier.defaultWeight()) {
            WidgetHeader(compact = compactTypography)
        }
        if (availableWidth >= 170.dp) {
            Spacer(GlanceModifier.width(8.dp))
            Text(
                text = hydrationGoalSubtitle(context, state),
                style = TextStyle(
                    color = if (state.isGoalAchieved) {
                        HydroWidgetColors.success(context, state.useDynamicColors)
                    } else {
                        GlanceTheme.colors.onSurfaceVariant
                    },
                    fontSize = if (compactTypography) 10.sp else 11.sp,
                    fontWeight = if (state.isGoalAchieved) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.End,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LinearProgressWithPercentage(
    state: HydroWidgetState,
    availableWidth: Dp,
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val percent = (state.progress * 100).toInt().coerceIn(0, 100)
    val percentLabel = context.getString(R.string.percent_format, "$percent%")
    val gap = when {
        availableWidth < 80.dp -> 2.dp
        availableWidth < 120.dp -> 4.dp
        else -> 8.dp
    }
    val fontSize = (size.height.value * 0.2f).coerceIn(12f, 20f).let { baseSize ->
        if (availableWidth < 80.dp) minOf(baseSize, 14f) else baseSize
    }.sp
    // The launcher renders the TextView, so app-side glyph measurement is only a baseline. Include
    // a fixed safety inset and a digit-count floor to avoid truncation under OEM font/DPI changes.
    val displayMetrics = context.resources.displayMetrics
    val textSizePx = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        fontSize.value,
        displayMetrics,
    )
    val percentageWidth = remember(percentLabel, textSizePx, displayMetrics.density) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val measuredWidth = (paint.measureText(percentLabel) / displayMetrics.density).dp
        val minimumWidth = (fontSize.value * when {
            percent >= 100 -> 3.2f
            percent >= 10 -> 2.5f
            else -> 2.0f
        }).dp
        maxOf(measuredWidth + 8.dp, minimumWidth)
    }
    val barWidth = (availableWidth - percentageWidth - gap).coerceAtLeast(16.dp)
    Row(
        modifier = GlanceModifier.width(availableWidth),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        LinearHydrationProgress(
            state = state,
            width = barWidth,
            height = (size.height * 0.18f).coerceIn(8.dp, 16.dp),
        )
        Spacer(GlanceModifier.width(gap))
        Box(
            modifier = GlanceModifier.width(percentageWidth),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = percentLabel,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}

/** Compact multi-row layout: a ring with two quick-add actions. */
@Composable
private fun RingWithTwoActionsContent(state: HydroWidgetState) {
    val size = LocalSize.current
    val horizontalPadding = (size.width * 0.04f).coerceIn(5.dp, 12.dp)
    val verticalPadding = (size.height * 0.04f).coerceIn(4.dp, 10.dp)
    val contentWidth = (size.width - (horizontalPadding * 2)).coerceAtLeast(48.dp)
    val showStatus = size.height >= 140.dp
    val bodyHeight = (
        size.height - (verticalPadding * 2) -
            if (showStatus) statusBlockHeight(state, contentWidth) else 0.dp
        ).coerceAtLeast(80.dp)
    val cards = quickAddCardModels(state, count = 2)

    Column(
        modifier = hydrationSurfaceModifier(state).padding(
            horizontal = horizontalPadding,
            vertical = verticalPadding,
        ),
    ) {
        if (showStatus) StatusBlock(state, contentWidth)
        if (contentWidth <= bodyHeight * 1.4f) {
            val gap = 4.dp
            val actionsHeight = (bodyHeight * 0.32f).coerceIn(48.dp, 64.dp)
            val ringAreaHeight = bodyHeight - actionsHeight - gap
            Column(modifier = GlanceModifier.fillMaxWidth().height(bodyHeight)) {
                Box(
                    modifier = GlanceModifier.fillMaxWidth().height(ringAreaHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    MemeAndRing(state, contentWidth, ringAreaHeight)
                }
                Spacer(GlanceModifier.height(gap))
                Row(modifier = GlanceModifier.fillMaxWidth().height(actionsHeight)) {
                    cards.forEachIndexed { index, card ->
                        if (index > 0) Spacer(GlanceModifier.width(gap))
                        Box(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                            CompactQuickAddCard(
                                card = card,
                                state = state,
                                height = actionsHeight,
                                vertical = true,
                                showLabel = actionsHeight >= 60.dp && contentWidth >= 160.dp,
                                availableWidth = (contentWidth - gap) / 2,
                            )
                        }
                    }
                }
            }
        } else {
            SideBySideRingAndCards(
                state = state,
                cards = cards,
                contentWidth = contentWidth,
                bodyHeight = bodyHeight,
            )
        }
    }
}

/** Roomy layout: Three cards, arranged around the ring to suit the host bounds. */
@Composable
private fun RingWithThreeActionsContent(state: HydroWidgetState) {
    val size = LocalSize.current
    val horizontalPadding = (size.width * 0.03f).coerceIn(8.dp, 16.dp)
    val verticalPadding = (size.height * 0.05f).coerceIn(5.dp, 10.dp)
    val contentWidth = (size.width - (horizontalPadding * 2)).coerceAtLeast(72.dp)
    val showStatus = size.height >= 140.dp
    val bodyHeight = (
        size.height - (verticalPadding * 2) -
            if (showStatus) statusBlockHeight(state, contentWidth) else 0.dp
        ).coerceAtLeast(96.dp)
    val cards = quickAddCardModels(state, count = 3)

    Column(
        modifier = hydrationSurfaceModifier(state).padding(
            horizontal = horizontalPadding,
            vertical = verticalPadding,
        ),
    ) {
        if (showStatus) StatusBlock(state, contentWidth)
        if (contentWidth >= bodyHeight * 1.15f) {
            SideBySideRingAndCards(
                state = state,
                cards = cards,
                contentWidth = contentWidth,
                bodyHeight = bodyHeight,
            )
        } else {
            StackedRingAndCards(
                state = state,
                cards = cards,
                contentWidth = contentWidth,
                bodyHeight = bodyHeight,
            )
        }
    }
}

@Composable
private fun SideBySideRingAndCards(
    state: HydroWidgetState,
    cards: List<QuickAddCardModel>,
    contentWidth: Dp,
    bodyHeight: Dp,
) {
    val gap = 8.dp
    val memeSize = minOf(bodyHeight, contentWidth * 0.4f)
    val rest = contentWidth - memeSize - gap
    // Without room for three columns the amounts above already tell the progress.
    val showRing = rest >= 160.dp
    val ringSize = if (showRing) minOf(bodyHeight, (rest - gap) * 0.46f) else 0.dp
    val cardsWidth = if (showRing) rest - ringSize - gap else rest
    val visibleCards = cards.take(((bodyHeight + 4.dp) / 52.dp).toInt().coerceIn(1, cards.size))
    val cardHeight = (bodyHeight - 4.dp * (visibleCards.size - 1)) / visibleCards.size

    Row(
        modifier = GlanceModifier.fillMaxWidth().height(bodyHeight),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        MemeTile(state, memeSize)
        Spacer(GlanceModifier.width(gap))
        if (showRing) {
            HydrationProgressRing(state = state, size = ringSize, showArcTexts = false)
            Spacer(GlanceModifier.width(gap))
        }
        Column(
            modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            visibleCards.forEachIndexed { index, card ->
                if (index > 0) Spacer(GlanceModifier.height(4.dp))
                CompactQuickAddCard(
                    card = card,
                    state = state,
                    height = cardHeight,
                    availableWidth = cardsWidth,
                )
            }
        }
    }
}

@Composable
private fun StackedRingAndCards(
    state: HydroWidgetState,
    cards: List<QuickAddCardModel>,
    contentWidth: Dp,
    bodyHeight: Dp,
) {
    val gap = 6.dp
    val initialRingAreaHeight = (bodyHeight * 0.46f).coerceIn(64.dp, 190.dp)
    val initialActionsHeight = bodyHeight - initialRingAreaHeight - gap
    val initialCardHeight = (initialActionsHeight - (gap * (cards.size - 1))) / cards.size
    val visibleCards = if (initialCardHeight < 48.dp && cards.size > 2) cards.take(2) else cards
    val requiredActionsHeight = (48.dp * visibleCards.size) + (gap * (visibleCards.size - 1))
    val ringAreaHeight = if (visibleCards.size < cards.size) {
        minOf(initialRingAreaHeight, bodyHeight - requiredActionsHeight - gap).coerceAtLeast(24.dp)
    } else {
        initialRingAreaHeight
    }
    val actionsHeight = bodyHeight - ringAreaHeight - gap
    val cardHeight = (
        (actionsHeight - (gap * (visibleCards.size - 1))) / visibleCards.size
        ).coerceAtLeast(24.dp)

    Column(modifier = GlanceModifier.fillMaxWidth().height(bodyHeight)) {
        Box(
            modifier = GlanceModifier.fillMaxWidth().height(ringAreaHeight),
            contentAlignment = Alignment.Center,
        ) {
            MemeAndRing(state, contentWidth, ringAreaHeight)
        }
        Spacer(GlanceModifier.height(gap))
        visibleCards.forEachIndexed { index, card ->
            if (index > 0) Spacer(GlanceModifier.height(gap))
            if (cardHeight >= 38.dp && contentWidth >= 140.dp) {
                FullQuickAddCard(card = card, state = state, height = cardHeight)
            } else {
                CompactQuickAddCard(
                    card = card,
                    state = state,
                    height = cardHeight,
                    availableWidth = contentWidth,
                )
            }
        }
    }
}

private val STATUS_LINE = 16.dp

/** Drunk and left share a line when the widget is wide enough. */
private fun statusAmounts(context: Context, state: HydroWidgetState, width: Dp): List<String> {
    val drank = context.getString(
        R.string.home_widget_drank,
        VolumeUnitConverter.format(context, state.currentIntake, state.volumeUnit),
    )
    val left = if (state.isGoalAchieved) {
        context.getString(R.string.widget_goal_reached)
    } else {
        context.getString(
            R.string.home_widget_left,
            VolumeUnitConverter.format(context, state.remainingAmount, state.volumeUnit),
        )
    }
    return if (width >= 200.dp) listOf("$drank · $left") else listOf(drank, left)
}

/** Narrow widgets let the reminder sentence wrap. */
private fun reminderLines(width: Dp): Int = if (width >= 220.dp) 1 else 2

@Composable
private fun statusBlockHeight(state: HydroWidgetState, width: Dp): Dp {
    val amounts = statusAmounts(LocalContext.current, state, width).size
    val reminder = if (state.reminderLine.isEmpty()) 0 else reminderLines(width)
    return STATUS_LINE * (amounts + reminder) + 4.dp
}

/** How much she drank, how much is left and when the next sip is. */
@Composable
private fun StatusBlock(state: HydroWidgetState, width: Dp) {
    Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp)) {
        statusAmounts(LocalContext.current, state, width).forEach { line ->
            Text(
                text = line,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp),
                maxLines = 1,
            )
        }
        if (state.reminderLine.isNotEmpty()) {
            Text(
                text = state.reminderLine,
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = reminderLines(width),
            )
        }
    }
}

/** Shared ring rendering, including optional curved labels and centre goal/percentage content. */
@Composable
private fun HydrationProgressRing(
    state: HydroWidgetState,
    size: Dp,
    showArcTexts: Boolean,
    modifier: GlanceModifier = GlanceModifier,
    contentDescription: String? = null,
) {
    val context = LocalContext.current
    val percent = (state.progress * 100).toInt().coerceIn(0, 100)
    val percentLabel = context.getString(R.string.percent_format, "$percent%")
    val arcSubtitle = if (showArcTexts) hydrationGoalSubtitle(context, state) else null

    ProgressRing(
        state = state,
        size = size,
        strokeWidth = size * 0.15f,
        modifier = modifier.semantics {
            this.contentDescription = contentDescription ?: hydrationProgressDescription(context, state)
        },
        arcTitle = if (showArcTexts) context.getString(R.string.widget_daily_hydration) else null,
        arcSubtitle = arcSubtitle,
    ) {
        if (state.isGoalAchieved) {
            Image(
                provider = ImageProvider(R.drawable.award_star_filled),
                contentDescription = null,
                colorFilter = ColorFilter.tint(
                    HydroWidgetColors.success(context, state.useDynamicColors),
                ),
                modifier = GlanceModifier.size((size * 0.25f).coerceAtLeast(16.dp)),
            )
        } else {
            Text(
                text = percentLabel,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = (size.value * 0.19f).coerceIn(9f, 34f).sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}

/** Current intake and daily goal, or the completion label used by every progress presentation. */
private fun hydrationGoalSubtitle(context: Context, state: HydroWidgetState): String {
    if (state.isGoalAchieved) return context.getString(R.string.widget_goal_reached)
    val goalDisplayUnit = VolumeUnitConverter.selectDisplayUnit(
        state.dailyGoal,
        state.volumeUnit,
    )
    return context.getString(
        R.string.widget_of_goal_format,
        VolumeUnitConverter.formatValue(state.currentIntake, goalDisplayUnit),
        VolumeUnitConverter.format(context, state.dailyGoal, state.volumeUnit),
    )
}

private fun hydrationProgressDescription(context: Context, state: HydroWidgetState): String {
    val percent = (state.progress * 100).toInt().coerceIn(0, 100)
    val description = context.getString(R.string.widget_progress_cd, "$percent%")
    return if (state.isGoalAchieved) {
        "$description. ${context.getString(R.string.widget_goal_reached)}"
    } else {
        description
    }
}
