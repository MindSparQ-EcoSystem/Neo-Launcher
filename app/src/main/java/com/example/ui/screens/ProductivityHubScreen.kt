package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CountdownCategory
import com.example.data.model.CountdownEvent
import com.example.data.model.Habit
import com.example.data.model.WaterLog
import com.example.data.remote.NeoFirestoreRepository
import com.example.ui.components.NeoButton
import com.example.ui.components.NeoCard
import com.example.ui.components.NeoCircularProgress
import com.example.ui.components.NeoSectionHeader
import com.example.ui.components.NeoStatusPill
import com.example.ui.components.NeoSurfaceStyle
import com.example.ui.theme.LocalNeoTokens
import com.example.viewmodel.HubTab
import com.example.viewmodel.NeoDestination
import com.example.viewmodel.NeoLauncherViewModel
import com.example.viewmodel.TimerPhase
import com.example.viewmodel.TimerState
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

@Composable
fun ProductivityHubScreen(
    viewModel: NeoLauncherViewModel,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    val activeTab by viewModel.selectedHubTab.collectAsStateWithLifecycle()

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val waterLogs by viewModel.waterLogs.collectAsStateWithLifecycle()
    val countdowns by viewModel.countdowns.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val notes by viewModel.quickNotes.collectAsStateWithLifecycle()
    val recordings by viewModel.voiceRecordings.collectAsStateWithLifecycle()
    val recorderState by viewModel.recorderState.collectAsStateWithLifecycle()
    val compass by viewModel.compassReading.collectAsStateWithLifecycle()
    val smartDevices by viewModel.smartDevices.collectAsStateWithLifecycle()
    val smartBridge by viewModel.smartBridge.collectAsStateWithLifecycle()
    val bridgeStatus by viewModel.bridgeStatusMessage.collectAsStateWithLifecycle()
    val activeScene by viewModel.activeSceneLabel.collectAsStateWithLifecycle()
    val memoryStorage by viewModel.memoryStorage.collectAsStateWithLifecycle()
    val securityScanState by viewModel.securityScanState.collectAsStateWithLifecycle()

    val tabsRowState = rememberLazyListState()
    LaunchedEffect(activeTab) {
        val idx = HubTab.entries.indexOf(activeTab)
        if (idx >= 0) tabsRowState.animateScrollToItem(idx)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        NeoSectionHeader(
            title = "NEO Smart Hub",
            subtitle = "Internal tools, productivity & Smart Home Phase 2"
        )
        Spacer(Modifier.height(10.dp))

        LazyRow(
            state = tabsRowState,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(HubTab.entries) { section ->
                FilterChip(
                    selected = activeTab == section,
                    onClick = { viewModel.selectHubTab(section) },
                    label = { Text(section.label, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.primary,
                        selectedLabelColor = if (tokens.isDark) tokens.background else MaterialTheme.colorScheme.onPrimary,
                        containerColor = tokens.surface,
                        labelColor = tokens.textSecondary
                    ),
                    modifier = Modifier.testTag("hub_tab_${section.name.lowercase()}")
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        when (activeTab) {
            HubTab.HYDRATION -> HydrationSection(
                goalMl = profile.waterGoalMl,
                servingMl = profile.waterServingMl,
                logs = waterLogs,
                onLogDelta = { viewModel.addWaterGlass(it) },
                onUpdateGoals = { g, s -> viewModel.updateWaterGoals(g, s) }
            )
            HubTab.COUNTDOWNS -> CountdownSection(
                countdowns = countdowns,
                onAdd = { title, cat, millis, allDay, repeat ->
                    viewModel.addCountdown(title, cat, millis, allDay, repeat)
                },
                onDelete = { viewModel.deleteCountdown(it) }
            )
            HubTab.HABITS_FOCUS -> HabitsAndFocusSection(
                habits = habits,
                timerState = timerState,
                onAddHabit = { title -> viewModel.addHabit(title, "bolt") },
                onToggleHabit = { viewModel.toggleHabitToday(it) },
                onDeleteHabit = { viewModel.deleteHabit(it) },
                onSetTimer = { viewModel.setTimerDuration(it) },
                onStartPauseTimer = { viewModel.startOrPauseTimer() },
                onResetTimer = { viewModel.resetTimer() }
            )
            HubTab.NOTES -> NotesStudioSection(
                notes = notes,
                onSaveNote = { title, body, id, pinned -> viewModel.saveQuickNote(title, body, id, pinned) },
                onTogglePin = { viewModel.togglePinNote(it) },
                onDeleteNote = { viewModel.deleteQuickNote(it) }
            )
            HubTab.VOICE_RECORDER -> VoiceRecorderSection(
                recorderState = recorderState,
                recordings = recordings,
                onStartRecording = { viewModel.startVoiceRecording() },
                onTogglePause = { viewModel.togglePauseVoiceRecording() },
                onStopRecording = { viewModel.stopVoiceRecording(it) },
                onTogglePlay = { viewModel.togglePlayRecording(it) },
                onCycleSpeed = { viewModel.cycleRecorderPlaybackSpeed() },
                onDeleteRecording = { viewModel.deleteVoiceRecording(it) },
                onAskNeoAi = { viewModel.navigateTo(NeoDestination.AI) },
                onPermissionDenied = { viewModel.showMessage("Microphone permission is required for voice recording.") }
            )
            HubTab.CALCULATOR -> CalculatorStudioSection()
            HubTab.COMPASS -> CompassFullSection(compass = compass)
            HubTab.CLEANER_GUARD -> CleanerSecuritySection(
                snapshot = memoryStorage,
                scanState = securityScanState,
                onRefreshHealth = { viewModel.refreshDeviceHealth() },
                onCleanCaches = { viewModel.cleanDeviceCaches() },
                onRunFullScan = { viewModel.runFullSecurityScan() },
                onOpenUsageAccess = { viewModel.openUsageAccessSettings() },
                onOpenSystemStorage = { viewModel.openSystemStorageSettings() },
                onOpenAppInfo = { viewModel.openAppInfoSettings(it) },
                onUninstallApp = { viewModel.openUninstallApp(it) }
            )
            HubTab.SMART_HOME -> SmartHomeHubSection(
                devices = smartDevices,
                bridgeConfig = smartBridge,
                bridgeStatus = bridgeStatus,
                activeScene = activeScene,
                onSaveBridge = { name, url, token -> viewModel.saveSmartBridgeConfig(name, url, token) },
                onTestBridge = { viewModel.testSmartBridgeConnection() },
                onAddDevice = { name, room, type, haId, onUrl, offUrl ->
                    viewModel.addSmartDevice(name, room, type, haId, onUrl, offUrl)
                },
                onToggleDevice = { viewModel.toggleSmartDevice(it) },
                onUpdateLevel = { dev, lvl -> viewModel.updateSmartDeviceLevel(dev, lvl) },
                onDeleteDevice = { viewModel.deleteSmartDevice(it) },
                onRunScene = { viewModel.runSmartScene(it) }
            )
        }
    }
}

@Composable
private fun HydrationSection(
    goalMl: Long,
    servingMl: Long,
    logs: List<WaterLog>,
    onLogDelta: (Long) -> Unit,
    onUpdateGoals: (Long, Long) -> Unit
) {
    val tokens = LocalNeoTokens.current
    val todayKey = remember { NeoFirestoreRepository.todayDateKey() }
    val todayLog = logs.firstOrNull { it.dateKey == todayKey }
    val consumed = todayLog?.consumedMl ?: 0L
    val progress = if (goalMl > 0) consumed.toFloat() / goalMl.toFloat() else 0f

    var showGoalDialog by remember { mutableStateOf(false) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 24.dp) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NeoCircularProgress(
                        progress = progress,
                        centerLabel = "${consumed}ml",
                        subLabel = "of ${goalMl}ml",
                        accentColor = tokens.secondary,
                        size = 148.dp
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeoButton(
                            text = "-${servingMl}ml",
                            icon = Icons.Rounded.Remove,
                            primary = false,
                            onClick = { onLogDelta(-servingMl) },
                            modifier = Modifier.testTag("water_minus_btn")
                        )
                        NeoButton(
                            text = "+${servingMl}ml",
                            icon = Icons.Rounded.WaterDrop,
                            primary = true,
                            onClick = { onLogDelta(servingMl) },
                            modifier = Modifier.testTag("water_plus_btn")
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { showGoalDialog = true }) {
                        Text("Edit Daily Goal (${goalMl}ml • ${servingMl}ml glass)")
                    }
                }
            }
        }

        item {
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 20.dp) {
                Column {
                    Text("Recent 7-Day Hydration", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Spacer(Modifier.height(12.dp))
                    if (logs.isEmpty()) {
                        Text(
                            text = "Start logging glasses today to build your cloud-synced hydration streak.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(110.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            logs.take(7).reversed().forEach { entry ->
                                val ratio = if (entry.goalMl > 0) (entry.consumedMl.toFloat() / entry.goalMl).coerceIn(0.08f, 1f) else 0.1f
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .height((76 * ratio).dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (ratio >= 1f) tokens.success else tokens.secondary)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(entry.dateKey.takeLast(2), style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGoalDialog) {
        var goalInput by remember { mutableStateOf(goalMl.toString()) }
        var servingInput by remember { mutableStateOf(servingMl.toString()) }
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            containerColor = tokens.surface,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textPrimary,
            title = { Text("Hydration Targets") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = { goalInput = it.filter(Char::isDigit) },
                        label = { Text("Daily Goal (ml)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = servingInput,
                        onValueChange = { servingInput = it.filter(Char::isDigit) },
                        label = { Text("Serving Size (ml)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val g = goalInput.toLongOrNull() ?: goalMl
                    val s = servingInput.toLongOrNull() ?: servingMl
                    onUpdateGoals(g, s)
                    showGoalDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showGoalDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CountdownSection(
    countdowns: List<CountdownEvent>,
    onAdd: (String, CountdownCategory, Long, Boolean, Boolean) -> Unit,
    onDelete: (String) -> Unit
) {
    val tokens = LocalNeoTokens.current
    var showAddDialog by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            NeoButton(
                text = "New Countdown Event",
                icon = Icons.Rounded.Add,
                onClick = { showAddDialog = true },
                modifier = Modifier.fillMaxWidth().testTag("add_countdown_button")
            )
        }

        if (countdowns.isEmpty()) {
            item {
                NeoCard(style = NeoSurfaceStyle.INSET) {
                    Text(
                        text = "No countdowns yet. Add birthdays, exams, trips, or milestones to track them live to the second.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
                    )
                }
            }
        }

        items(countdowns, key = { it.id }) { cd ->
            val diff = cd.targetEpochMillis - nowMillis
            val isPast = diff <= 0L
            val days = if (isPast) 0L else TimeUnit.MILLISECONDS.toDays(diff)
            val hours = if (isPast) 0L else TimeUnit.MILLISECONDS.toHours(diff) % 24
            val mins = if (isPast) 0L else TimeUnit.MILLISECONDS.toMinutes(diff) % 60
            val secs = if (isPast) 0L else TimeUnit.MILLISECONDS.toSeconds(diff) % 60
            val cat = CountdownCategory.safeValueOf(cd.category)

            NeoCard(
                style = if (!isPast && days == 0L) NeoSurfaceStyle.GLOW_ACCENT else NeoSurfaceStyle.RAISED,
                cornerRadius = 20.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Event, contentDescription = null, tint = tokens.primary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(cd.title, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                NeoStatusPill(
                                    label = if (isPast) "COMPLETED" else cat.label,
                                    color = if (isPast) tokens.textSecondary else tokens.secondary
                                )
                            }
                        }
                        IconButton(onClick = { onDelete(cd.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete countdown", tint = tokens.error)
                        }
                    }

                    if (!isPast) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CountdownDigitBlock(String.format("%02d", days), "DAYS", tokens.primary, Modifier.weight(1f))
                            CountdownDigitBlock(String.format("%02d", hours), "HRS", tokens.secondary, Modifier.weight(1f))
                            CountdownDigitBlock(String.format("%02d", mins), "MIN", tokens.textPrimary, Modifier.weight(1f))
                            CountdownDigitBlock(String.format("%02d", secs), "SEC", tokens.primary, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var daysAhead by remember { mutableStateOf("1") }
        var hoursAhead by remember { mutableStateOf("0") }
        var category by remember { mutableStateOf(CountdownCategory.CUSTOM) }
        var repeatYearly by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = tokens.surface,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textPrimary,
            title = { Text("Create Live Countdown") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event Title") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = daysAhead,
                            onValueChange = { daysAhead = it.filter(Char::isDigit) },
                            label = { Text("Days") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = hoursAhead,
                            onValueChange = { hoursAhead = it.filter(Char::isDigit) },
                            label = { Text("Hours") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("1h" to (0 to 1), "6h" to (0 to 6), "1d" to (1 to 0), "7d" to (7 to 0), "30d" to (30 to 0))) { (lbl, pair) ->
                            FilterChip(
                                selected = daysAhead == pair.first.toString() && hoursAhead == pair.second.toString(),
                                onClick = {
                                    daysAhead = pair.first.toString()
                                    hoursAhead = pair.second.toString()
                                },
                                label = { Text(lbl) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.secondary,
                                    selectedLabelColor = if (tokens.isDark) tokens.background else MaterialTheme.colorScheme.onPrimary,
                                    containerColor = tokens.surfaceInset,
                                    labelColor = tokens.textSecondary
                                )
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CountdownCategory.entries) { cat ->
                            FilterChip(
                                selected = cat == category,
                                onClick = { category = cat },
                                label = { Text(cat.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.primary,
                                    selectedLabelColor = if (tokens.isDark) tokens.background else MaterialTheme.colorScheme.onPrimary,
                                    containerColor = tokens.surfaceInset,
                                    labelColor = tokens.textSecondary
                                )
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = repeatYearly, onCheckedChange = { repeatYearly = it })
                        Text("Repeat yearly", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val d = (daysAhead.toLongOrNull() ?: 0L).coerceIn(0L, 3650L)
                    val h = (hoursAhead.toLongOrNull() ?: 0L).coerceIn(0L, 23L)
                    val totalMs = (TimeUnit.DAYS.toMillis(d) + TimeUnit.HOURS.toMillis(h)).coerceAtLeast(TimeUnit.MINUTES.toMillis(15))
                    if (title.isNotBlank()) {
                        onAdd(title.trim(), category, System.currentTimeMillis() + totalMs, h == 0L, repeatYearly)
                        showAddDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun HabitsAndFocusSection(
    habits: List<Habit>,
    timerState: TimerState,
    onAddHabit: (String) -> Unit,
    onToggleHabit: (Habit) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onSetTimer: (Int) -> Unit,
    onStartPauseTimer: () -> Unit,
    onResetTimer: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    val todayKey = remember { NeoFirestoreRepository.todayDateKey() }
    var newHabitTitle by remember { mutableStateOf("") }

    val mins = timerState.remainingSeconds / 60
    val secs = timerState.remainingSeconds % 60
    val timerProgress = if (timerState.totalSeconds > 0) timerState.remainingSeconds.toFloat() / timerState.totalSeconds.toFloat() else 0f

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 24.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("NEO Focus Timer", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    NeoCircularProgress(
                        progress = timerProgress,
                        centerLabel = String.format("%02d:%02d", mins, secs),
                        subLabel = timerState.phase.name,
                        accentColor = tokens.primary,
                        size = 136.dp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 15, 25, 45).forEach { preset ->
                            FilterChip(
                                selected = timerState.totalSeconds == preset * 60,
                                onClick = { onSetTimer(preset) },
                                label = { Text("${preset}m") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.primary,
                                    selectedLabelColor = if (tokens.isDark) tokens.background else MaterialTheme.colorScheme.onPrimary,
                                    containerColor = tokens.surface,
                                    labelColor = tokens.textSecondary
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NeoButton(
                            text = if (timerState.phase == TimerPhase.RUNNING) "Pause" else "Start",
                            icon = if (timerState.phase == TimerPhase.RUNNING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            onClick = onStartPauseTimer,
                            modifier = Modifier.testTag("focus_timer_toggle")
                        )
                        NeoButton(text = "Reset", icon = Icons.Rounded.Refresh, primary = false, onClick = onResetTimer)
                    }
                }
            }
        }

        item {
            NeoCard(style = NeoSurfaceStyle.RAISED, cornerRadius = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newHabitTitle,
                        onValueChange = { newHabitTitle = it },
                        placeholder = { Text("Add a daily habit...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    NeoButton(
                        text = "Add",
                        onClick = {
                            if (newHabitTitle.isNotBlank()) {
                                onAddHabit(newHabitTitle.trim())
                                newHabitTitle = ""
                            }
                        },
                        modifier = Modifier.testTag("add_habit_button")
                    )
                }
            }
        }

        items(habits, key = { it.id }) { habit ->
            val doneToday = habit.lastCompletedDate == todayKey
            NeoCard(
                style = if (doneToday) NeoSurfaceStyle.GLOW_ACCENT else NeoSurfaceStyle.RAISED,
                cornerRadius = 18.dp,
                onClick = { onToggleHabit(habit) }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (doneToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (doneToday) "Completed today" else "Mark complete",
                        tint = if (doneToday) tokens.success else tokens.textSecondary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(habit.title, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                        Text("Streak: ${habit.streakCount} days", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                    }
                    IconButton(onClick = { onDeleteHabit(habit.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete habit", tint = tokens.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownDigitBlock(
    value: String,
    unit: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    NeoCard(
        style = NeoSurfaceStyle.INSET,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary
            )
        }
    }
}
