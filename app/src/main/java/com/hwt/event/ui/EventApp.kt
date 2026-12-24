package com.hwt.event.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hwt.event.BuildConfig
import com.hwt.event.data.EventItem
import com.hwt.event.data.EventStore
import com.hwt.event.data.UpdateClient
import com.hwt.event.data.UpdateInfo
import com.hwt.event.ui.theme.BoardUi
import com.hwt.event.ui.theme.EventPalette
import com.hwt.event.ui.theme.EventThemeMode
import com.hwt.event.ui.theme.contrastInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.text.Collator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EventApp(
    store: EventStore,
    selectedPalette: EventPalette,
    onPaletteChange: (EventPalette) -> Unit,
    themeMode: EventThemeMode,
    onThemeModeChange: (EventThemeMode) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var events by remember { mutableStateOf(store.getEvents()) }
    var dayCounts by remember {
        mutableStateOf(store.getDailyCounts(LocalDate.now().minusDays(365).toString()))
    }
    var recordFeedback by remember { mutableStateOf<RecordFeedback?>(null) }
    var recordUndoJob by remember { mutableStateOf<Job?>(null) }
    var refreshVersion by remember { mutableIntStateOf(0) }
    var selectedEventId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showCreateEvent by rememberSaveable { mutableStateOf(false) }
    var editEvent by remember { mutableStateOf<EventItem?>(null) }
    var deleteEvent by remember { mutableStateOf<EventItem?>(null) }
    var updateCandidate by remember { mutableStateOf<UpdateInfo?>(null) }
    var downloadedUpdate by remember { mutableStateOf<File?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf("尚未检查更新") }
    // Hoisted so returning from a detail screen restores the exact scroll position.
    val homeListState = rememberLazyListState()

    fun confirmHaptic() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    fun refresh() {
        events = store.getEvents()
        dayCounts = store.getDailyCounts(LocalDate.now().minusDays(365).toString())
        refreshVersion++
    }

    fun showMessage(message: String) {
        scope.launch {
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    /**
     * Shows an undo action in the bottom snackbar instead of pushing the list down.
     * Repeated taps aggregate into one “已记录 N 次” message; the action removes
     * the latest entry and re-offers undo for the remaining ones.
     */
    fun showRecordFeedback(feedback: RecordFeedback) {
        recordFeedback = feedback
        recordUndoJob?.cancel()
        recordUndoJob = scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val latest = feedback.entries.lastOrNull() ?: return@launch
            val count = feedback.entries.size
            val result = snackbarHostState.showSnackbar(
                message = if (count > 1) "已记录 $count 次 · ${latest.eventName}" else "已记录一次 · ${latest.eventName}",
                actionLabel = "撤销",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                store.deleteOccurrence(latest.occurrenceId)
                refresh()
                confirmHaptic()
                val remaining = feedback.entries.dropLast(1)
                if (remaining.isEmpty()) {
                    recordFeedback = null
                    showMessage("已撤销")
                } else {
                    showRecordFeedback(RecordFeedback(remaining))
                }
            } else {
                recordFeedback = null
            }
        }
    }

    fun recordOne(eventId: String) {
        val occurrenceId = store.recordOne(eventId)
        val eventName = events.firstOrNull { it.id == eventId }?.name ?: "事件"
        val previousEntries = recordFeedback?.entries.orEmpty()
        refresh()
        confirmHaptic()
        showRecordFeedback(RecordFeedback(previousEntries + UndoableRecord(occurrenceId, eventName)))
    }

    fun checkForUpdates() {
        if (UpdateClient.MANIFEST_URL.isBlank()) {
            updateStatus = "更新源尚未配置：需要先设置 Gitee 更新清单地址。"
            showMessage(updateStatus)
            return
        }
        scope.launch {
            isCheckingUpdate = true
            updateStatus = "正在检查更新…"
            try {
                val update = withContext(Dispatchers.IO) { UpdateClient.fetchUpdateInfo() }
                val currentVersion = UpdateClient.currentVersionCode(context)
                if (update.versionCode <= currentVersion) {
                    updateStatus = "当前已是最新版（${update.versionName}）。"
                    showMessage(updateStatus)
                } else {
                    updateCandidate = update
                    downloadedUpdate = null
                    updateStatus = "发现新版本 ${update.versionName}。"
                }
            } catch (error: Exception) {
                updateStatus = "检查更新失败：${error.message ?: "请稍后重试"}"
                showMessage(updateStatus)
            } finally {
                isCheckingUpdate = false
            }
        }
    }

    fun downloadUpdate(update: UpdateInfo) {
        scope.launch {
            isDownloadingUpdate = true
            updateStatus = "正在下载 ${update.versionName}…"
            try {
                downloadedUpdate = withContext(Dispatchers.IO) {
                    UpdateClient.downloadAndVerify(context, update)
                }
                updateStatus = "下载和校验完成，可以安装。"
                showMessage("更新包下载完成，已通过完整性校验")
            } catch (error: Exception) {
                updateStatus = "下载失败：${error.message ?: "请稍后重试"}"
                showMessage(updateStatus)
            } finally {
                isDownloadingUpdate = false
            }
        }
    }

    fun installUpdate(apkFile: File) {
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            showMessage("请在系统设置中允许 event 安装应用，然后返回这里再次点击“安装”。")
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }.onFailure { showMessage("无法打开安装权限设置：${it.message ?: "请手动开启"}") }
            return
        }
        runCatching { context.startActivity(UpdateClient.createInstallIntent(context, apkFile)) }
            .onFailure { showMessage("无法启动系统安装器：${it.message ?: "请重试"}") }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(StandardCharsets.UTF_8)?.use {
                    it.write(store.exportBackup())
                } ?: throw IOException("无法写入所选文件")
            }.onSuccess { showMessage("备份已保存") }
                .onFailure { showMessage("备份失败：${it.message ?: "请重试"}") }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use {
                    it.readText()
                } ?: throw IOException("无法读取所选文件")
                store.importBackup(json)
            }.onSuccess { counts ->
                refresh()
                showMessage("已合并 ${counts.first} 个事件、${counts.second} 条记录")
            }.onFailure { error ->
                val detail = if (error is JSONException) "备份文件格式有误" else (error.message ?: "请重试")
                showMessage("导入失败：$detail")
            }
        }
    }

    val collator = remember { Collator.getInstance(Locale.CHINA).apply { strength = Collator.PRIMARY } }
    val sortedEvents = remember(events, collator) {
        events.sortedWith { left, right ->
            when {
                left.isPinned != right.isPinned -> if (left.isPinned) -1 else 1
                else -> collator.compare(left.name, right.name)
            }
        }
    }
    val screen = when {
        showSettings -> "settings"
        selectedEventId != null -> "event:$selectedEventId"
        else -> "home"
    }

    BackHandler(enabled = selectedEventId != null || showSettings) {
        when {
            showSettings -> showSettings = false
            else -> selectedEventId = null
        }
    }

    // Keep the undo snackbar above the detail screen's bottom action bar so it never
    // blocks the primary “记录一次” button during rapid tapping.
    val snackbarBottomOffset by animateDpAsState(
        targetValue = if (selectedEventId != null) 73.dp else 0.dp,
        animationSpec = tween(200),
        label = "snackbar-bottom-offset"
    )

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = snackbarBottomOffset)
            ) { data ->
                Snackbar(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .shadow(3.dp, RoundedCornerShape(14.dp)),
                    snackbarData = data,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    actionColor = MaterialTheme.colorScheme.inversePrimary,
                    dismissActionContentColor = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.navigationBars
    ) { insets ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
        ) {
            AnimatedContent(
                targetState = screen,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 14 }) togetherWith
                        (fadeOut(tween(170, easing = FastOutSlowInEasing)) +
                            slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it / 20 })
                },
                label = "screen-transition"
            ) { targetScreen ->
                when {
                    targetScreen == "settings" -> SettingsScreen(
                        eventCount = events.size,
                        occurrenceCount = events.sumOf { it.totalCount },
                        selectedPalette = selectedPalette,
                        onPaletteChange = onPaletteChange,
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        onBack = { showSettings = false },
                        onExport = {
                            val filename = "event-backup-${LocalDate.now()}.json"
                            exportLauncher.launch(filename)
                        },
                        onImport = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                        updateStatus = updateStatus,
                        isCheckingUpdate = isCheckingUpdate,
                        isDownloadingUpdate = isDownloadingUpdate,
                        onCheckUpdates = ::checkForUpdates
                    )

                    targetScreen.startsWith("event:") -> {
                        val targetEventId = targetScreen.substringAfter(":")
                        val detailEvent = events.firstOrNull { it.id == targetEventId }
                        if (detailEvent == null) {
                            LaunchedEffect(targetEventId) { selectedEventId = null }
                        } else {
                            val detailOccurrences = remember(targetEventId, refreshVersion) {
                                store.getOccurrences(targetEventId)
                            }
                            EventDetailScreen(
                                event = detailEvent,
                                occurrences = detailOccurrences,
                                refreshVersion = refreshVersion,
                                onBack = { selectedEventId = null },
                                onRecordNow = { recordOne(detailEvent.id) },
                                onBackfill = { timestamp ->
                                    store.recordOne(detailEvent.id, timestamp)
                                    refresh()
                                    showMessage("补记已保存")
                                },
                                onEditOccurrence = { occurrence, timestamp ->
                                    store.updateOccurrence(occurrence.id, timestamp)
                                    refresh()
                                    showMessage("记录时间已修改")
                                },
                                onDeleteOccurrence = { occurrence ->
                                    store.deleteOccurrence(occurrence.id)
                                    refresh()
                                    showMessage("记录已删除")
                                },
                                onRename = { editEvent = detailEvent },
                                onTogglePin = {
                                    store.setPinned(detailEvent.id, !detailEvent.isPinned)
                                    refresh()
                                },
                                onDeleteEvent = { deleteEvent = detailEvent }
                            )
                        }
                    }

                    else -> HomeScreen(
                        events = sortedEvents,
                        dayCounts = dayCounts,
                        listState = homeListState,
                        onCreateEvent = { showCreateEvent = true },
                        onOpenEvent = { selectedEventId = it.id },
                        onRecordOne = { recordOne(it.id) },
                        onTogglePin = { event ->
                            store.setPinned(event.id, !event.isPinned)
                            refresh()
                            showMessage(if (event.isPinned) "已取消置顶“${event.name}”" else "已置顶“${event.name}”")
                        },
                        onRenameEvent = { editEvent = it },
                        onDeleteEvent = { deleteEvent = it },
                        onSettings = { showSettings = true }
                    )
                }
            }
        }
    }

    if (showCreateEvent) {
        EventNameSheet(
            title = "新建事件",
            confirmLabel = "创建",
            onDismiss = { showCreateEvent = false },
            onSave = { name ->
                store.createEvent(name)
                refresh()
                showCreateEvent = false
                showMessage("已创建“$name”，点 +1 开始记录")
            }
        )
    }
    editEvent?.let { event ->
        EventNameSheet(
            title = "修改事件名称",
            confirmLabel = "保存",
            initialName = event.name,
            onDismiss = { editEvent = null },
            onSave = { name ->
                store.renameEvent(event.id, name)
                refresh()
                editEvent = null
                showMessage("名称已更新")
            }
        )
    }
    deleteEvent?.let { event ->
        EventDeleteDialog(
            title = "删除“${event.name}”？",
            message = if (event.totalCount > 0) {
                "这会同时删除 ${event.totalCount} 条发生记录，且无法撤销。"
            } else {
                "这个事件还没有发生记录。删除后无法撤销。"
            },
            onDismissRequest = { deleteEvent = null },
            onConfirm = {
                store.deleteEvent(event.id)
                if (selectedEventId == event.id) selectedEventId = null
                deleteEvent = null
                refresh()
                showMessage("事件已删除")
            }
        )
    }
    updateCandidate?.let { update ->
        AlertDialog(
            onDismissRequest = {
                if (!isDownloadingUpdate) {
                    updateCandidate = null
                    downloadedUpdate = null
                }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            icon = {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        "新版本",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            title = { Text("event ${update.versionName}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BoardPanel(
                        contentPadding = PaddingValues(13.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = update.changelog.ifBlank { "可以下载并安装这个版本。" },
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        updateStatus,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                BoardPrimaryButton(
                    text = if (downloadedUpdate == null) "下载更新" else "安装更新",
                    onClick = {
                        val apk = downloadedUpdate
                        if (apk == null) downloadUpdate(update) else installUpdate(apk)
                    },
                    enabled = !isDownloadingUpdate,
                    height = 44.dp
                )
            },
            dismissButton = {
                TextButton(
                    enabled = !isDownloadingUpdate,
                    onClick = {
                        updateCandidate = null
                        downloadedUpdate = null
                    }
                ) { Text("稍后", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium) }
            }
        )
    }
}

@Composable
internal fun EventDeleteDialog(
    title: String,
    message: String,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        },
        title = { Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) },
        text = {
            Text(
                message,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.height(44.dp),
                shape = BoardShapes.Control,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                contentPadding = PaddingValues(horizontal = 20.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
            ) {
                Text("删除", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest, shape = BoardShapes.Control) {
                Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
            }
        }
    )
}

private data class UndoableRecord(val occurrenceId: String, val eventName: String)

private data class RecordFeedback(val entries: List<UndoableRecord>)

@Composable
private fun HomeScreen(
    events: List<EventItem>,
    dayCounts: Map<String, Int>,
    listState: LazyListState,
    onCreateEvent: () -> Unit,
    onOpenEvent: (EventItem) -> Unit,
    onRecordOne: (EventItem) -> Unit,
    onTogglePin: (EventItem) -> Unit,
    onRenameEvent: (EventItem) -> Unit,
    onDeleteEvent: (EventItem) -> Unit,
    onSettings: () -> Unit
) {
    val pinnedEvents = remember(events) { events.filter(EventItem::isPinned) }
    val regularEvents = remember(events) { events.filterNot(EventItem::isPinned) }
    val totalRecords = remember(events) { events.sumOf { it.totalCount } }
    // Only one row's swipe actions can be revealed at a time. +1 = actions on the left
    // (card swiped right), -1 = actions on the right (card swiped left).
    var openEventId by remember { mutableStateOf<String?>(null) }
    var openSide by remember { mutableIntStateOf(0) }
    fun closeOpenRow() {
        openEventId = null
        openSide = 0
    }
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) closeOpenRow()
    }
    val today = LocalDate.now()
    val lastSevenDays = remember(today) { (6 downTo 0).map { offset -> today.minusDays(offset.toLong()) } }
    val weekCounts = remember(lastSevenDays, dayCounts) { lastSevenDays.map { dayCounts[it.toString()] ?: 0 } }
    val weekTotal = weekCounts.sum()
    val todayCount = weekCounts.lastOrNull() ?: 0
    val streak = remember(dayCounts, today) {
        var cursor = if ((dayCounts[today.toString()] ?: 0) > 0) today else today.minusDays(1)
        var days = 0
        while ((dayCounts[cursor.toString()] ?: 0) > 0 && days < 366) {
            days++
            cursor = cursor.minusDays(1)
        }
        days
    }
    val barLabels = remember(lastSevenDays) {
        val weekdayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        lastSevenDays.map { weekdayNames[it.dayOfWeek.value - 1] }
    }
    val weekRangeLabel = remember(lastSevenDays) {
        val first = lastSevenDays.first()
        val last = lastSevenDays.last()
        "${first.monthValue}/${first.dayOfMonth} – ${last.monthValue}/${last.dayOfMonth}"
    }
    val todayLabel = remember(today) { today.format(DateTimeFormatter.ofPattern("M月d日 EEE", Locale.CHINA)) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "event",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = todayLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BoardPrimaryButton(
                    text = "新建",
                    onClick = onCreateEvent,
                    leadingIcon = Icons.Default.Add,
                    height = 44.dp,
                    modifier = Modifier.semantics { contentDescription = "新建事件" }
                )
                Spacer(Modifier.width(4.dp))
                BoardIconButton(
                    icon = Icons.Default.Settings,
                    contentDescription = "设置",
                    onClick = onSettings
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (events.isEmpty()) {
                    item(key = "empty") {
                        EmptyEventsPanel(onCreateEvent = onCreateEvent)
                    }
                } else {
                    if (totalRecords == 0) {
                        item(key = "getting-started") {
                            GettingStartedPanel(modifier = Modifier.animateItem())
                        }
                    } else {
                        item(key = "overview") {
                            Column(
                                modifier = Modifier.animateItem(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BoardSectionHeader(title = "概览")
                                BoardPanel(contentPadding = PaddingValues(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "近 7 天记录",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        BoardBadge(
                                            text = weekRangeLabel,
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.padding(top = 6.dp),
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        AnimatedMetric(
                                            value = weekTotal.toString(),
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
                                    Spacer(Modifier.height(14.dp))
                                    WeeklyBarChart(
                                        values = weekCounts,
                                        labels = barLabels,
                                        highlightIndex = weekCounts.lastIndex
                                    )
                                }
                                BoardPanel(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        StatColumn(
                                            dotColor = BoardUi.Blue,
                                            label = "今日",
                                            value = todayCount.toString(),
                                            unit = "次",
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatColumn(
                                            dotColor = BoardUi.Purple,
                                            label = "本周",
                                            value = weekTotal.toString(),
                                            unit = "次",
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatColumn(
                                            dotColor = BoardUi.Green,
                                            label = "连续",
                                            value = streak.toString(),
                                            unit = "天",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (pinnedEvents.isNotEmpty()) {
                        item(key = "pinned-header") {
                            BoardSectionHeader(
                                title = "置顶",
                                modifier = Modifier
                                    .animateItem()
                                    .padding(top = 12.dp),
                                trailing = {
                                    BoardBadge(
                                        text = "${pinnedEvents.size} 个",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                        }
                        items(pinnedEvents, key = { it.id }) { event ->
                            SwipeableEventRow(
                                event = event,
                                modifier = Modifier.animateItem(),
                                openSide = if (openEventId == event.id) openSide else 0,
                                onOpenSideChange = { side ->
                                    if (side == 0) {
                                        if (openEventId == event.id) closeOpenRow()
                                    } else {
                                        openEventId = event.id
                                        openSide = side
                                    }
                                },
                                onOpen = {
                                    closeOpenRow()
                                    onOpenEvent(event)
                                },
                                onRecordOne = {
                                    closeOpenRow()
                                    onRecordOne(event)
                                },
                                onTogglePin = {
                                    closeOpenRow()
                                    onTogglePin(event)
                                },
                                onRename = {
                                    closeOpenRow()
                                    onRenameEvent(event)
                                },
                                onDelete = {
                                    closeOpenRow()
                                    onDeleteEvent(event)
                                }
                            )
                        }
                    }
                    if (regularEvents.isNotEmpty()) {
                        item(key = "events-header") {
                            BoardSectionHeader(
                                title = if (pinnedEvents.isEmpty()) "全部事件" else "事件",
                                subtitle = "左右滑动卡片可置顶、改名或删除",
                                modifier = Modifier
                                    .animateItem()
                                    .padding(top = 12.dp),
                                trailing = {
                                    BoardBadge(
                                        text = "${regularEvents.size} 个",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                        }
                        items(regularEvents, key = { it.id }) { event ->
                            SwipeableEventRow(
                                event = event,
                                modifier = Modifier.animateItem(),
                                openSide = if (openEventId == event.id) openSide else 0,
                                onOpenSideChange = { side ->
                                    if (side == 0) {
                                        if (openEventId == event.id) closeOpenRow()
                                    } else {
                                        openEventId = event.id
                                        openSide = side
                                    }
                                },
                                onOpen = {
                                    closeOpenRow()
                                    onOpenEvent(event)
                                },
                                onRecordOne = {
                                    closeOpenRow()
                                    onRecordOne(event)
                                },
                                onTogglePin = {
                                    closeOpenRow()
                                    onTogglePin(event)
                                },
                                onRename = {
                                    closeOpenRow()
                                    onRenameEvent(event)
                                },
                                onDelete = {
                                    closeOpenRow()
                                    onDeleteEvent(event)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GettingStartedPanel(modifier: Modifier = Modifier) {
    BoardPanel(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "开始记录",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "点事件右侧的 +1，每次点击记录一次发生；点事件名称查看热力图和记录历史。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyEventsPanel(onCreateEvent: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoardPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 26.dp)
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "还没有事件",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "创建第一个事件，每次点击只记录一次发生。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                BoardPrimaryButton(
                    text = "新建事件",
                    onClick = onCreateEvent,
                    leadingIcon = Icons.Default.Add,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "新建事件" }
                )
            }
        }
        Text(
            text = "所有记录只保存在这台设备上",
            modifier = Modifier.padding(top = 14.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SwipeableEventRow(
    event: EventItem,
    openSide: Int,
    onOpenSideChange: (Int) -> Unit,
    onOpen: () -> Unit,
    onRecordOne: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val actionWidth = 64.dp
    val revealPx = with(density) { (actionWidth * 3).toPx() }
    val offset = remember { Animatable(0f) }
    val settleAnimation = remember { spring<Float>(dampingRatio = 0.82f, stiffness = 640f) }
    // +1 reveals the action strip on the left (card dragged right); -1 on the right.
    LaunchedEffect(openSide, revealPx) {
        val target = when {
            openSide > 0 -> revealPx
            openSide < 0 -> -revealPx
            else -> 0f
        }
        offset.animateTo(target, settleAnimation)
    }
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(BoardShapes.Card)
    ) {
        val current = offset.value
        if (current > 0.5f) {
            Row(
                modifier = Modifier.matchParentSize(),
                horizontalArrangement = Arrangement.Start
            ) {
                SwipeActionButton(
                    icon = Icons.Default.Star,
                    label = if (event.isPinned) "取消置顶" else "置顶",
                    containerColor = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    width = actionWidth,
                    onClick = onTogglePin
                )
                SwipeActionButton(
                    icon = Icons.Default.Edit,
                    label = "修改名称",
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                    width = actionWidth,
                    onClick = onRename
                )
                SwipeActionButton(
                    icon = Icons.Default.Delete,
                    label = "删除",
                    containerColor = scheme.error,
                    contentColor = scheme.onError,
                    width = actionWidth,
                    onClick = onDelete
                )
            }
        } else if (current < -0.5f) {
            Row(
                modifier = Modifier.matchParentSize(),
                horizontalArrangement = Arrangement.End
            ) {
                SwipeActionButton(
                    icon = Icons.Default.Delete,
                    label = "删除",
                    containerColor = scheme.error,
                    contentColor = scheme.onError,
                    width = actionWidth,
                    onClick = onDelete
                )
                SwipeActionButton(
                    icon = Icons.Default.Edit,
                    label = "修改名称",
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                    width = actionWidth,
                    onClick = onRename
                )
                SwipeActionButton(
                    icon = Icons.Default.Star,
                    label = if (event.isPinned) "取消置顶" else "置顶",
                    containerColor = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    width = actionWidth,
                    onClick = onTogglePin
                )
            }
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .pointerInput(revealPx) {
                    fun sideFor(position: Float): Int = when {
                        position > revealPx * 0.3f -> 1
                        position < -revealPx * 0.3f -> -1
                        else -> 0
                    }
                    fun settle(side: Int) {
                        if (side != 0) {
                            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        }
                        scope.launch {
                            offset.animateTo(
                                targetValue = if (side > 0) revealPx else if (side < 0) -revealPx else 0f,
                                animationSpec = settleAnimation
                            )
                        }
                        onOpenSideChange(side)
                    }
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val next = (offset.value + dragAmount).coerceIn(-revealPx, revealPx)
                            scope.launch { offset.snapTo(next) }
                        },
                        onDragEnd = { settle(sideFor(offset.value)) },
                        onDragCancel = { settle(sideFor(offset.value)) }
                    )
                }
        ) {
            EventRow(
                event = event,
                onOpen = { if (offset.value != 0f) onOpenSideChange(0) else onOpen() },
                onRecordOne = onRecordOne,
                modifier = Modifier.semantics {
                    // Screen-reader alternative to swiping.
                    customActions = listOf(
                        CustomAccessibilityAction(if (event.isPinned) "取消置顶" else "置顶") {
                            onTogglePin()
                            true
                        },
                        CustomAccessibilityAction("修改名称") {
                            onRename()
                            true
                        },
                        CustomAccessibilityAction("删除事件") {
                            onDelete()
                            true
                        }
                    )
                }
            )
        }
    }
}

/** One revealed action behind an event card during swipe-to-reveal. */
@Composable
private fun SwipeActionButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    width: Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(containerColor)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EventRow(
    event: EventItem,
    onOpen: () -> Unit,
    onRecordOne: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val chipInteraction = remember { MutableInteractionSource() }
    BoardCard(modifier = modifier, onClick = onOpen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(scheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = event.name.trim().take(1).ifEmpty { "?" },
                    color = scheme.onPrimaryContainer,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = event.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (event.isPinned) {
                        Spacer(Modifier.width(6.dp))
                        BoardBadge(text = "置顶")
                    }
                }
                Spacer(Modifier.height(3.dp))
                if (event.totalCount == 0) {
                    Text(
                        text = "还没有记录",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "共 ",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                        AnimatedMetric(
                            value = event.totalCount.toString(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurfaceVariant
                        )
                        Text(
                            text = " 次 · ${lastActivityLabel(event.lastOccurredAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Surface(
                onClick = onRecordOne,
                interactionSource = chipInteraction,
                modifier = Modifier
                    .width(58.dp)
                    .height(48.dp)
                    .pressScale(chipInteraction)
                    .semantics { contentDescription = "${event.name} 记录一次" },
                shape = RoundedCornerShape(14.dp),
                color = scheme.primary,
                contentColor = scheme.onPrimary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "+1",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    eventCount: Int,
    occurrenceCount: Int,
    selectedPalette: EventPalette,
    onPaletteChange: (EventPalette) -> Unit,
    themeMode: EventThemeMode,
    onThemeModeChange: (EventThemeMode) -> Unit,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    updateStatus: String,
    isCheckingUpdate: Boolean,
    isDownloadingUpdate: Boolean,
    onCheckUpdates: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BoardIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "设置",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        item(key = "stats") {
            BoardPanel(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatColumn(
                        dotColor = BoardUi.Blue,
                        label = "事件",
                        value = eventCount.toString(),
                        unit = "个",
                        modifier = Modifier.weight(1f)
                    )
                    StatColumn(
                        dotColor = BoardUi.Purple,
                        label = "记录",
                        value = occurrenceCount.toString(),
                        unit = "条",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        item(key = "appearance") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BoardSectionHeader(title = "外观", subtitle = "主题色与显示模式")
                BoardCard(contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EventPalette.entries.forEach { palette ->
                            PaletteSwatch(
                                palette = palette,
                                selected = palette == selectedPalette,
                                onClick = { onPaletteChange(palette) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(selectedPalette.previewColor)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "主题色 · ${selectedPalette.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Column(Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = "显示模式",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        BoardSegmentedTabs(
                            labels = EventThemeMode.entries.map { it.label },
                            descriptions = listOf("跟随系统外观", "浅色模式", "深色模式"),
                            selectedIndex = themeMode.ordinal,
                            onSelect = { onThemeModeChange(EventThemeMode.entries[it]) }
                        )
                    }
                }
            }
        }
        item(key = "data") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BoardSectionHeader(
                    title = "数据与迁移",
                    subtitle = "$eventCount 个事件 · $occurrenceCount 条记录保存在本机"
                )
                BoardCard {
                    SettingsActionRow(
                        title = "导出备份",
                        subtitle = "保存所有事件和发生记录",
                        action = "导出",
                        onClick = onExport
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    SettingsActionRow(
                        title = "导入备份",
                        subtitle = "从备份恢复并合并到本机数据",
                        action = "导入",
                        onClick = onImport
                    )
                }
            }
        }
        item(key = "update") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BoardSectionHeader(title = "应用更新", subtitle = updateStatus)
                BoardCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = "更新包会先校验完整性，再交给 Android 系统安装。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(12.dp))
                    BoardPrimaryButton(
                        text = if (isCheckingUpdate) "正在检查…" else if (isDownloadingUpdate) "正在下载…" else "检查更新",
                        onClick = onCheckUpdates,
                        enabled = !isCheckingUpdate && !isDownloadingUpdate,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        item(key = "footer") {
            Text(
                text = "event ${BuildConfig.VERSION_NAME}",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 8.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
    }
}

@Composable
private fun PaletteSwatch(palette: EventPalette, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "${palette.label}色主题" },
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(38.dp)
                    .border(1.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
            )
        }
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(palette.previewColor),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = palette.previewColor.contrastInk(),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(title: String, subtitle: String, action: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(1.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(10.dp))
        Text(action, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(2.dp))
        Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 20.sp)
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun EventNameSheet(
    title: String,
    confirmLabel: String,
    initialName: String = "",
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember(title, initialName) { mutableStateOf(initialName) }
    val cleanName = name.trim()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(180)
        runCatching { focusRequester.requestFocus() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outlineVariant) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                singleLine = true,
                label = { Text("事件名称") },
                placeholder = { Text("例如：喝水、运动") },
                shape = BoardShapes.Control,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    cursorColor = MaterialTheme.colorScheme.primary
                ),
                supportingText = {
                    Text(
                        "${cleanName.length}/60",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (cleanName.isNotEmpty()) onSave(cleanName) })
            )
            Text(
                "每次点击只记录一条发生记录。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            BoardPrimaryButton(
                text = confirmLabel,
                onClick = { if (cleanName.isNotEmpty()) onSave(cleanName) },
                enabled = cleanName.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                height = 50.dp
            )
        }
    }
}

private fun lastActivityLabel(timestamp: Long?): String {
    if (timestamp == null) return "还没有记录"
    val today = LocalDate.now()
    val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (date) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        else -> date.format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))
    }
}
