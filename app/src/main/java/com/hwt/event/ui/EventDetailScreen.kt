package com.hwt.event.ui

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hwt.event.data.EventItem
import com.hwt.event.data.Occurrence
import com.hwt.event.ui.theme.BoardUi
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EventDetailScreen(
    event: EventItem,
    occurrences: List<Occurrence>,
    refreshVersion: Int,
    onBack: () -> Unit,
    onBackfill: (Long) -> Unit,
    onEditOccurrence: (Occurrence, Long) -> Unit,
    onDeleteOccurrence: (Occurrence) -> Unit,
    onRename: () -> Unit,
    onTogglePin: () -> Unit,
    onDeleteEvent: () -> Unit
) {
    val context = LocalContext.current
    var menuExpanded by remember(event.id) { mutableStateOf(false) }
    var heatmapPeriod by remember(event.id) { mutableStateOf(HeatmapPeriod.MONTH) }
    var anchorDate by remember(event.id) { mutableStateOf(LocalDate.now()) }
    var selectedDate by remember(event.id) { mutableStateOf<LocalDate?>(null) }
    var pendingDeleteOccurrence by remember { mutableStateOf<Occurrence?>(null) }
    var dateTimePickerRequest by remember { mutableStateOf<DateTimePickerRequest?>(null) }

    val periodStart = remember(anchorDate, heatmapPeriod) {
        when (heatmapPeriod) {
            HeatmapPeriod.WEEK -> mondayOf(anchorDate)
            HeatmapPeriod.MONTH -> anchorDate.withDayOfMonth(1)
            HeatmapPeriod.YEAR -> anchorDate.withDayOfYear(1)
        }
    }
    val periodEnd = remember(periodStart, heatmapPeriod) {
        when (heatmapPeriod) {
            HeatmapPeriod.WEEK -> periodStart.plusWeeks(1)
            HeatmapPeriod.MONTH -> periodStart.plusMonths(1)
            HeatmapPeriod.YEAR -> periodStart.plusYears(1)
        }
    }
    val periodOccurrences = remember(occurrences, periodStart, periodEnd, refreshVersion) {
        occurrences.filter { occurrence ->
            val date = runCatching { LocalDate.parse(occurrence.localDate) }.getOrNull()
            date != null && !date.isBefore(periodStart) && date.isBefore(periodEnd)
        }
    }
    val dayCounts = remember(periodOccurrences) {
        periodOccurrences.groupingBy { it.localDate }.eachCount()
    }
    val periodLabel = remember(periodStart, heatmapPeriod) {
        when (heatmapPeriod) {
            HeatmapPeriod.WEEK -> {
                val weekEnd = periodStart.plusDays(6)
                if (periodStart.year == weekEnd.year) {
                    "${periodStart.monthValue}月${periodStart.dayOfMonth}日–${weekEnd.monthValue}月${weekEnd.dayOfMonth}日"
                } else {
                    "${periodStart.year}年${periodStart.monthValue}月${periodStart.dayOfMonth}日–${weekEnd.year}年${weekEnd.monthValue}月${weekEnd.dayOfMonth}日"
                }
            }
            HeatmapPeriod.MONTH -> "${periodStart.year}年${periodStart.monthValue}月"
            HeatmapPeriod.YEAR -> "${periodStart.year}年"
        }
    }
    val currentPeriodStart = remember(heatmapPeriod) {
        val today = LocalDate.now()
        when (heatmapPeriod) {
            HeatmapPeriod.WEEK -> mondayOf(today)
            HeatmapPeriod.MONTH -> today.withDayOfMonth(1)
            HeatmapPeriod.YEAR -> today.withDayOfYear(1)
        }
    }
    fun movePeriod(direction: Long) {
        anchorDate = when (heatmapPeriod) {
            HeatmapPeriod.WEEK -> anchorDate.plusWeeks(direction)
            HeatmapPeriod.MONTH -> anchorDate.plusMonths(direction)
            HeatmapPeriod.YEAR -> anchorDate.plusYears(direction)
        }
        selectedDate = null
    }
    val visibleHistory = remember(occurrences, selectedDate) {
        selectedDate?.let { selected -> occurrences.filter { it.localDate == selected.toString() } } ?: occurrences
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BoardIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onBack
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = event.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            Box {
                BoardIconButton(
                    icon = Icons.Default.MoreVert,
                    contentDescription = "事件设置",
                    onClick = { menuExpanded = true }
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = BoardShapes.Control,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    DropdownMenuItem(
                        text = { Text(if (event.isPinned) "取消置顶" else "置顶") },
                        onClick = { menuExpanded = false; onTogglePin() }
                    )
                    DropdownMenuItem(
                        text = { Text("修改名称") },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("删除事件", color = MaterialTheme.colorScheme.error) },
                        onClick = { menuExpanded = false; onDeleteEvent() }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { DetailSummaryPanel(occurrences = occurrences) }
            item {
                BoardCard(
                    modifier = Modifier.fillMaxWidth().animateContentSize(tween(220)),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    BoardSegmentedTabs(
                        labels = HeatmapPeriod.entries.map { it.label },
                        descriptions = HeatmapPeriod.entries.map { "按${it.label}查看" },
                        selectedIndex = heatmapPeriod.ordinal,
                        onSelect = { index ->
                            val option = HeatmapPeriod.entries[index]
                            if (option != heatmapPeriod) {
                                heatmapPeriod = option
                                selectedDate = null
                            }
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BoardChevronButton(
                            label = "‹",
                            contentDescription = when (heatmapPeriod) {
                                HeatmapPeriod.WEEK -> "上一周"
                                HeatmapPeriod.MONTH -> "上个月"
                                HeatmapPeriod.YEAR -> "上一年"
                            },
                            enabled = true,
                            onClick = { movePeriod(-1) }
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = periodLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${periodOccurrences.size} 次",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        BoardChevronButton(
                            label = "›",
                            contentDescription = when (heatmapPeriod) {
                                HeatmapPeriod.WEEK -> "下一周"
                                HeatmapPeriod.MONTH -> "下个月"
                                HeatmapPeriod.YEAR -> "下一年"
                            },
                            enabled = periodStart < currentPeriodStart,
                            onClick = { movePeriod(1) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    ContributionHeatmap(
                        period = heatmapPeriod,
                        anchorDate = anchorDate,
                        dayCounts = dayCounts,
                        selectedDate = selectedDate,
                        onDayClick = { selectedDate = it }
                    )
                    AnimatedVisibility(
                        visible = selectedDate != null,
                        enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                        exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
                    ) {
                        selectedDate?.let { date ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                                    .clip(BoardShapes.Control)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(start = 12.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${date.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA))} · ${dayCounts[date.toString()] ?: 0} 次",
                                    modifier = Modifier.weight(1f),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                TextButton(onClick = { selectedDate = null }) {
                                    Text(
                                        text = "看全部",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                BoardPrimaryButton(
                    text = "补记发生时间",
                    onClick = {
                        dateTimePickerRequest = DateTimePickerRequest(
                            initialMillis = System.currentTimeMillis(),
                            title = "补记发生时间",
                            onConfirm = onBackfill
                        )
                    },
                    leadingIcon = Icons.Default.Add,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "补记发生时间" }
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (selectedDate == null) "发生记录" else "当天记录",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (selectedDate == null) "${occurrences.size} 条 · 按时间倒序" else "${visibleHistory.size} 条",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    BoardSecondaryButton(
                        text = if (selectedDate == null) "选日期" else "清除筛选",
                        leadingIcon = Icons.Default.DateRange,
                        height = 40.dp,
                        modifier = Modifier.semantics {
                            contentDescription = if (selectedDate == null) "按日期筛选记录" else "清除日期筛选"
                        },
                        onClick = {
                            if (selectedDate == null) {
                                showDatePicker(context, LocalDate.now()) { selectedDate = it }
                            } else {
                                selectedDate = null
                            }
                        }
                    )
                }
            }
            if (visibleHistory.isEmpty()) {
                item {
                    BoardPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp)
                    ) {
                        Text(
                            text = if (occurrences.isEmpty()) "还没有记录，点击上方“补记发生时间”添加第一条。" else "这一天没有记录。",
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                itemsIndexed(visibleHistory, key = { _, occurrence -> occurrence.id }) { index, occurrence ->
                    OccurrenceRow(
                        occurrence = occurrence,
                        showDivider = index != visibleHistory.lastIndex,
                        onEdit = {
                            dateTimePickerRequest = DateTimePickerRequest(
                                initialMillis = occurrence.occurredAt,
                                title = "修改发生时间",
                                onConfirm = { timestamp -> onEditOccurrence(occurrence, timestamp) }
                            )
                        },
                        onDelete = { pendingDeleteOccurrence = occurrence }
                    )
                }
            }
        }
    }

    dateTimePickerRequest?.let { request ->
        IOSDateTimePickerDialog(
            title = request.title,
            initialMillis = request.initialMillis,
            onDismissRequest = { dateTimePickerRequest = null },
            onConfirm = { timestamp ->
                dateTimePickerRequest = null
                request.onConfirm(timestamp)
            }
        )
    }

    pendingDeleteOccurrence?.let { occurrence ->
        EventDeleteDialog(
            title = "删除这条记录？",
            message = "这条记录将从事件总数和热力图中移除，且无法撤销。",
            onDismissRequest = { pendingDeleteOccurrence = null },
            onConfirm = {
                onDeleteOccurrence(occurrence)
                pendingDeleteOccurrence = null
            }
        )
    }
}

private data class DateTimePickerRequest(
    val initialMillis: Long,
    val title: String,
    val onConfirm: (Long) -> Unit
)

/** BoardUI-style summary panel: cumulative total on the left, consistency ring on the right. */
@Composable
private fun DetailSummaryPanel(occurrences: List<Occurrence>) {
    val today = LocalDate.now()
    val activeDays = remember(occurrences) { occurrences.map { it.localDate }.distinct().size }
    val firstDate = remember(occurrences) {
        occurrences.minOfOrNull { it.localDate }?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
    }
    val spanDays = remember(firstDate, today) {
        if (firstDate == null) 0 else (ChronoUnit.DAYS.between(firstDate, today).toInt().coerceAtLeast(0)) + 1
    }
    val activeRate = if (spanDays > 0) activeDays.toFloat() / spanDays else 0f
    val monthPrefix = remember(today) { "%04d-%02d".format(today.year, today.monthValue) }
    val monthCount = remember(occurrences, monthPrefix) { occurrences.count { it.localDate.startsWith(monthPrefix) } }

    BoardPanel(contentPadding = PaddingValues(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(BoardUi.Blue)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "累计记录",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = occurrences.size.toString(),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "次",
                        modifier = Modifier.padding(bottom = 5.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (occurrences.isEmpty()) "还没有记录" else "本月 $monthCount 次 · 活跃 $activeDays 天",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                modifier = Modifier.padding(end = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RingGauge(
                    progress = activeRate,
                    size = 78.dp,
                    strokeWidth = 8.dp,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "${(activeRate * 100).roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "活跃率",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OccurrenceRow(
    occurrence: Occurrence,
    showDivider: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember(occurrence.id) { mutableStateOf(false) }
    val formatted = remember(occurrence.occurredAt) {
        Instant.ofEpochMilli(occurrence.occurredAt)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA))
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 62.dp)
                .padding(start = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+1",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "发生时间",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Box {
                BoardIconButton(
                    icon = Icons.Default.MoreVert,
                    contentDescription = "记录操作",
                    containerColor = Color.Transparent,
                    onClick = { menuExpanded = true }
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = BoardShapes.Control,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    DropdownMenuItem(text = { Text("修改时间") }, onClick = { menuExpanded = false; onEdit() })
                    DropdownMenuItem(
                        text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 50.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
            )
        }
    }
}

private fun showDatePicker(
    context: Context,
    initialDate: LocalDate,
    onSelected: (LocalDate) -> Unit
) {
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth -> onSelected(LocalDate.of(year, month + 1, dayOfMonth)) },
        initialDate.year,
        initialDate.monthValue - 1,
        initialDate.dayOfMonth
    ).show()
}
