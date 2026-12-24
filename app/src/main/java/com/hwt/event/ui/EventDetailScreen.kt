package com.hwt.event.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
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
import java.util.Locale

@Composable
fun EventDetailScreen(
    event: EventItem,
    occurrences: List<Occurrence>,
    refreshVersion: Int,
    onBack: () -> Unit,
    onRecordNow: () -> Unit,
    onBackfill: (Long) -> Unit,
    onEditOccurrence: (Occurrence, Long) -> Unit,
    onDeleteOccurrence: (Occurrence) -> Unit,
    onRename: () -> Unit,
    onTogglePin: () -> Unit,
    onDeleteEvent: () -> Unit
) {
    var menuExpanded by remember(event.id) { mutableStateOf(false) }
    var heatmapPeriod by remember(event.id) { mutableStateOf(HeatmapPeriod.MONTH) }
    var anchorDate by remember(event.id) { mutableStateOf(LocalDate.now()) }
    var selectedDate by remember(event.id) { mutableStateOf<LocalDate?>(null) }
    var pendingDeleteOccurrence by remember { mutableStateOf<Occurrence?>(null) }
    var dateTimePickerRequest by remember { mutableStateOf<DateTimePickerRequest?>(null) }
    var showDateFilterPicker by remember { mutableStateOf(false) }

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
    val currentPeriodName = when (heatmapPeriod) {
        HeatmapPeriod.WEEK -> "本周"
        HeatmapPeriod.MONTH -> "本月"
        HeatmapPeriod.YEAR -> "今年"
    }
    fun movePeriod(direction: Long) {
        if (direction > 0 && periodStart >= currentPeriodStart) return
        anchorDate = when (heatmapPeriod) {
            HeatmapPeriod.WEEK -> anchorDate.plusWeeks(direction)
            HeatmapPeriod.MONTH -> anchorDate.plusMonths(direction)
            HeatmapPeriod.YEAR -> anchorDate.plusYears(direction)
        }
        selectedDate = null
    }
    fun dateOf(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

    val visibleHistory = remember(occurrences, selectedDate) {
        selectedDate?.let { selected -> occurrences.filter { it.localDate == selected.toString() } } ?: occurrences
    }
    val groupedHistory = remember(visibleHistory) {
        visibleHistory
            .groupBy { it.localDate }
            .entries
            .sortedByDescending { it.key }
            .mapNotNull { (rawDate, entries) ->
                runCatching { LocalDate.parse(rawDate) }.getOrNull()?.let { date ->
                    date to entries.sortedByDescending { occurrence -> occurrence.occurredAt }
                }
            }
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
                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BoardIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onBack
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = event.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "summary") { DetailSummaryPanel(occurrences = occurrences) }
            item(key = "heatmap") {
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
                    Spacer(Modifier.height(10.dp))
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
                        val offCurrent = periodStart < currentPeriodStart
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(BoardShapes.Control)
                                .then(
                                    if (offCurrent) {
                                        Modifier.clickable(role = Role.Button) {
                                            anchorDate = LocalDate.now()
                                            selectedDate = null
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .semantics {
                                    if (offCurrent) contentDescription = "回到$currentPeriodName"
                                }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = periodLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.height(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${periodOccurrences.size} 次",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                AnimatedVisibility(
                                    visible = offCurrent,
                                    enter = fadeIn(tween(160)) + scaleIn(tween(180), initialScale = 0.85f),
                                    exit = fadeOut(tween(100)) + scaleOut(tween(120), targetScale = 0.85f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ) {
                                        Text(
                                            text = "回到$currentPeriodName",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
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
                    Spacer(Modifier.height(8.dp))
                    AnimatedContent(
                        targetState = heatmapPeriod to periodStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalSwipe(
                                onSwipeLeft = { movePeriod(1) },
                                onSwipeRight = { movePeriod(-1) }
                            ),
                        transitionSpec = {
                            val (fromPeriod, fromStart) = initialState
                            val (toPeriod, toStart) = targetState
                            val forward = if (fromPeriod == toPeriod) {
                                toStart > fromStart
                            } else {
                                toPeriod.ordinal > fromPeriod.ordinal
                            }
                            val enter = slideInHorizontally(
                                tween(240, easing = FastOutSlowInEasing)
                            ) { width -> if (forward) width / 4 else -width / 4 } +
                                fadeIn(tween(180))
                            val exit = slideOutHorizontally(
                                tween(170, easing = FastOutSlowInEasing)
                            ) { width -> if (forward) -width / 4 else width / 4 } +
                                fadeOut(tween(120))
                            (enter togetherWith exit) using SizeTransform(clip = true)
                        },
                        label = "heatmap-period-transition"
                    ) { (period, start) ->
                        ContributionHeatmap(
                            period = period,
                            anchorDate = start,
                            dayCounts = dayCounts,
                            selectedDate = selectedDate,
                            onDayClick = { selectedDate = it }
                        )
                    }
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
            item(key = "records-header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (selectedDate == null) "历史记录" else "当天记录",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${visibleHistory.size} 条",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    BoardSecondaryButton(
                        text = if (selectedDate == null) "筛选" else "清除筛选",
                        leadingIcon = if (selectedDate == null) Icons.Default.DateRange else null,
                        height = 44.dp,
                        modifier = Modifier.semantics {
                            contentDescription = if (selectedDate == null) "筛选记录" else "清除日期筛选"
                        },
                        onClick = {
                            if (selectedDate == null) {
                                showDateFilterPicker = true
                            } else {
                                selectedDate = null
                            }
                        }
                    )
                }
            }
            if (visibleHistory.isEmpty()) {
                item(key = "records-empty") {
                    BoardPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp)
                    ) {
                        Text(
                            text = if (occurrences.isEmpty()) "还没有记录" else "这一天没有记录。",
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (selectedDate != null) {
                itemsIndexed(visibleHistory, key = { _, occurrence -> occurrence.id }) { index, occurrence ->
                    OccurrenceRow(
                        occurrence = occurrence,
                        showDivider = index != visibleHistory.lastIndex,
                        modifier = Modifier.animateItem(),
                        onEdit = {
                            dateTimePickerRequest = DateTimePickerRequest(
                                initialMillis = occurrence.occurredAt,
                                title = "修改时间",
                                onConfirm = { timestamp ->
                                    val newDate = dateOf(timestamp)
                                    selectedDate = newDate
                                    anchorDate = newDate
                                    onEditOccurrence(occurrence, timestamp)
                                }
                            )
                        },
                        onDelete = { pendingDeleteOccurrence = occurrence }
                    )
                }
            } else {
                groupedHistory.forEach { (date, dayOccurrences) ->
                    item(key = "day-header-$date") {
                        RecordDayHeader(date = date, count = dayOccurrences.size, modifier = Modifier.animateItem())
                    }
                    itemsIndexed(dayOccurrences, key = { _, occurrence -> occurrence.id }) { index, occurrence ->
                        OccurrenceRow(
                            occurrence = occurrence,
                            showDivider = index != dayOccurrences.lastIndex,
                            modifier = Modifier.animateItem(),
                            onEdit = {
                                dateTimePickerRequest = DateTimePickerRequest(
                                    initialMillis = occurrence.occurredAt,
                                    title = "修改时间",
                                    onConfirm = { timestamp ->
                                        val newDate = dateOf(timestamp)
                                        anchorDate = newDate
                                        onEditOccurrence(occurrence, timestamp)
                                    }
                                )
                            },
                            onDelete = { pendingDeleteOccurrence = occurrence }
                        )
                    }
                }
            }
        }

        DetailActionBar(
            onRecordNow = {
                val today = LocalDate.now()
                selectedDate = null
                anchorDate = today
                onRecordNow()
            },
            onBackfill = {
                dateTimePickerRequest = DateTimePickerRequest(
                    initialMillis = System.currentTimeMillis(),
                    title = "补记",
                    onConfirm = { timestamp ->
                        selectedDate = null
                        anchorDate = dateOf(timestamp)
                        onBackfill(timestamp)
                    }
                )
            }
        )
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

    if (showDateFilterPicker) {
        BoardDatePickerDialog(
            title = "筛选日期",
            initialDate = selectedDate ?: LocalDate.now(),
            onDismissRequest = { showDateFilterPicker = false },
            onConfirm = { picked ->
                showDateFilterPicker = false
                selectedDate = picked
                anchorDate = picked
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

/** Sticky bottom action bar: the two writing actions always sit in the thumb zone. */
@Composable
private fun DetailActionBar(onRecordNow: () -> Unit, onBackfill: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BoardSecondaryButton(
                    text = "补记",
                    onClick = onBackfill,
                    leadingIcon = Icons.Default.DateRange,
                    height = 52.dp,
                    modifier = Modifier.semantics { contentDescription = "补记" }
                )
                BoardPrimaryButton(
                    text = "记录一次",
                    onClick = onRecordNow,
                    leadingIcon = Icons.Default.Add,
                    height = 52.dp,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "记录一次" }
                )
            }
        }
    }
}

/**
 * BoardUI-style summary panel: cumulative total on the left, most recent record on the
 * right. Day coverage is already visible in the heatmap right below, so no derived
 * percentage is shown here.
 */
@Composable
private fun DetailSummaryPanel(occurrences: List<Occurrence>) {
    val today = LocalDate.now()
    val firstDate = remember(occurrences) {
        occurrences.minOfOrNull { it.localDate }?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
    }
    val monthPrefix = remember(today) { "%04d-%02d".format(today.year, today.monthValue) }
    val monthCount = remember(occurrences, monthPrefix) { occurrences.count { it.localDate.startsWith(monthPrefix) } }
    val firstDateLabel = remember(firstDate, today) {
        firstDate?.let { date ->
            if (date.year == today.year) {
                date.format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))
            } else {
                date.format(DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA))
            }
        }
    }
    val lastRecord = remember(occurrences) { occurrences.maxByOrNull { it.occurredAt } }
    val lastLabel = remember(lastRecord) { lastRecordedLabel(lastRecord?.occurredAt) }

    BoardPanel(contentPadding = PaddingValues(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)) {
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
                    AnimatedMetric(
                        value = occurrences.size.toString(),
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
                    text = if (occurrences.isEmpty() || firstDateLabel == null) {
                        "还没有记录"
                    } else {
                        "本月 $monthCount 次 · 首次 $firstDateLabel"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "最近一次记录：${if (lastRecord == null) "还没有记录" else lastLabel}"
                },
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF12D6C4))
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "最近一次",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                AnimatedMetric(
                    value = lastLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (lastRecord == null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
    }
}

private fun lastRecordedLabel(timestamp: Long?): String {
    if (timestamp == null) return "—"
    val then = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
    val today = LocalDate.now()
    val date = then.toLocalDate()
    val time = then.format(DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA))
    return when (date) {
        today -> "今天 $time"
        today.minusDays(1) -> "昨天 $time"
        else -> if (date.year == today.year) {
            date.format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))
        } else {
            date.format(DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA))
        }
    }
}

/** Day divider for the record timeline: “今天 · 12月24日 周四 … 3 条”. */
@Composable
private fun RecordDayHeader(date: LocalDate, count: Int, modifier: Modifier = Modifier) {
    val today = LocalDate.now()
    val label = when (date) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        else -> if (date.year == today.year) {
            date.format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))
        } else {
            date.format(DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA))
        }
    }
    val weekday = date.format(DateTimeFormatter.ofPattern("EEE", Locale.CHINA))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 2.dp, end = 2.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = weekday,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "$count 条",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun OccurrenceRow(
    occurrence: Occurrence,
    showDivider: Boolean,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember(occurrence.id) { mutableStateOf(false) }
    val timeText = remember(occurrence.occurredAt) {
        Instant.ofEpochMilli(occurrence.occurredAt)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm:ss", Locale.CHINA))
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp),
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
            Text(
                text = timeText,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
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
                modifier = Modifier.padding(start = 48.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
            )
        }
    }
}
