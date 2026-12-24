package com.hwt.event.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hwt.event.ui.theme.BoardUi
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** BoardUI geometry: 20dp cards, 18dp soft panels, 12dp controls, 10dp tabs. */
internal object BoardShapes {
    val Card = RoundedCornerShape(20.dp)
    val Panel = RoundedCornerShape(18.dp)
    val Control = RoundedCornerShape(12.dp)
    val Small = RoundedCornerShape(10.dp)
}

/** Subtle spring press feedback (scale 0.96) for primary tap targets. */
@Composable
internal fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 1200f),
        label = "press-scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Number-flow style metric: every digit rolls vertically into its fixed-width cell
 * (like barvian/number-flow) so counts change without the number jittering sideways.
 * Non-numeric values (“今天 00:16”, “—”) keep the simple slide transition.
 */
@Composable
internal fun AnimatedMetric(
    value: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight? = null
) {
    if (value.isNotEmpty() && value.all(Char::isDigit)) {
        RollingDigits(
            value = value,
            modifier = modifier,
            style = style,
            color = color,
            fontWeight = fontWeight
        )
        return
    }
    AnimatedContent(
        targetState = value,
        modifier = modifier,
        transitionSpec = {
            (slideInVertically(tween(180)) { it / 2 } + fadeIn(tween(160))) togetherWith
                (slideOutVertically(tween(140)) { -it / 2 } + fadeOut(tween(120))) using
                SizeTransform(clip = false)
        },
        label = "animated-metric"
    ) { target ->
        Text(
            text = target,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = 1
        )
    }
}

/** Mutable holder so the previous number is known without scheduling an extra recomposition. */
private class PreviousMetric(var value: String)

@Composable
private fun RollingDigits(
    value: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight? = null
) {
    val textStyle = if (fontWeight != null) style.copy(fontWeight = fontWeight) else style
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val cellWidth = remember(textStyle, density) {
        with(density) { measurer.measure("0", textStyle).size.width.toDp() }
    }
    val cellHeight = remember(textStyle, density) {
        with(density) { measurer.measure("0", textStyle).size.height.toDp() }
    }
    val previousHolder = remember { PreviousMetric(value) }
    val previous = previousHolder.value
    val direction = when {
        value.length != previous.length -> if (value.length > previous.length) 1 else -1
        value > previous -> 1
        value < previous -> -1
        else -> 1
    }
    previousHolder.value = value

    Row(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = value
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        value.forEachIndexed { index, digit ->
            AnimatedContent(
                targetState = digit,
                modifier = Modifier
                    .width(cellWidth)
                    .height(cellHeight)
                    .clipToBounds(),
                transitionSpec = {
                    val movingUp = direction >= 0
                    val enter = slideInVertically(
                        animationSpec = tween(260, easing = FastOutSlowInEasing)
                    ) { height -> if (movingUp) height else -height } + fadeIn(tween(160))
                    val exit = slideOutVertically(
                        animationSpec = tween(180, easing = FastOutSlowInEasing)
                    ) { height -> if (movingUp) -height else height } + fadeOut(tween(120))
                    (enter togetherWith exit) using SizeTransform(clip = true)
                },
                contentAlignment = Alignment.Center,
                label = "number-flow-$index"
            ) { target ->
                Text(
                    text = target.toString(),
                    style = textStyle,
                    color = color,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Horizontal swipe detection for period paging (calendar months, heatmap periods).
 * Vertical scrolling is left untouched; one swipe fires at most one callback.
 */
@Composable
internal fun Modifier.horizontalSwipe(
    enabled: Boolean = true,
    threshold: Dp = 56.dp,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit
): Modifier {
    val currentLeft by rememberUpdatedState(onSwipeLeft)
    val currentRight by rememberUpdatedState(onSwipeRight)
    val thresholdPx = with(LocalDensity.current) { threshold.toPx() }
    return this.pointerInput(enabled, thresholdPx) {
        if (!enabled) return@pointerInput
        var total = 0f
        var fired = false
        detectHorizontalDragGestures(
            onDragStart = {
                total = 0f
                fired = false
            },
            onHorizontalDrag = { change, dragAmount ->
                if (fired) return@detectHorizontalDragGestures
                total += dragAmount
                if (abs(total) >= thresholdPx) {
                    fired = true
                    change.consume()
                    if (total < 0f) currentLeft() else currentRight()
                }
            },
            onDragEnd = {
                total = 0f
                fired = false
            },
            onDragCancel = {
                total = 0f
                fired = false
            }
        )
    }
}

/** White surface with a hairline border, the base container used across BoardUI. */
@Composable
internal fun BoardCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shape: Shape = BoardShapes.Card,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = scheme.surface,
            contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, scheme.outlineVariant),
            shadowElevation = 1.dp
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = scheme.surface,
            contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, scheme.outlineVariant),
            shadowElevation = 1.dp
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

/** Soft #F7F7F7 metric panel without a border, like the BoardUI dashboard tiles. */
@Composable
internal fun BoardPanel(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    color: Color = MaterialTheme.colorScheme.surfaceVariant,
    shape: Shape = BoardShapes.Panel,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = color,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
internal fun BoardPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    height: Dp = 48.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(height).pressScale(interactionSource, enabled),
        shape = BoardShapes.Control,
        contentPadding = PaddingValues(horizontal = 16.dp),
        interactionSource = interactionSource,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp,
            disabledElevation = 0.dp
        )
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
internal fun BoardSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    height: Dp = 44.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(height).pressScale(interactionSource, enabled),
        shape = BoardShapes.Control,
        contentPadding = PaddingValues(horizontal = 14.dp),
        interactionSource = interactionSource,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** 40dp soft-filled icon button with a 48dp touch target. */
@Composable
internal fun BoardIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val background = if (enabled) containerColor else containerColor.copy(alpha = 0.55f)
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(background),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) contentColor else contentColor.copy(alpha = 0.35f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Circular ‹ / › button (48dp touch target) used for period navigation. */
@Composable
internal fun BoardChevronButton(
    label: String,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(if (enabled) scheme.surfaceVariant else scheme.surfaceVariant.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.4f),
                fontSize = 22.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
internal fun BoardSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/** Small pill label (“置顶”, counts, status tags). */
@Composable
internal fun BoardBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    leadingDot: Color? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingDot != null) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(leadingDot)
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/** Segmented pill control: light container, white active segment. */
@Composable
internal fun BoardSegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    descriptions: List<String>? = null
) {
    val scheme = MaterialTheme.colorScheme
    val darkMode = scheme.surface.luminance() < 0.4f
    val activeSegmentColor = if (darkMode) Color(0xFF2C2C2E) else scheme.surface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(BoardShapes.Control)
            .background(scheme.surfaceVariant)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val background by animateColorAsState(
                targetValue = if (selected) activeSegmentColor else Color.Transparent,
                animationSpec = tween(170),
                label = "segment-background"
            )
            val foreground by animateColorAsState(
                targetValue = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                animationSpec = tween(170),
                label = "segment-foreground"
            )
            val description = descriptions?.getOrNull(index)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .then(if (selected) Modifier.shadow(1.dp, BoardShapes.Small, clip = false) else Modifier)
                    .clip(BoardShapes.Small)
                    .background(background)
                    .selectable(
                        selected = selected,
                        role = Role.Tab,
                        onClick = { if (!selected) onSelect(index) }
                    )
                    .semantics { if (description != null) contentDescription = description },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = foreground,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

/** Dot + muted label + bold metric, the “活动” style column from BoardUI. */
@Composable
internal fun StatColumn(
    dotColor: Color,
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Row(
            modifier = Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            AnimatedMetric(
                value = value,
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = (-0.4).sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = unit,
                modifier = Modifier.padding(bottom = 3.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/**
 * Rounded bar chart with gray tracks and teal bars, like BoardUI's steps card.
 * Tapping a column shows an anchored value bubble that shifts to stay inside the
 * chart bounds (the floating-ui placement idea), with the today column highlighted.
 */
@Composable
internal fun WeeklyBarChart(
    values: List<Int>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    barColor: Color = BoardUi.TealBright,
    highlightIndex: Int = labels.lastIndex
) {
    val maxValue = values.maxOrNull() ?: 0
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
    val density = LocalDensity.current
    val plotHeight = 96.dp
    val columnGap = 6.dp
    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    var tooltipSize by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex != null) {
            delay(3500)
            selectedIndex = null
        }
    }
    fun fractionOf(value: Int): Float = when {
        maxValue <= 0 || value <= 0 -> 0f
        else -> (value.toFloat() / maxValue).coerceIn(0.14f, 1f)
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val count = values.size.coerceAtLeast(1)
        val gapPx = with(density) { columnGap.toPx() }
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val columnWidthPx = (totalWidthPx - gapPx * (count - 1)) / count
        val plotHeightPx = with(density) { plotHeight.toPx() }
        val tooltipGapPx = with(density) { 8.dp.toPx() }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(columnGap)
        ) {
            values.forEachIndexed { index, value ->
                val fraction = fractionOf(value)
                val label = labels.getOrNull(index).orEmpty()
                val isSelected = selectedIndex == index
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button) {
                            selectedIndex = if (selectedIndex == index) null else index
                        }
                        .semantics(mergeDescendants = true) { contentDescription = "$label $value 次" },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(plotHeight),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(trackColor)
                        )
                        if (fraction > 0f) {
                            val animated by animateFloatAsState(
                                targetValue = fraction,
                                animationSpec = tween(420),
                                label = "bar-height"
                            )
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(animated)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(barColor)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            index == highlightIndex -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (isSelected || index == highlightIndex) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }

        selectedIndex?.let { index ->
            if (index in values.indices) {
                val value = values[index]
                val label = labels.getOrNull(index).orEmpty()
                val centerX = index * (columnWidthPx + gapPx) + columnWidthPx / 2f
                val barTop = plotHeightPx * (1f - fractionOf(value))
                val maxX = (totalWidthPx - tooltipSize.width).coerceAtLeast(0f)
                val x = (centerX - tooltipSize.width / 2f).coerceIn(0f, maxX)
                val y = (barTop - tooltipSize.height - tooltipGapPx).coerceAtLeast(0f)
                Surface(
                    modifier = Modifier
                        .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                        .onSizeChanged { tooltipSize = it }
                        .semantics { contentDescription = "$label · $value 次" },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = "$label · $value 次",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Donut progress with rounded caps and centred content, like BoardUI's score ring. */
@Composable
internal fun RingGauge(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    strokeWidth: Dp = 9.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
    content: @Composable () -> Unit = {}
) {
    val target = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(targetValue = target, animationSpec = tween(520), label = "ring-progress")
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (animated > 0.004f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        content()
    }
}
