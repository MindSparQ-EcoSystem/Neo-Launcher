package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ClockLayoutStyle
import com.example.data.local.HomeLayoutMode
import com.example.data.model.CountdownCategory
import com.example.data.model.CountdownEvent
import com.example.data.model.HomeShortcut
import com.example.data.model.InstalledApp
import com.example.data.model.WeatherSnapshot
import com.example.data.remote.NeoFirestoreRepository
import com.example.launcher.LauncherEngine
import com.example.tools.NEO_AMBIENT_TRACKS
import com.example.ui.components.Clean3DHomeScreen
import com.example.ui.components.ClockDesignStudioDialog
import com.example.ui.components.CustomizableClockCard
import com.example.ui.components.NeoButton
import com.example.ui.components.NeoCard
import com.example.ui.components.NeoCircularProgress
import com.example.ui.components.NeoIconTile
import com.example.ui.components.NeoSlider
import com.example.ui.components.NeoStatusPill
import com.example.ui.components.NeoSurfaceStyle
import com.example.ui.components.QuickUtilityDropdownShade
import com.example.ui.components.WeatherForecastSheet
import com.example.ui.theme.LocalNeoTokens
import com.example.ui.theme.NeoThemeMode
import com.example.viewmodel.BriefingState
import com.example.viewmodel.HubTab
import com.example.viewmodel.NeoDestination
import com.example.viewmodel.NeoLauncherViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@Composable
fun HomeDashboardScreen(
    viewModel: NeoLauncherViewModel,
    launcherEngine: LauncherEngine,
    onRequestDefaultLauncher: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalNeoTokens.current
    val context = LocalContext.current

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val homeLayout by viewModel.homeLayoutConfig.collectAsStateWithLifecycle()
    val clockDesign by viewModel.clockDesign.collectAsStateWithLifecycle()
    val compass by viewModel.compassReading.collectAsStateWithLifecycle()
    val recorderState by viewModel.recorderState.collectAsStateWithLifecycle()
    val recordings by viewModel.voiceRecordings.collectAsStateWithLifecycle()
    val smartDevices by viewModel.smartDevices.collectAsStateWithLifecycle()
    val smartBridge by viewModel.smartBridge.collectAsStateWithLifecycle()
    val activeScene by viewModel.activeSceneLabel.collectAsStateWithLifecycle()
    val ambientPlaying by viewModel.ambientPlaying.collectAsStateWithLifecycle()
    val ambientTrackIdx by viewModel.ambientTrackIndex.collectAsStateWithLifecycle()

    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val weatherLoading by viewModel.weatherLoading.collectAsStateWithLifecycle()
    val weatherError by viewModel.weatherError.collectAsStateWithLifecycle()
    val waterLogs by viewModel.waterLogs.collectAsStateWithLifecycle()
    val countdowns by viewModel.countdowns.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val shortcuts by viewModel.homeShortcuts.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isDefaultLauncher by viewModel.isDefaultLauncher.collectAsStateWithLifecycle()
    val torchEnabled by viewModel.torchEnabled.collectAsStateWithLifecycle()
    val musicPlaying by viewModel.musicPlaying.collectAsStateWithLifecycle()
    val mediaVolume by viewModel.mediaVolume.collectAsStateWithLifecycle()
    val calendarEvents by viewModel.calendarEvents.collectAsStateWithLifecycle()
    val battery by viewModel.battery.collectAsStateWithLifecycle()
    val briefingState by viewModel.briefingState.collectAsStateWithLifecycle()

    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    var dropdownExpanded by remember { mutableStateOf(false) }
    var showClockStudio by remember { mutableStateOf(false) }
    var showCityDialog by remember { mutableStateOf(false) }
    var showWeatherSheet by remember { mutableStateOf(false) }
    var showQuickCountdownDialog by remember { mutableStateOf(false) }
    var showPinAppDialog by remember { mutableStateOf(false) }
    var openFolder by remember { mutableStateOf<HomeShortcut?>(null) }
    var mediaSearchQuery by remember { mutableStateOf("") }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.refreshDeviceState()
        else viewModel.showMessage("Calendar permission not granted.")
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchLastCoarseLocation(
                context = context,
                onResult = { lat, lon -> viewModel.refreshWeatherByLocation(lat, lon, context) },
                onUnavailable = {
                    viewModel.showMessage("GPS fix unavailable — choose a city manually.")
                    showCityDialog = true
                }
            )
        } else {
            viewModel.showMessage("Location denied — choose a city manually.")
            showCityDialog = true
        }
    }

    fun requestLiveGpsWeather() {
        locationPermLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    val todayWater = remember(waterLogs) {
        waterLogs.firstOrNull { it.dateKey == NeoFirestoreRepository.todayDateKey() }
    }
    val nextCountdown = remember(countdowns, nowMillis) {
        countdowns.firstOrNull { it.targetEpochMillis >= nowMillis } ?: countdowns.lastOrNull()
    }
    val appByPkg = remember(installedApps) { installedApps.associateBy { it.packageName } }
    val enabledCards = profile.enabledCards

    if (homeLayout.mode == HomeLayoutMode.CLEAN_3D_MINIMAL) {
        Clean3DHomeScreen(
            layoutConfig = homeLayout,
            nowMillis = nowMillis,
            is24h = profile.clock24h,
            weather = weather,
            isCelsius = profile.weatherCelsius,
            shortcuts = shortcuts,
            installedApps = installedApps,
            onUpdateLayout = { viewModel.updateHomeLayoutConfig(it) },
            onEditClock = { showClockStudio = true },
            onEditCity = { showCityDialog = true },
            onOpenAi = { viewModel.openLiveVoice() },
            onOpenApps = { viewModel.openSpotlight() },
            onLaunchApp = { viewModel.launchApp(it) },
            onOpenFolder = { openFolder = it },
            modifier = modifier
        )
    } else LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 0. Pull-Down / Dropdown Quick Utility Shade with Live Sensor Compass & All 12 Tools
        item(key = "quick_dropdown") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount > 16f) dropdownExpanded = true
                            else if (dragAmount < -16f) dropdownExpanded = false
                        }
                    }
            ) {
                QuickUtilityDropdownShade(
                    expanded = dropdownExpanded,
                    onToggleExpanded = { dropdownExpanded = !dropdownExpanded },
                    compass = compass,
                    torchEnabled = torchEnabled,
                    isRecordingVoice = recorderState.isRecording,
                    isDarkTheme = tokens.isDark,
                    onToggleTorch = { viewModel.toggleTorch() },
                    onOpenCompassFull = {
                        dropdownExpanded = false
                        viewModel.openHubTab(HubTab.COMPASS)
                    },
                    onOpenVoiceRecorder = {
                        dropdownExpanded = false
                        viewModel.openHubTab(HubTab.VOICE_RECORDER)
                    },
                    onOpenNotes = {
                        dropdownExpanded = false
                        viewModel.openHubTab(HubTab.NOTES)
                    },
                    onOpenCalculator = {
                        dropdownExpanded = false
                        viewModel.openHubTab(HubTab.CALCULATOR)
                    },
                    onOpenTimer = {
                        dropdownExpanded = false
                        viewModel.openHubTab(HubTab.HABITS_FOCUS)
                    },
                    onOpenSmartHome = {
                        dropdownExpanded = false
                        viewModel.openHubTab(HubTab.SMART_HOME)
                    },
                    onOpenHydration = {
                        dropdownExpanded = false
                        viewModel.openHubTab(HubTab.HYDRATION)
                    },
                    onOpenCleaner = {
                        dropdownExpanded = false
                        viewModel.openHubTab(HubTab.CLEANER_GUARD)
                    },
                    onOpenBrowser = {
                        dropdownExpanded = false
                        launcherEngine.openDefaultBrowser()
                            .onFailure { viewModel.showMessage("No browser available") }
                    },
                    onOpenCamera = {
                        dropdownExpanded = false
                        launcherEngine.openCameraApp()
                            .onFailure { viewModel.showMessage("No camera app available") }
                    },
                    onToggleTheme = {
                        val next = if (tokens.isDark) NeoThemeMode.SOFT_LIGHT else NeoThemeMode.OBSIDIAN_DARK
                        viewModel.setThemeMode(next)
                    },
                    onOpenWifiSettings = { launcherEngine.openWifiSettings() }
                )
            }
        }

        // 1. Greeting & Dual Theme Header
        item(key = "header") {
            val cal = remember(nowMillis / 60_000L) { Calendar.getInstance().apply { timeInMillis = nowMillis } }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val greeting = when {
                hour < 12 -> "Good Morning"
                hour < 17 -> "Good Afternoon"
                else -> "Good Evening"
            }
            val firstName = profile.displayName.substringBefore(" ").ifBlank { "Explorer" }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$greeting, $firstName",
                        style = MaterialTheme.typography.headlineMedium,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    NeoStatusPill(
                        label = if (isDefaultLauncher) "HOME ACTIVE" else "SET HOME",
                        color = if (isDefaultLauncher) tokens.success else tokens.secondary,
                        modifier = Modifier
                            .clickable { onRequestDefaultLauncher() }
                            .testTag("default_launcher_chip")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeoCard(
                        style = NeoSurfaceStyle.RAISED,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(10.dp),
                        onClick = { viewModel.openSpotlight() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_spotlight_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Open NEO Spotlight Search",
                            tint = tokens.primary
                        )
                    }
                    NeoCard(
                        style = NeoSurfaceStyle.RAISED,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(10.dp),
                        onClick = {
                            viewModel.updateHomeLayoutConfig(homeLayout.copy(mode = HomeLayoutMode.CLEAN_3D_MINIMAL))
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_clean_3d_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wallpaper,
                            contentDescription = "Switch to Clean 3D Home",
                            tint = tokens.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    NeoCard(
                        style = NeoSurfaceStyle.RAISED,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(10.dp),
                        onClick = {
                            val next = if (tokens.isDark) NeoThemeMode.SOFT_LIGHT else NeoThemeMode.OBSIDIAN_DARK
                            viewModel.setThemeMode(next)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (tokens.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Day/Night theme",
                            tint = tokens.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    NeoCard(
                        style = NeoSurfaceStyle.RAISED,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(10.dp),
                        onClick = { viewModel.navigateTo(NeoDestination.SETTINGS) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_customize_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Customize dashboard",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // 2. Customizable Clock Studio Card
        if ("CLOCK" in enabledCards) {
            item(key = "clock") {
                CustomizableClockCard(
                    nowMillis = nowMillis,
                    is24h = profile.clock24h,
                    showSeconds = profile.showSeconds,
                    design = clockDesign,
                    onEditClock = { showClockStudio = true },
                    onQuickCycleLayout = {
                        val all = ClockLayoutStyle.entries
                        val nextIdx = (all.indexOf(clockDesign.layout) + 1) % all.size
                        viewModel.updateClockDesign(clockDesign.copy(layout = all[nextIdx]))
                    }
                )
            }
        }

        // 3. Pinned Home Apps & Folders Row (+ Pin button directly on Home!)
        item(key = "pinned_shortcuts") {
            PinnedShortcutsSection(
                shortcuts = shortcuts,
                appByPkg = appByPkg,
                onLaunchApp = { viewModel.launchApp(it) },
                onOpenFolder = { openFolder = it },
                onPinNewApp = { showPinAppDialog = true },
                onOpenDrawer = { viewModel.navigateTo(NeoDestination.APPS) }
            )
        }

        // 4. NEO AI Daily Briefing Card
        if ("AI_BRIEFING" in enabledCards) {
            item(key = "ai_briefing") {
                AiBriefingCard(
                    state = briefingState,
                    onRefresh = { viewModel.generateDailyBriefing() },
                    onOpenAi = { viewModel.navigateTo(NeoDestination.AI) }
                )
            }
        }

        // 5. Real-Time Weather Card (Open-Meteo — tap for Today/Weekly/16-Day Studio + GPS + Maps)
        if ("WEATHER" in enabledCards) {
            item(key = "weather") {
                WeatherDashboardCard(
                    weather = weather,
                    isCelsius = profile.weatherCelsius,
                    isLoading = weatherLoading,
                    errorText = weatherError,
                    onOpenFullForecast = {
                        if (weather != null) showWeatherSheet = true else showCityDialog = true
                    },
                    onToggleUnit = { viewModel.toggleWeatherUnit() },
                    onEditCity = { showCityDialog = true },
                    onUseGps = { requestLiveGpsWeather() },
                    onOpenMaps = { viewModel.openWeatherInMaps() },
                    onRefresh = { viewModel.refreshWeather(profile.weatherCity) }
                )
            }
        }

        // 7. Hydration & Countdown Full Interactive Cards
        if ("WATER" in enabledCards || "COUNTDOWN" in enabledCards) {
            item(key = "water_countdown") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if ("WATER" in enabledCards) {
                        val consumed = todayWater?.consumedMl ?: 0L
                        val goal = profile.waterGoalMl.coerceAtLeast(250L)
                        val progress = (consumed.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
                        NeoCard(
                            style = NeoSurfaceStyle.RAISED,
                            onClick = { viewModel.openHubTab(HubTab.HYDRATION) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                NeoCircularProgress(
                                    progress = progress,
                                    centerLabel = "${(progress * 100).roundToInt()}%",
                                    subLabel = "$consumed ml",
                                    accentColor = tokens.secondary,
                                    size = 96.dp
                                )
                                Spacer(Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.WaterDrop,
                                            contentDescription = "Water tracker",
                                            tint = tokens.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Hydration", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Goal: $goal ml • Tap card for 7-day log",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textSecondary
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        NeoButton(
                                            text = "+${profile.waterServingMl}ml",
                                            icon = Icons.Rounded.Add,
                                            primary = true,
                                            onClick = { viewModel.addWaterGlass() },
                                            modifier = Modifier.testTag("home_add_water_btn")
                                        )
                                        NeoCard(
                                            style = NeoSurfaceStyle.INSET,
                                            cornerRadius = 14.dp,
                                            contentPadding = PaddingValues(10.dp),
                                            onClick = { viewModel.addWaterGlass(-profile.waterServingMl) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("home_remove_water_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Remove,
                                                contentDescription = "Undo cup",
                                                tint = tokens.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if ("COUNTDOWN" in enabledCards) {
                        CountdownHighlightCard(
                            event = nextCountdown,
                            nowMillis = nowMillis,
                            onAddQuick = { showQuickCountdownDialog = true },
                            onManage = { viewModel.openHubTab(HubTab.COUNTDOWNS) }
                        )
                    }
                }
            }
        }

        // 8. Upgraded Searchable Music Player & Media Center (Drives Persistent Top Mini Player)
        if ("MEDIA" in enabledCards) {
            item(key = "media") {
                val latestMemo = recordings.firstOrNull()
                val playingMemo = latestMemo != null && recorderState.playingId == latestMemo.id
                val currentAmbient = NEO_AMBIENT_TRACKS[ambientTrackIdx.coerceIn(NEO_AMBIENT_TRACKS.indices)]
                val isActiveNow = musicPlaying || playingMemo || ambientPlaying
                val filteredTracks = remember(mediaSearchQuery) {
                    viewModel.searchAmbientTracks(mediaSearchQuery)
                }
                NeoCard(style = NeoSurfaceStyle.RAISED, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.MusicNote, "Media session", tint = tokens.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = when {
                                            playingMemo && latestMemo != null -> latestMemo.title
                                            ambientPlaying -> currentAmbient.title
                                            musicPlaying -> "System Media Playing"
                                            else -> currentAmbient.title
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when {
                                            playingMemo -> "Playing NEO Voice Memo"
                                            else -> "${currentAmbient.category} • ${currentAmbient.subtitle}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            NeoStatusPill(
                                label = if (isActiveNow) "LIVE" else "READY",
                                color = if (isActiveNow) tokens.success else tokens.secondary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        // Inline Track Search & Instant Play Picker
                        OutlinedTextField(
                            value = mediaSearchQuery,
                            onValueChange = { mediaSearchQuery = it },
                            placeholder = { Text("Search tracks (Rain, Lo-Fi, Flute, Focus…)") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("media_track_search_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredTracks, key = { it.title }) { track ->
                                val idx = NEO_AMBIENT_TRACKS.indexOf(track).coerceAtLeast(0)
                                val selected = idx == ambientTrackIdx && ambientPlaying
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.playAmbientTrack(idx) },
                                    label = {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = tokens.primary,
                                        selectedLabelColor = if (tokens.isDark) tokens.background else MaterialTheme.colorScheme.onPrimary,
                                        containerColor = tokens.surfaceInset,
                                        labelColor = tokens.textPrimary
                                    )
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { viewModel.triggerMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("media_prev_btn")
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, "Previous track", tint = tokens.textPrimary)
                            }
                            NeoCard(
                                style = NeoSurfaceStyle.GLOW_ACCENT,
                                cornerRadius = 28.dp,
                                contentPadding = PaddingValues(14.dp),
                                onClick = {
                                    if (playingMemo && latestMemo != null) {
                                        viewModel.togglePlayRecording(latestMemo)
                                    } else {
                                        viewModel.triggerMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("media_play_pause_btn")
                            ) {
                                Icon(
                                    imageVector = if (isActiveNow) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play or pause",
                                    tint = tokens.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.triggerMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("media_next_btn")
                            ) {
                                Icon(Icons.Rounded.SkipNext, "Next track", tint = tokens.textPrimary)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Vol ${(mediaVolume * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                            Spacer(Modifier.width(10.dp))
                            NeoSlider(
                                value = mediaVolume,
                                onValueChange = { viewModel.setMediaVolume(it) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(onClick = {
                                launcherEngine.openMusicApp().onFailure {
                                    viewModel.showMessage("Playing built-in NEO Focus Audio")
                                    viewModel.triggerMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                                }
                            }) { Text("Open Music App") }
                            if (latestMemo != null) {
                                TextButton(onClick = { viewModel.togglePlayRecording(latestMemo) }) {
                                    Text(if (playingMemo) "Stop Memo" else "Play Last Memo")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 9. Interactive Agenda & Battery Telemetry Card
        if ("CALENDAR" in enabledCards || "BATTERY" in enabledCards) {
            item(key = "calendar_battery") {
                val todayKey = remember { NeoFirestoreRepository.todayDateKey() }
                val pendingHabits = remember(habits, todayKey) { habits.filter { it.lastCompletedDate != todayKey } }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if ("CALENDAR" in enabledCards) {
                        NeoCard(
                            style = NeoSurfaceStyle.RAISED,
                            modifier = Modifier.weight(1.35f)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.CalendarToday, "Calendar", tint = tokens.primary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Agenda", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                                    }
                                    IconButton(
                                        onClick = {
                                            launcherEngine.openCreateCalendarEvent()
                                                .onFailure { showQuickCountdownDialog = true }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, "Add agenda event", tint = tokens.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                if (calendarEvents.isNotEmpty()) {
                                    val fmt = remember { SimpleDateFormat("EEE HH:mm", Locale.getDefault()) }
                                    calendarEvents.take(2).forEach { ev ->
                                        Text(
                                            text = ev.title,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(fmt.format(Date(ev.startMillis)), style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                        Spacer(Modifier.height(4.dp))
                                    }
                                } else {
                                    if (pendingHabits.isNotEmpty()) {
                                        Text(
                                            text = "${pendingHabits.size} habit(s) due today: ${pendingHabits.first().title}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Text(
                                            text = "No calendar events synced yet.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.textSecondary
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            onClick = { calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR) },
                                            contentPadding = PaddingValues(0.dp)
                                        ) { Text("Sync", color = tokens.primary) }
                                        TextButton(
                                            onClick = { viewModel.openHubTab(HubTab.HABITS_FOCUS) },
                                            contentPadding = PaddingValues(0.dp)
                                        ) { Text("Habits", color = tokens.secondary) }
                                    }
                                }
                            }
                        }
                    }

                    if ("BATTERY" in enabledCards) {
                        NeoCard(
                            style = NeoSurfaceStyle.RAISED,
                            modifier = Modifier.weight(0.85f)
                        ) {
                            Column {
                                Icon(
                                    imageVector = if (battery.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                    contentDescription = "Battery level",
                                    tint = if (battery.percent <= 20) tokens.error else tokens.success,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text("${battery.percent}%", style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
                                Text(
                                    text = if (battery.isCharging) "Charging" else "${battery.temperatureC}°C",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 10. Phase 2 Smart Home Hub Live Control & One-Tap Scenes Card
        item(key = "smarthome_phase2") {
            val activeCount = smartDevices.count { it.isOn }
            NeoCard(
                style = NeoSurfaceStyle.GLOW_ACCENT,
                onClick = { viewModel.openHubTab(HubTab.SMART_HOME) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_smart_hub_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart Home Hub • Phase 2", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                            Text(
                                text = when {
                                    smartBridge.isConfigured -> "Bridge: ${smartBridge.bridgeName} • $activeCount/${smartDevices.size} ON"
                                    smartDevices.isNotEmpty() -> "$activeCount/${smartDevices.size} devices configured • Tap to control"
                                    else -> "Connect Home Assistant / LAN Webhooks & run one-tap scenes"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textSecondary
                            )
                        }
                        NeoStatusPill(
                            label = activeScene ?: if (smartBridge.isConfigured) "LIVE" else "READY",
                            color = if (smartBridge.isConfigured || activeScene != null) tokens.success else tokens.secondary
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                "MORNING" to "Morning",
                                "FOCUS" to "Deep Focus",
                                "CINEMA" to "Cinema",
                                "AWAY" to "Away"
                            )
                        ) { (sceneKey, label) ->
                            FilterChip(
                                selected = activeScene?.contains(label, ignoreCase = true) == true,
                                onClick = { viewModel.runSmartScene(sceneKey) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Dialogs ---

    if (showClockStudio) {
        ClockDesignStudioDialog(
            design = clockDesign,
            is24h = profile.clock24h,
            showSeconds = profile.showSeconds,
            onUpdateDesign = { viewModel.updateClockDesign(it) },
            onUpdateClockFormat = { is24h, secs ->
                viewModel.updateClockSettings(is24h, secs, profile.analogClock)
            },
            onDismiss = { showClockStudio = false }
        )
    }

    if (showWeatherSheet && weather != null) {
        WeatherForecastSheet(
            weather = weather!!,
            isCelsius = profile.weatherCelsius,
            onToggleUnit = { viewModel.toggleWeatherUnit() },
            onUseGps = { requestLiveGpsWeather() },
            onOpenMaps = { viewModel.openWeatherInMaps() },
            onEditCity = {
                showWeatherSheet = false
                showCityDialog = true
            },
            onRefresh = { viewModel.refreshWeather(weather?.cityName ?: profile.weatherCity) },
            onDismiss = { showWeatherSheet = false }
        )
    }

    if (showCityDialog) {
        var cityInput by remember { mutableStateOf(profile.weatherCity.substringBefore(",")) }
        val popularCities = listOf("Kathmandu", "Pokhara", "Lalitpur", "Biratnagar", "Delhi", "Tokyo", "London", "New York", "Dubai")
        AlertDialog(
            onDismissRequest = { showCityDialog = false },
            title = { Text("Change Weather Location") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = cityInput,
                        onValueChange = { cityInput = it },
                        label = { Text("Enter any city worldwide") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("weather_city_input")
                    )
                    Text("Quick Pick Cities:", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(popularCities) { city ->
                            FilterChip(
                                selected = cityInput.equals(city, ignoreCase = true),
                                onClick = {
                                    cityInput = city
                                    viewModel.refreshWeather(city)
                                    showCityDialog = false
                                },
                                label = { Text(city) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.primary,
                                    selectedLabelColor = if (tokens.isDark) tokens.background else MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (cityInput.isNotBlank()) {
                        viewModel.refreshWeather(cityInput.trim())
                        showCityDialog = false
                    }
                }) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { showCityDialog = false }) { Text("Cancel") } }
        )
    }

    if (showQuickCountdownDialog) {
        var title by remember { mutableStateOf("") }
        var daysAhead by remember { mutableStateOf("7") }
        AlertDialog(
            onDismissRequest = { showQuickCountdownDialog = false },
            title = { Text("Quick Add Countdown") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Event title") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = daysAhead,
                        onValueChange = { daysAhead = it.filter(Char::isDigit) },
                        label = { Text("Days from today") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        val d = (daysAhead.toLongOrNull() ?: 7L).coerceIn(1L, 3650L)
                        viewModel.addCountdown(
                            title.trim(),
                            CountdownCategory.CUSTOM,
                            System.currentTimeMillis() + TimeUnit.DAYS.toMillis(d),
                            true,
                            false
                        )
                        showQuickCountdownDialog = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showQuickCountdownDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPinAppDialog) {
        AlertDialog(
            onDismissRequest = { showPinAppDialog = false },
            title = { Text("Pin App to Home") },
            text = {
                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(installedApps.take(40), key = { it.packageName }) { app ->
                        NeoCard(
                            style = NeoSurfaceStyle.RAISED,
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(10.dp),
                            onClick = {
                                viewModel.pinAppToHome(app, inDock = false)
                                showPinAppDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (app.icon != null) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = app.label,
                                        modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Text(app.label, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPinAppDialog = false }) { Text("Close") } }
        )
    }

    val activeFolder = openFolder
    if (activeFolder != null) {
        AlertDialog(
            onDismissRequest = { openFolder = null },
            title = { Text(activeFolder.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeFolder.folderApps.forEach { pkg ->
                        val app = appByPkg[pkg]
                        if (app != null) {
                            NeoCard(
                                style = NeoSurfaceStyle.RAISED,
                                cornerRadius = 14.dp,
                                contentPadding = PaddingValues(10.dp),
                                onClick = {
                                    openFolder = null
                                    viewModel.launchApp(app.packageName)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (app.icon != null) {
                                        Image(
                                            bitmap = app.icon,
                                            contentDescription = app.label,
                                            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
                                        )
                                        Spacer(Modifier.width(12.dp))
                                    }
                                    Text(app.label, style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { openFolder = null }) { Text("Close") } },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.removeHomeShortcut(activeFolder.id)
                    openFolder = null
                }) { Text("Remove Folder", color = tokens.error) }
            }
        )
    }
}

@Composable
private fun PinnedShortcutsSection(
    shortcuts: List<HomeShortcut>,
    appByPkg: Map<String, InstalledApp>,
    onLaunchApp: (String) -> Unit,
    onOpenFolder: (HomeShortcut) -> Unit,
    onPinNewApp: () -> Unit,
    onOpenDrawer: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    val fallbackApps = remember(appByPkg) { appByPkg.values.take(6) }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (shortcuts.isNotEmpty()) "Pinned Quick Apps" else "Quick Apps",
                style = MaterialTheme.typography.titleSmall,
                color = tokens.textSecondary
            )
            Row {
                TextButton(onClick = onPinNewApp) { Text("+ Pin", color = tokens.secondary) }
                TextButton(onClick = onOpenDrawer) { Text("All Apps", color = tokens.primary) }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (shortcuts.isNotEmpty()) {
                items(shortcuts, key = { it.id }) { sc ->
                    val app = appByPkg[sc.packageName]
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp)) {
                        NeoCard(
                            style = if (sc.itemType == "FOLDER") NeoSurfaceStyle.GLOW_ACCENT else NeoSurfaceStyle.RAISED,
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(10.dp),
                            onClick = {
                                if (sc.itemType == "FOLDER") onOpenFolder(sc) else onLaunchApp(sc.packageName)
                            },
                            modifier = Modifier.size(58.dp)
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                when {
                                    sc.itemType == "FOLDER" -> Icon(Icons.Rounded.Folder, sc.label, tint = tokens.primary, modifier = Modifier.size(28.dp))
                                    app?.icon != null -> Image(app.icon, sc.label, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
                                    else -> Icon(Icons.Rounded.Home, sc.label, tint = tokens.textPrimary)
                                }
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(sc.label, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                items(fallbackApps, key = { it.packageName }) { app ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp)) {
                        NeoCard(
                            style = NeoSurfaceStyle.RAISED,
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(10.dp),
                            onClick = { onLaunchApp(app.packageName) },
                            modifier = Modifier.size(58.dp)
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                if (app.icon != null) {
                                    Image(app.icon, app.label, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
                                } else {
                                    Icon(Icons.Rounded.Home, app.label, tint = tokens.primary)
                                }
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(app.label, style = MaterialTheme.typography.bodySmall, color = tokens.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun AiBriefingCard(
    state: BriefingState,
    onRefresh: () -> Unit,
    onOpenAi: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    NeoCard(style = NeoSurfaceStyle.GLOW_ACCENT, cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth().testTag("ai_briefing_card")) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, "NEO Daily Briefing", tint = tokens.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("NEO Daily Briefing", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                }
                IconButton(onClick = onRefresh, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Rounded.Refresh, "Refresh AI briefing", tint = tokens.primary, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            when (state) {
                BriefingState.Idle -> Text(
                    text = "Tap Generate for an instant Gemini Flash-Lite briefing of your day.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
                BriefingState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = tokens.primary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Generating fast briefing…", style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                }
                is BriefingState.Ready -> Text(state.text, style = MaterialTheme.typography.bodyMedium, color = tokens.textPrimary)
                is BriefingState.Error -> Text(state.message, style = MaterialTheme.typography.bodySmall, color = tokens.error)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NeoButton(
                    text = if (state is BriefingState.Ready) "Refresh" else "Generate Briefing",
                    icon = Icons.Rounded.AutoAwesome,
                    primary = true,
                    onClick = onRefresh,
                    modifier = Modifier.testTag("generate_briefing_btn")
                )
                NeoButton(
                    text = "Ask NEO",
                    icon = Icons.Rounded.SmartToy,
                    primary = false,
                    onClick = onOpenAi,
                    modifier = Modifier.testTag("open_neo_ai_btn")
                )
            }
        }
    }
}

@Composable
private fun WeatherDashboardCard(
    weather: WeatherSnapshot?,
    isCelsius: Boolean,
    isLoading: Boolean,
    errorText: String?,
    onOpenFullForecast: () -> Unit,
    onToggleUnit: () -> Unit,
    onEditCity: () -> Unit,
    onUseGps: () -> Unit,
    onOpenMaps: () -> Unit,
    onRefresh: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    fun formatTemp(c: Double): String {
        val v = if (isCelsius) c else (c * 9.0 / 5.0 + 32.0)
        return "${v.roundToInt()}°${if (isCelsius) "C" else "F"}"
    }

    NeoCard(
        style = NeoSurfaceStyle.RAISED,
        onClick = onOpenFullForecast,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_dashboard_card")
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onEditCity() }
                        .padding(vertical = 4.dp)
                        .testTag("weather_change_city_row")
                ) {
                    Icon(Icons.Rounded.LocationOn, "Change city", tint = tokens.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = weather?.cityName ?: "Select City",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.EditLocationAlt, "Edit city", tint = tokens.secondary, modifier = Modifier.size(15.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onOpenFullForecast,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("weather_open_forecast_btn")
                    ) {
                        Text("16-Day ▸", style = MaterialTheme.typography.labelMedium, color = tokens.primary)
                    }
                    IconButton(onClick = onUseGps, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.MyLocation, "Use live GPS location", tint = tokens.secondary, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Refresh, "Refresh weather", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (isLoading && weather == null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 12.dp)) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = tokens.primary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Fetching live weather…", style = MaterialTheme.typography.bodyMedium, color = tokens.textSecondary)
                }
            } else if (weather != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (weather.weatherCode <= 1) Icons.Rounded.WbSunny else Icons.Rounded.WbCloudy,
                            contentDescription = weather.conditionLabel,
                            tint = tokens.secondary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.clickable { onToggleUnit() }) {
                            Text(formatTemp(weather.temperatureC), style = MaterialTheme.typography.displayMedium, color = tokens.textPrimary)
                            Text("${weather.conditionLabel} • Tap for Hourly & Monthly", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Humidity ${weather.humidityPercent}%", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                        Text("Wind ${weather.windKmh.roundToInt()} km/h", style = MaterialTheme.typography.labelMedium, color = tokens.textSecondary)
                        Text(
                            text = "Map ↗",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenMaps)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }

                if (weather.forecast.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        weather.forecast.take(4).forEach { day ->
                            NeoCard(
                                style = NeoSurfaceStyle.INSET,
                                cornerRadius = 14.dp,
                                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(day.dayLabel, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                    Spacer(Modifier.height(2.dp))
                                    Text(formatTemp(day.maxTempC), style = MaterialTheme.typography.labelLarge, color = tokens.textPrimary)
                                    Text(formatTemp(day.minTempC), style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                                }
                            }
                        }
                    }
                }
            }

            if (!errorText.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(errorText, style = MaterialTheme.typography.labelSmall, color = tokens.warning)
            }
        }
    }
}

@Composable
private fun CountdownHighlightCard(
    event: CountdownEvent?,
    nowMillis: Long,
    onAddQuick: () -> Unit,
    onManage: () -> Unit
) {
    val tokens = LocalNeoTokens.current
    NeoCard(style = NeoSurfaceStyle.RAISED, onClick = onManage, modifier = Modifier.fillMaxWidth()) {
        if (event == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Event, "Countdowns", tint = tokens.primary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Countdowns", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        Text("Add a birthday, exam, or launch date", style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
                    }
                }
                IconButton(onClick = onAddQuick) {
                    Icon(Icons.Rounded.Add, "Quick add countdown", tint = tokens.primary)
                }
            }
        } else {
            val diff = event.targetEpochMillis - nowMillis
            val statusLabel = when {
                diff <= 0L -> "PAST"
                diff < 86_400_000L -> "TODAY"
                else -> "UPCOMING"
            }
            val absSec = kotlin.math.abs(diff) / 1000L
            val days = absSec / 86400L
            val hours = (absSec % 86400L) / 3600L
            val mins = (absSec % 3600L) / 60L
            val secs = absSec % 60L

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NeoStatusPill(label = statusLabel, color = if (diff > 0) tokens.primary else tokens.textSecondary)
                        Spacer(Modifier.width(8.dp))
                        Text(event.category, style = MaterialTheme.typography.labelSmall, color = tokens.textSecondary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(event.title, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${days}d ${hours}h", style = MaterialTheme.typography.headlineMedium, color = tokens.primary)
                        Text(
                            text = if (diff >= 0) String.format("%02dm %02ds left", mins, secs) else "elapsed",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary
                        )
                    }
                    IconButton(onClick = onAddQuick) {
                        Icon(Icons.Rounded.Add, "Add countdown", tint = tokens.secondary)
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun fetchLastCoarseLocation(
    context: android.content.Context,
    onResult: (Double, Double) -> Unit,
    onUnavailable: () -> Unit
) {
    runCatching {
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    onResult(loc.latitude, loc.longitude)
                } else {
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                        .addOnSuccessListener { fresh ->
                            if (fresh != null) onResult(fresh.latitude, fresh.longitude)
                            else onUnavailable()
                        }
                        .addOnFailureListener { onUnavailable() }
                }
            }
            .addOnFailureListener { onUnavailable() }
    }.onFailure { onUnavailable() }
}
