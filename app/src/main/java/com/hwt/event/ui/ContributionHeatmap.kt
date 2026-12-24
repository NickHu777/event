package com.hwt.event.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hwt.event.ui.theme.BoardUi
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class HeatmapPeriod(val label: String) {
    WEEK("周"),
    MONTH("月"),
    YEAR("年")
}

private val WeekdayNamesChinese = listOf("一", "二", "三", "四", "五", "六", "日")
private val WeekdayNamesForWeekView = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
private val SmallCellShape = RoundedCornerShape(1.5.dp)
private val MonthCellShape = RoundedCornerShape(10.dp)

/**
 * Five-step ramp derived from the current accent colour: the empty cell stays
 * neutral (#F2F2F2 / #232323), while activity tiers blend toward the accent.
 */
@Composable
private fun rememberHeatmapPalette(): List<Color> {
    val dark = isSystemInDarkTheme()
    val accent = MaterialTheme.colorScheme.primary
    return remember(accent, dark) {
        val empty = if (dark) Color(0xFF232323) else BoardUi.PaperDeep
        if (dark) {
            val base = BoardUi.NightPanel
            listOf(
                empty,
                lerp(base, accent, 0.40f),
                lerp(base, accent, 0.62f),
                lerp(base, accent, 0.82f),
                lerp(accent, Color.White, 0.10f)
            )
        } else {
            listOf(
                empty,
                lerp(Color.White, accent, 0.18f),
                lerp(Color.White, accent, 0.40f),
                lerp(Color.White, accent, 0.64f),
                lerp(accent, Color.Black, 0.24f)
            )
        }
    }
}

@Composable
internal fun ContributionHeatmap(
    period: HeatmapPeriod,
    anchorDate: LocalDate,
    dayCounts: Map<String, Int>,
    selectedDate: LocalDate?,
    onDayClick: (LocalDate) -> Unit
) {
    val palette = rememberHeatmapPalette()
    when (period) {
        HeatmapPeriod.YEAR -> YearHeatmap(
            year = anchorDate.year,
            dayCounts = dayCounts,
            selectedDate = selectedDate,
            palette = palette,
            onDayClick = onDayClick
        )

        HeatmapPeriod.MONTH -> MonthHeatmap(
            monthStart = anchorDate.withDayOfMonth(1),
            dayCounts = dayCounts,
            selectedDate = selectedDate,
            palette = palette,
            onDayClick = onDayClick
        )

        HeatmapPeriod.WEEK -> WeekHeatmap(
            weekStart = mondayOf(anchorDate),
            dayCounts = dayCounts,
            selectedDate = selectedDate,
            palette = palette,
            onDayClick = onDayClick
        )
    }
}

/**
 * Mobile-friendly year overview: twelve mini month calendars in a 3×4 grid instead
 * of GitHub's 53-week strip, so each day cell is roughly 13dp instead of 5dp and
 * still aligned to real weekdays. Tapping a day behaves exactly like month view.
 */
@Composable
private fun YearHeatmap(
    year: Int,
    dayCounts: Map<String, Int>,
    selectedDate: LocalDate?,
    palette: List<Color>,
    onDayClick: (LocalDate) -> Unit
) {
    val today = remember { LocalDate.now() }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            repeat(3) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    WeekdayNamesChinese.forEach { weekday ->
                        Text(
                            text = weekday,
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(4) { rowIndex ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(3) { columnIndex ->
                        val month = rowIndex * 3 + columnIndex + 1
                        MiniMonthHeatmap(
                            year = year,
                            month = month,
                            dayCounts = dayCounts,
                            selectedDate = selectedDate,
                            palette = palette,
                            today = today,
                            dateFormatter = dateFormatter,
                            onDayClick = onDayClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        HeatmapLegend(palette)
    }
}

@Composable
private fun MiniMonthHeatmap(
    year: Int,
    month: Int,
    dayCounts: Map<String, Int>,
    selectedDate: LocalDate?,
    palette: List<Color>,
    today: LocalDate,
    dateFormatter: DateTimeFormatter,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val monthStart = remember(year, month) { LocalDate.of(year, month, 1) }
    val leadingDays = monthStart.dayOfWeek.value - 1
    val dayCount = monthStart.lengthOfMonth()
    val monthTotal = remember(dayCounts, year, month) {
        (1..dayCount).sumOf { day -> dayCounts[LocalDate.of(year, month, day).toString()] ?: 0 }
    }
    val miniCellShape = RoundedCornerShape(3.5.dp)
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().height(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${month}月",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            if (monthTotal > 0) {
                Text(
                    text = "$monthTotal 次",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        repeat(6) { week ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (week == 5) 0.dp else 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                repeat(7) { weekday ->
                    val day = week * 7 + weekday - leadingDays + 1
                    if (day in 1..dayCount) {
                        val date = monthStart.withDayOfMonth(day)
                        val count = dayCounts[date.toString()] ?: 0
                        HeatmapDayCell(
                            count = count,
                            label = null,
                            description = "${date.format(dateFormatter)}，$count 次",
                            isSelected = date == selectedDate,
                            palette = palette,
                            onClick = { onDayClick(date) },
                            modifier = Modifier.weight(1f).aspectRatio(1f),
                            smallCell = false,
                            cellShape = miniCellShape,
                            enabled = !date.isAfter(today)
                        )
                    } else {
                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthHeatmap(
    monthStart: LocalDate,
    dayCounts: Map<String, Int>,
    selectedDate: LocalDate?,
    palette: List<Color>,
    onDayClick: (LocalDate) -> Unit
) {
    val dayCount = monthStart.lengthOfMonth()
    val leadingDays = monthStart.dayOfWeek.value - 1
    val weekCount = (leadingDays + dayCount + 6) / 7
    val dateFormatter = remember { DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA) }
    val today = remember { LocalDate.now() }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            WeekdayNamesChinese.forEach { weekday ->
                Text(
                    text = weekday,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        repeat(weekCount) { week ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(7) { weekday ->
                    val day = week * 7 + weekday - leadingDays + 1
                    if (day in 1..dayCount) {
                        val date = monthStart.withDayOfMonth(day)
                        val count = dayCounts[date.toString()] ?: 0
                        HeatmapDayCell(
                            count = count,
                            label = day.toString(),
                            countLabel = if (count > 0) "${count}次" else null,
                            description = "${date.format(dateFormatter)}，$count 次",
                            isSelected = date == selectedDate,
                            palette = palette,
                            onClick = { onDayClick(date) },
                            modifier = Modifier.weight(1f).aspectRatio(1f),
                            smallCell = false,
                            enabled = !date.isAfter(today)
                        )
                    } else {
                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                    }
                }
            }
        }
        HeatmapLegend(palette)
    }
}

@Composable
private fun WeekHeatmap(
    weekStart: LocalDate,
    dayCounts: Map<String, Int>,
    selectedDate: LocalDate?,
    palette: List<Color>,
    onDayClick: (LocalDate) -> Unit
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA) }
    val today = remember { LocalDate.now() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..6).forEach { index ->
                val date = weekStart.plusDays(index.toLong())
                val count = dayCounts[date.toString()] ?: 0
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = WeekdayNamesForWeekView[index],
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                    HeatmapDayCell(
                        count = count,
                        label = date.dayOfMonth.toString(),
                        description = "${date.format(dateFormatter)}，$count 次",
                        isSelected = date == selectedDate,
                        palette = palette,
                        onClick = { onDayClick(date) },
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        smallCell = false,
                        enabled = !date.isAfter(today)
                    )
                    Text(
                        text = "$count 次",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        maxLines = 1
                    )
                }
            }
        }
        HeatmapLegend(palette)
    }
}

@Composable
private fun HeatmapDayCell(
    count: Int,
    label: String?,
    countLabel: String? = null,
    description: String,
    isSelected: Boolean,
    palette: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier,
    smallCell: Boolean,
    cellShape: RoundedCornerShape? = null,
    enabled: Boolean = true
) {
    val level = count.coerceIn(0, palette.lastIndex)
    val backgroundColor by animateColorAsState(
        targetValue = palette[level],
        animationSpec = tween(durationMillis = 200),
        label = "heatmap-cell-color"
    )
    val labelColor = when {
        count == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
        backgroundColor.luminance() > 0.25f -> Color(0xFF0A0A0A)
        else -> Color.White
    }
    val shape = cellShape ?: if (smallCell) SmallCellShape else MonthCellShape
    val borderColor = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent
    val borderWidth = if (isSelected) {
        if (smallCell || cellShape != null) 1.5.dp else 2.dp
    } else {
        0.dp
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(borderWidth, borderColor, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (label != null) {
            if (countLabel == null) {
                Text(
                    text = label,
                    color = labelColor,
                    fontSize = if (smallCell) 7.sp else 12.sp,
                    lineHeight = if (smallCell) 8.sp else 14.sp,
                    fontWeight = if (count > 0) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = label,
                        color = labelColor,
                        fontSize = 12.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = countLabel,
                        color = labelColor.copy(alpha = 0.85f),
                        fontSize = 8.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatmapLegend(palette: List<Color>) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End
    ) {
        Text("少", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
        Spacer(Modifier.width(5.dp))
        palette.forEach { color ->
            Box(
                Modifier
                    .padding(end = 3.dp)
                    .size(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
        Text("多", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
    }
}

internal fun mondayOf(date: LocalDate): LocalDate = date.minusDays((date.dayOfWeek.value - 1).toLong())
