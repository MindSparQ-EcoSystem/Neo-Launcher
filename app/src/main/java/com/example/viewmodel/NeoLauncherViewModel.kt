package com.example.viewmodel

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ByokAiClient
import com.example.ai.ByokValidationReport
import com.example.ai.GeminiNeuralVoiceEngine
import com.example.ai.LocalToolCommand
import com.example.ai.NeoAiMode
import com.example.ai.NeoIntelligenceEngine
import com.example.ai.RemoteModelOption
import com.example.data.local.AiProviderKind
import com.example.data.local.ByokProviderConfig
import com.example.data.local.ClockDesignConfig
import com.example.data.local.HiddenAppEntity
import com.example.data.local.HomeLayoutConfig
import com.example.data.local.LocalPreferencesStore
import com.example.data.local.NeoLocalDao
import com.example.data.local.QuickNoteEntity
import com.example.data.local.SmartBridgeConfig
import com.example.data.local.SmartDeviceEntity
import com.example.data.local.VoiceRecordingEntity
import com.example.data.model.AiMemory
import com.example.data.model.AiMessage
import com.example.data.model.AutomationRule
import com.example.data.model.BatteryTelemetry
import com.example.data.model.CalendarAgendaItem
import com.example.data.model.CountdownCategory
import com.example.data.model.CountdownEvent
import com.example.data.model.Habit
import com.example.data.model.HomeShortcut
import com.example.data.model.InstalledApp
import com.example.data.model.PermissionStatusItem
import com.example.data.model.UserProfile
import com.example.data.model.WaterLog
import com.example.data.model.WeatherSnapshot
import com.example.data.remote.NeoFirestoreRepository
import com.example.data.remote.WeatherRepository
import com.example.launcher.LauncherEngine
import com.example.tools.AmbientMediaEngine
import com.example.tools.AmbientTrack
import com.example.tools.CompassReading
import com.example.tools.CompassSensorEngine
import com.example.tools.DeviceControlEngine
import com.example.tools.DeviceHealthEngine
import com.example.tools.MemoryStorageSnapshot
import com.example.tools.SecurityScanReport
import com.example.tools.SmartHomeBridgeClient
import com.example.tools.VoiceRecorderEngine
import com.example.ui.theme.NeoThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val VM_TAG = "NeoLauncherVM"

enum class NeoDestination {
    HOME,
    APPS,
    AI,
    PRODUCTIVITY,
    SETTINGS
}

enum class HubTab(val label: String) {
    HYDRATION("Hydration"),
    COUNTDOWNS("Countdowns"),
    HABITS_FOCUS("Focus & Habits"),
    NOTES("Notes"),
    VOICE_RECORDER("Voice Rec"),
    CALCULATOR("Calculator"),
    COMPASS("Compass"),
    CLEANER_GUARD("Cleaner & Guard"),
    SMART_HOME("Smart Home")
}

enum class TimerPhase {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED
}

data class TimerState(
    val totalSeconds: Int = 1500,
    val remainingSeconds: Int = 1500,
    val phase: TimerPhase = TimerPhase.IDLE
)

data class VoiceRecorderUiState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedSeconds: Int = 0,
    val amplitude: Float = 0f,
    val waveformHistory: List<Float> = emptyList(),
    val playingId: Long? = null,
    val playbackSpeed: Float = 1.0f
)

data class SecurityScanUiState(
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val totalCount: Int = 0,
    val currentAppLabel: String = "",
    val isCleaning: Boolean = false,
    val lastCleanSummary: String? = null,
    val report: SecurityScanReport? = null
)

sealed interface BriefingState {
    data object Idle : BriefingState
    data object Loading : BriefingState
    data class Ready(val text: String) : BriefingState
    data class Error(val message: String) : BriefingState
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val partialText: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

sealed interface ByokValidationState {
    data object Idle : ByokValidationState
    data object Validating : ByokValidationState
    data class Result(val report: ByokValidationReport) : ByokValidationState
}

sealed interface PendingDeviceAction {
    data class CapturePhoto(val autoShutter: Boolean) : PendingDeviceAction
    data class ConfirmCall(
        val displayName: String,
        val phoneNumber: String,
        val canDirectCall: Boolean
    ) : PendingDeviceAction
    data class RequestPermission(
        val permission: String,
        val title: String,
        val rationale: String,
        val retryPrompt: String
    ) : PendingDeviceAction
}

class NeoLauncherViewModel(
    private val currentUserId: String,
    private val userDisplayName: String,
    private val firestoreRepo: NeoFirestoreRepository,
    private val localDao: NeoLocalDao,
    private val localPrefs: LocalPreferencesStore,
    private val weatherRepo: WeatherRepository,
    private val launcherEngine: LauncherEngine,
    private val aiEngine: NeoIntelligenceEngine,
    private val compassEngine: CompassSensorEngine,
    private val voiceRecorder: VoiceRecorderEngine,
    private val smartBridgeClient: SmartHomeBridgeClient,
    private val byokAiClient: ByokAiClient,
    private val deviceControl: DeviceControlEngine,
    private val deviceHealth: DeviceHealthEngine,
    private val ambientMedia: AmbientMediaEngine,
    private val neuralVoice: GeminiNeuralVoiceEngine
) : ViewModel() {

    private val _selectedDestination = MutableStateFlow(NeoDestination.HOME)
    val selectedDestination: StateFlow<NeoDestination> = _selectedDestination.asStateFlow()

    private val _selectedHubTab = MutableStateFlow(HubTab.HYDRATION)
    val selectedHubTab: StateFlow<HubTab> = _selectedHubTab.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _liveVoiceOpen = MutableStateFlow(false)
    val liveVoiceOpen: StateFlow<Boolean> = _liveVoiceOpen.asStateFlow()

    private val _spotlightOpen = MutableStateFlow(false)
    val spotlightOpen: StateFlow<Boolean> = _spotlightOpen.asStateFlow()

    private val _lastExecutedVoiceAction = MutableStateFlow<String?>(null)
    val lastExecutedVoiceAction: StateFlow<String?> = _lastExecutedVoiceAction.asStateFlow()

    fun openLiveVoice() {
        _spotlightOpen.value = false
        _lastExecutedVoiceAction.value = null
        _liveVoiceOpen.value = true
    }

    fun closeLiveVoice() {
        _liveVoiceOpen.value = false
    }

    fun openSpotlight() {
        _spotlightOpen.value = true
    }

    fun closeSpotlight() {
        _spotlightOpen.value = false
    }

    // --- Cloud-Synced Streams ---

    val userProfile: StateFlow<UserProfile> = firestoreRepo.observeUserProfile(currentUserId)
        .map { it ?: UserProfile(userId = currentUserId, displayName = userDisplayName) }
        .catch { error ->
            handleStreamError("profile", error)
            emit(UserProfile(userId = currentUserId, displayName = userDisplayName))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserProfile(userId = currentUserId, displayName = userDisplayName))

    val countdowns: StateFlow<List<CountdownEvent>> = firestoreRepo.observeCountdowns(currentUserId)
        .catch { error -> handleStreamError("countdowns", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val waterLogs: StateFlow<List<WaterLog>> = firestoreRepo.observeWaterLogs(currentUserId)
        .catch { error -> handleStreamError("water_logs", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val habits: StateFlow<List<Habit>> = firestoreRepo.observeHabits(currentUserId)
        .catch { error -> handleStreamError("habits", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val aiMemories: StateFlow<List<AiMemory>> = firestoreRepo.observeAiMemories(currentUserId)
        .catch { error -> handleStreamError("ai_memories", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val aiMessages: StateFlow<List<AiMessage>> = firestoreRepo.observeAiMessages(currentUserId)
        .catch { error -> handleStreamError("ai_messages", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val homeShortcuts: StateFlow<List<HomeShortcut>> = firestoreRepo.observeHomeShortcuts(currentUserId)
        .catch { error -> handleStreamError("home_shortcuts", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val automations: StateFlow<List<AutomationRule>> = firestoreRepo.observeAutomations(currentUserId)
        .catch { error -> handleStreamError("automations", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- Local Room & DataStore Streams ---

    val clockDesign: StateFlow<ClockDesignConfig> = localPrefs.clockDesignConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ClockDesignConfig())

    val smartBridge: StateFlow<SmartBridgeConfig> = localPrefs.smartBridgeConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SmartBridgeConfig())

    val byokConfig: StateFlow<ByokProviderConfig> = localPrefs.byokConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ByokProviderConfig())

    val homeLayoutConfig: StateFlow<HomeLayoutConfig> = localPrefs.homeLayoutConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), HomeLayoutConfig())

    val ambientPlaying: StateFlow<Boolean> = ambientMedia.isPlaying
    val ambientTrackIndex: StateFlow<Int> = ambientMedia.trackIndex
    val miniPlayerVisible: StateFlow<Boolean> = ambientMedia.miniPlayerVisible

    private val _unicodeConverting = MutableStateFlow(false)
    val unicodeConverting: StateFlow<Boolean> = _unicodeConverting.asStateFlow()

    private val _pendingChatDraft = MutableStateFlow<String?>(null)
    val pendingChatDraft: StateFlow<String?> = _pendingChatDraft.asStateFlow()

    val quickNotes: StateFlow<List<QuickNoteEntity>> = localDao.observeNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val voiceRecordings: StateFlow<List<VoiceRecordingEntity>> = localDao.observeRecordings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val smartDevices: StateFlow<List<SmartDeviceEntity>> = localDao.observeSmartDevices()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val hiddenPackages: StateFlow<Set<String>> = localDao.observeHiddenPackages()
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    // --- Live Hardware Compass Stream ---

    val compassReading: StateFlow<CompassReading> = compassEngine.observeCompass()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(3000L), CompassReading())

    // --- Device, Launcher & Weather State ---

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _isDefaultLauncher = MutableStateFlow(false)
    val isDefaultLauncher: StateFlow<Boolean> = _isDefaultLauncher.asStateFlow()

    private val _permissions = MutableStateFlow<List<PermissionStatusItem>>(emptyList())
    val permissions: StateFlow<List<PermissionStatusItem>> = _permissions.asStateFlow()

    private val _weather = MutableStateFlow<WeatherSnapshot?>(null)
    val weather: StateFlow<WeatherSnapshot?> = _weather.asStateFlow()

    private val _weatherLoading = MutableStateFlow(false)
    val weatherLoading: StateFlow<Boolean> = _weatherLoading.asStateFlow()

    private val _weatherError = MutableStateFlow<String?>(null)
    val weatherError: StateFlow<String?> = _weatherError.asStateFlow()

    private val _calendarEvents = MutableStateFlow<List<CalendarAgendaItem>>(emptyList())
    val calendarEvents: StateFlow<List<CalendarAgendaItem>> = _calendarEvents.asStateFlow()

    private val _battery = MutableStateFlow(BatteryTelemetry(100, false, 30f))
    val battery: StateFlow<BatteryTelemetry> = _battery.asStateFlow()

    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    private val _musicPlaying = MutableStateFlow(false)
    val musicPlaying: StateFlow<Boolean> = _musicPlaying.asStateFlow()

    private val _mediaVolume = MutableStateFlow(0.5f)
    val mediaVolume: StateFlow<Float> = _mediaVolume.asStateFlow()

    // --- Productivity Timer, Recorder, Smart Home & AI State ---

    private val _timerState = MutableStateFlow(TimerState())
    val timerState: StateFlow<TimerState> = _timerState.asStateFlow()
    private var timerJob: Job? = null

    private val _recorderState = MutableStateFlow(VoiceRecorderUiState())
    val recorderState: StateFlow<VoiceRecorderUiState> = _recorderState.asStateFlow()
    private var recorderMeterJob: Job? = null

    private val _bridgeStatusMessage = MutableStateFlow<String?>(null)
    val bridgeStatusMessage: StateFlow<String?> = _bridgeStatusMessage.asStateFlow()

    private val _activeSceneLabel = MutableStateFlow<String?>(null)
    val activeSceneLabel: StateFlow<String?> = _activeSceneLabel.asStateFlow()

    // Default to FAST (Smart Fast) for instant everyday AI responses
    private val _aiMode = MutableStateFlow(NeoAiMode.FAST)
    val aiMode: StateFlow<NeoAiMode> = _aiMode.asStateFlow()

    private val _aiStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val aiStreamState: StateFlow<AiStreamState> = _aiStreamState.asStateFlow()

    private val _briefingState = MutableStateFlow<BriefingState>(BriefingState.Idle)
    val briefingState: StateFlow<BriefingState> = _briefingState.asStateFlow()

    // --- BYOK Multi-Provider & Permission-Gated Device Actions ---

    private val _remoteModels = MutableStateFlow<List<RemoteModelOption>>(emptyList())
    val remoteModels: StateFlow<List<RemoteModelOption>> = _remoteModels.asStateFlow()

    private val _byokLoadingModels = MutableStateFlow(false)
    val byokLoadingModels: StateFlow<Boolean> = _byokLoadingModels.asStateFlow()

    private val _byokValidationState = MutableStateFlow<ByokValidationState>(ByokValidationState.Idle)
    val byokValidationState: StateFlow<ByokValidationState> = _byokValidationState.asStateFlow()

    private val _pendingDeviceAction = MutableStateFlow<PendingDeviceAction?>(null)
    val pendingDeviceAction: StateFlow<PendingDeviceAction?> = _pendingDeviceAction.asStateFlow()

    // --- Device Health, RAM / Storage & Antivirus Security Scan ---

    private val _memoryStorage = MutableStateFlow(MemoryStorageSnapshot())
    val memoryStorage: StateFlow<MemoryStorageSnapshot> = _memoryStorage.asStateFlow()

    private val _securityScanState = MutableStateFlow(SecurityScanUiState())
    val securityScanState: StateFlow<SecurityScanUiState> = _securityScanState.asStateFlow()

    init {
        viewModelScope.launch {
            firestoreRepo.ensureUserProfile(currentUserId, userDisplayName)
        }
        viewModelScope.launch {
            localDao.observeCachedWeather().collect { cached ->
                if (cached != null && _weather.value == null) {
                    _weather.value = WeatherSnapshot(
                        cityName = cached.cityName,
                        temperatureC = cached.temperatureC,
                        feelsLikeC = cached.feelsLikeC,
                        humidityPercent = cached.humidityPercent,
                        windKmh = cached.windKmh,
                        weatherCode = cached.weatherCode,
                        conditionLabel = cached.conditionLabel,
                        sunrise = cached.sunrise,
                        sunset = cached.sunset,
                        updatedAtMillis = cached.updatedAtMillis,
                        isStale = true
                    )
                }
            }
        }
        viewModelScope.launch {
            userProfile.collect { profile ->
                localPrefs.saveTheme(
                    profile.resolvedThemeMode(),
                    profile.dayStartHour.toInt(),
                    profile.nightStartHour.toInt()
                )
            }
        }
        refreshDeviceState()
        refreshDeviceHealth()
        refreshInstalledApps()
        refreshWeather(userProfile.value.weatherCity.ifBlank { "Kathmandu" })
    }

    override fun onCleared() {
        super.onCleared()
        recorderMeterJob?.cancel()
        voiceRecorder.releaseAll()
        ambientMedia.release()
    }

    fun navigateTo(destination: NeoDestination) {
        _selectedDestination.value = destination
    }

    fun openHubTab(tab: HubTab) {
        _selectedHubTab.value = tab
        _selectedDestination.value = NeoDestination.PRODUCTIVITY
    }

    fun selectHubTab(tab: HubTab) {
        _selectedHubTab.value = tab
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun refreshDeviceState() {
        _isDefaultLauncher.value = launcherEngine.isDefaultHomeLauncher()
        _permissions.value = launcherEngine.inspectPermissions()
        _battery.value = launcherEngine.readBatteryTelemetry()
        _musicPlaying.value = launcherEngine.isMusicActive()
        _mediaVolume.value = launcherEngine.getMediaVolumeFraction()
        viewModelScope.launch {
            _calendarEvents.value = launcherEngine.readUpcomingCalendarEvents()
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = launcherEngine.discoverInstalledApps()
        }
    }

    fun searchApps(query: String, includeHidden: Boolean = false): List<InstalledApp> {
        val hidden = hiddenPackages.value
        val visible = if (includeHidden) _installedApps.value else _installedApps.value.filterNot { it.packageName in hidden }
        return launcherEngine.searchAppsRanked(visible, query)
    }

    fun launchApp(packageName: String) {
        launcherEngine.launchApp(packageName)
            .onFailure { showMessage("Unable to open app: ${it.localizedMessage ?: "Not installed"}") }
    }

    fun toggleHideApp(packageName: String) {
        viewModelScope.launch {
            if (packageName in hiddenPackages.value) {
                localDao.unhideApp(packageName)
                showMessage("App restored to App Drawer")
            } else {
                localDao.hideApp(HiddenAppEntity(packageName))
                showMessage("App hidden from App Drawer")
            }
        }
    }

    fun pinAppToHome(app: InstalledApp, inDock: Boolean) {
        viewModelScope.launch {
            val existing = homeShortcuts.value.any { it.packageName == app.packageName && it.inDock == inDock }
            if (existing) {
                showMessage("${app.label} is already pinned.")
                return@launch
            }
            val nextOrder = homeShortcuts.value.size.toLong()
            firestoreRepo.addHomeShortcut(
                userId = currentUserId,
                label = app.label,
                packageName = app.packageName,
                itemType = "APP",
                inDock = inDock,
                sortOrder = nextOrder
            ).onSuccess {
                showMessage(if (inDock) "Pinned ${app.label} to Dock" else "Pinned ${app.label} to Home")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to pin shortcut")
            }
        }
    }

    fun createAppFolder(folderName: String, packageNames: List<String>) {
        viewModelScope.launch {
            firestoreRepo.addHomeShortcut(
                userId = currentUserId,
                label = folderName,
                packageName = "",
                itemType = "FOLDER",
                folderApps = packageNames,
                inDock = false,
                sortOrder = homeShortcuts.value.size.toLong()
            ).onSuccess {
                showMessage("Folder \"$folderName\" synced to Home")
            }.onFailure {
                showMessage(it.localizedMessage ?: "Failed to create folder")
            }
        }
    }

    fun removeHomeShortcut(shortcutId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteHomeShortcut(currentUserId, shortcutId)
                .onFailure { showMessage(it.localizedMessage ?: "Failed to remove shortcut") }
        }
    }

    // --- Theme, Clock Studio & Dashboard Settings ---

    fun setThemeMode(mode: NeoThemeMode) {
        viewModelScope.launch {
            localPrefs.saveTheme(mode)
            firestoreRepo.updateProfileFields(currentUserId, mapOf("themeMode" to mode.name))
                .onFailure { showMessage("Saved locally; cloud sync pending.") }
        }
    }

    fun updateThemeSchedule(dayHour: Int, nightHour: Int) {
        viewModelScope.launch {
            localPrefs.saveTheme(userProfile.value.resolvedThemeMode(), dayHour, nightHour)
            firestoreRepo.updateProfileFields(
                currentUserId,
                mapOf(
                    "dayStartHour" to dayHour.coerceIn(0, 23).toLong(),
                    "nightStartHour" to nightHour.coerceIn(0, 23).toLong()
                )
            )
        }
    }

    fun updateClockSettings(clock24h: Boolean, showSeconds: Boolean, analogClock: Boolean) {
        viewModelScope.launch {
            firestoreRepo.updateProfileFields(
                currentUserId,
                mapOf(
                    "clock24h" to clock24h,
                    "showSeconds" to showSeconds,
                    "analogClock" to analogClock
                )
            )
        }
    }

    fun updateClockDesign(config: ClockDesignConfig) {
        viewModelScope.launch {
            localPrefs.saveClockDesign(config)
            val analogFlag = config.layout == com.example.data.local.ClockLayoutStyle.ANALOG_CLASSIC ||
                config.layout == com.example.data.local.ClockLayoutStyle.SPLIT_DUAL
            if (analogFlag != userProfile.value.analogClock) {
                firestoreRepo.updateProfileFields(currentUserId, mapOf("analogClock" to analogFlag))
            }
        }
    }

    fun toggleDashboardCard(cardKey: String) {
        viewModelScope.launch {
            val current = userProfile.value.enabledCards.toMutableList()
            if (cardKey in current) current.remove(cardKey) else current.add(cardKey)
            firestoreRepo.updateProfileFields(currentUserId, mapOf("enabledCards" to current))
        }
    }

    fun moveDashboardCard(cardKey: String, delta: Int) {
        viewModelScope.launch {
            val list = userProfile.value.enabledCards.toMutableList()
            val idx = list.indexOf(cardKey)
            val target = idx + delta
            if (idx >= 0 && target in list.indices) {
                list.removeAt(idx)
                list.add(target, cardKey)
                firestoreRepo.updateProfileFields(currentUserId, mapOf("enabledCards" to list))
            }
        }
    }

    fun updateWaterGoals(goalMl: Long, servingMl: Long) {
        viewModelScope.launch {
            firestoreRepo.updateProfileFields(
                currentUserId,
                mapOf(
                    "waterGoalMl" to goalMl.coerceIn(250L, 10000L),
                    "waterServingMl" to servingMl.coerceIn(50L, 2000L)
                )
            ).onSuccess { showMessage("Hydration goals synced") }
        }
    }

    fun updateGridColumns(cols: Int) {
        viewModelScope.launch {
            firestoreRepo.updateProfileFields(currentUserId, mapOf("gridColumns" to cols.coerceIn(3, 6).toLong()))
        }
    }

    fun toggleWeatherUnit() {
        viewModelScope.launch {
            val next = !userProfile.value.weatherCelsius
            firestoreRepo.updateProfileFields(currentUserId, mapOf("weatherCelsius" to next))
        }
    }

    // --- Weather ---

    fun refreshWeather(city: String) {
        viewModelScope.launch {
            _weatherLoading.value = true
            _weatherError.value = null
            val cleanCity = city.trim().ifBlank { "Kathmandu" }
            weatherRepo.fetchWeatherForCity(cleanCity)
                .onSuccess { snapshot ->
                    _weather.value = snapshot
                    firestoreRepo.updateProfileFields(currentUserId, mapOf("weatherCity" to cleanCity))
                }
                .onFailure { err ->
                    _weatherError.value = err.localizedMessage ?: "Weather offline — showing cached data"
                }
            _weatherLoading.value = false
        }
    }

    fun refreshWeatherByLocation(lat: Double, lon: Double, context: Context? = null) {
        viewModelScope.launch {
            _weatherLoading.value = true
            _weatherError.value = null
            val resolvedName = if (context != null) {
                weatherRepo.resolvePlaceName(context, lat, lon)
            } else {
                "Local Weather"
            }
            weatherRepo.fetchWeatherForCoordinates(lat, lon, resolvedName)
                .onSuccess { snapshot ->
                    _weather.value = snapshot
                    if (resolvedName != "Local Weather" && resolvedName.isNotBlank()) {
                        firestoreRepo.updateProfileFields(currentUserId, mapOf("weatherCity" to resolvedName))
                    }
                    showMessage("GPS Weather updated: $resolvedName")
                }
                .onFailure { _weatherError.value = it.localizedMessage ?: "Location weather unavailable" }
            _weatherLoading.value = false
        }
    }

    fun openWeatherInMaps() {
        val snap = _weather.value
        val query = if (snap != null && (snap.latitude != 0.0 || snap.longitude != 0.0)) {
            "${snap.latitude},${snap.longitude} (${snap.cityName})"
        } else {
            snap?.cityName ?: userProfile.value.weatherCity.ifBlank { "Kathmandu" }
        }
        deviceControl.navigateMaps(query)
            .onFailure { showMessage("Unable to open Google Maps.") }
    }

    fun updateHomeLayoutConfig(config: HomeLayoutConfig) {
        viewModelScope.launch {
            localPrefs.saveHomeLayoutConfig(config)
        }
    }

    // --- Device Health, CCleaner Cache & Security Scanner ---

    fun refreshDeviceHealth() {
        viewModelScope.launch {
            _memoryStorage.value = deviceHealth.inspectMemoryAndStorage()
        }
    }

    fun cleanDeviceCaches() {
        if (_securityScanState.value.isCleaning) return
        viewModelScope.launch {
            _securityScanState.value = _securityScanState.value.copy(isCleaning = true)
            val res = deviceHealth.cleanCachesAndOptimizeMemory()
            val updated = deviceHealth.inspectMemoryAndStorage()
            _memoryStorage.value = updated
            val freedLabel = DeviceHealthEngine.formatBytes(res.freedBytes)
            val summary = "Cleaned ${res.filesRemoved} temp file(s) ($freedLabel freed) & trimmed memory."
            _securityScanState.value = _securityScanState.value.copy(
                isCleaning = false,
                lastCleanSummary = summary
            )
            showMessage(summary)
        }
    }

    fun runFullSecurityScan() {
        if (_securityScanState.value.isScanning) return
        viewModelScope.launch {
            _securityScanState.value = _securityScanState.value.copy(
                isScanning = true,
                scannedCount = 0,
                totalCount = installedApps.value.size.coerceAtLeast(1),
                currentAppLabel = "Initializing scanner..."
            )
            val report = deviceHealth.runFullSecurityScan { scanned, total, label ->
                _securityScanState.value = _securityScanState.value.copy(
                    scannedCount = scanned,
                    totalCount = total,
                    currentAppLabel = label
                )
            }
            _memoryStorage.value = deviceHealth.inspectMemoryAndStorage()
            _securityScanState.value = _securityScanState.value.copy(
                isScanning = false,
                report = report,
                currentAppLabel = ""
            )
            showMessage("Security scan complete: ${report.totalScanned} apps checked (Score ${report.securityScore}/100)")
        }
    }

    fun openUninstallApp(packageName: String) {
        deviceHealth.openUninstallPrompt(packageName)
            .onFailure { showMessage("Unable to open Android uninstall dialog.") }
    }

    fun openAppInfoSettings(packageName: String) {
        deviceHealth.openAppDetails(packageName)
            .onFailure { showMessage("Unable to open App Info.") }
    }

    fun openUsageAccessSettings() {
        deviceHealth.openUsageAccessSettings()
            .onFailure { showMessage("Unable to open Android Usage Access Settings.") }
    }

    fun openSystemStorageSettings() {
        deviceHealth.openSystemStorageSettings()
            .onFailure { showMessage("Unable to open Android Storage & Cache Settings.") }
    }

    fun playAmbientTrack(index: Int) {
        ambientMedia.playTrack(index)
        _musicPlaying.value = ambientMedia.isPlaying.value
        showMessage("Playing: ${ambientMedia.currentTrack.title}")
    }

    fun dismissMiniPlayer() {
        ambientMedia.stopAndDismissMini()
        _musicPlaying.value = false
    }

    fun searchAmbientTracks(query: String): List<AmbientTrack> = ambientMedia.searchTracks(query)

    fun consumeChatDraft(): String? {
        val value = _pendingChatDraft.value
        _pendingChatDraft.value = null
        return value
    }

    fun sendLiveTextToChat(text: String, sendImmediately: Boolean = false) {
        val clean = text.trim()
        if (clean.isBlank()) return
        _liveVoiceOpen.value = false
        _selectedDestination.value = NeoDestination.AI
        if (sendImmediately) {
            sendAiPrompt(clean)
        } else {
            _pendingChatDraft.value = clean
            showMessage("Sent to NEO AI Chat")
        }
    }

    fun convertTextToNepaliUnicode(raw: String, onResult: (String) -> Unit) {
        val clean = raw.trim()
        if (clean.isBlank()) {
            showMessage("Type Roman Nepali or English first, then tap अ")
            return
        }
        if (_unicodeConverting.value) return
        viewModelScope.launch {
            _unicodeConverting.value = true
            try {
                val converted = aiEngine.convertToNepaliUnicode(clean)
                if (converted.isNotBlank()) {
                    onResult(converted)
                    showMessage("नेपाली युनिकोडमा रूपान्तरण भयो")
                } else {
                    showMessage("Unable to convert right now — try again.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(VM_TAG, "Nepali Unicode conversion failed", e)
                showMessage("Unicode conversion failed: ${e.localizedMessage ?: "Network error"}")
            } finally {
                _unicodeConverting.value = false
            }
        }
    }

    // --- Quick Tools, Hardware & Media ---

    fun toggleTorch() {
        val next = !_torchEnabled.value
        launcherEngine.toggleTorch(next)
            .onSuccess {
                _torchEnabled.value = it
                showMessage(if (it) "Flashlight ON" else "Flashlight OFF")
            }
            .onFailure {
                _torchEnabled.value = false
                showMessage(it.localizedMessage ?: "Flashlight unavailable on this device")
            }
    }

    fun triggerMediaKey(keyCode: Int) {
        val externalActive = launcherEngine.isMusicActive()
        if (externalActive && !ambientMedia.isPlaying.value) {
            launcherEngine.dispatchMediaKey(keyCode)
            viewModelScope.launch {
                delay(220)
                _musicPlaying.value = launcherEngine.isMusicActive()
            }
            return
        }
        // Drive built-in NEO Ambient AudioTrack player directly so Play/Pause/Prev/Next ALWAYS work!
        when (keyCode) {
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                val nowPlaying = ambientMedia.togglePlayPause()
                _musicPlaying.value = nowPlaying
                showMessage(if (nowPlaying) "Playing: ${ambientMedia.currentTrack.title}" else "Paused NEO Audio")
            }
            android.view.KeyEvent.KEYCODE_MEDIA_NEXT -> {
                ambientMedia.nextTrack()
                _musicPlaying.value = ambientMedia.isPlaying.value
                showMessage("Track: ${ambientMedia.currentTrack.title}")
            }
            android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                ambientMedia.previousTrack()
                _musicPlaying.value = ambientMedia.isPlaying.value
                showMessage("Track: ${ambientMedia.currentTrack.title}")
            }
            else -> {
                launcherEngine.dispatchMediaKey(keyCode)
            }
        }
    }

    fun setMediaVolume(fraction: Float) {
        _mediaVolume.value = fraction
        launcherEngine.setMediaVolumeFraction(fraction)
    }

    // --- Voice Recorder (Advanced Internal Studio) ---

    fun startVoiceRecording() {
        voiceRecorder.startRecording()
            .onSuccess {
                val prevSpeed = _recorderState.value.playbackSpeed
                _recorderState.value = VoiceRecorderUiState(
                    isRecording = true,
                    isPaused = false,
                    elapsedSeconds = 0,
                    amplitude = 0.08f,
                    waveformHistory = listOf(0.08f),
                    playingId = null,
                    playbackSpeed = prevSpeed
                )
                recorderMeterJob?.cancel()
                recorderMeterJob = viewModelScope.launch {
                    var elapsedMs = 0L
                    while (true) {
                        delay(150L)
                        val cur = _recorderState.value
                        if (!cur.isPaused) {
                            elapsedMs += 150L
                            val amp = voiceRecorder.currentAmplitudeFraction().coerceAtLeast(0.05f)
                            val updatedWave = (cur.waveformHistory + amp).takeLast(44)
                            _recorderState.value = cur.copy(
                                elapsedSeconds = (elapsedMs / 1000L).toInt(),
                                amplitude = amp,
                                waveformHistory = updatedWave
                            )
                        }
                    }
                }
            }
            .onFailure {
                showMessage("Recording failed: ${it.localizedMessage ?: "Check microphone permission"}")
            }
    }

    fun togglePauseVoiceRecording() {
        val cur = _recorderState.value
        if (!cur.isRecording) return
        if (cur.isPaused) {
            if (voiceRecorder.resumeRecording()) {
                _recorderState.value = cur.copy(isPaused = false)
            }
        } else {
            if (voiceRecorder.pauseRecording()) {
                _recorderState.value = cur.copy(isPaused = true, amplitude = 0f)
            }
        }
    }

    fun cycleRecorderPlaybackSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
        val cur = _recorderState.value.playbackSpeed
        val next = speeds[(speeds.indexOfFirst { it == cur } + 1) % speeds.size]
        _recorderState.value = _recorderState.value.copy(playbackSpeed = next)
        showMessage("Playback speed: ${next}x")
    }

    fun stopVoiceRecording(customTitle: String = "") {
        recorderMeterJob?.cancel()
        val prevSpeed = _recorderState.value.playbackSpeed
        voiceRecorder.stopRecording()
            .onSuccess { (file, durationMs) ->
                val defaultLabel = customTitle.trim().ifBlank {
                    "Voice Memo " + SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
                }
                viewModelScope.launch {
                    localDao.insertRecording(
                        VoiceRecordingEntity(
                            title = defaultLabel,
                            filePath = file.absolutePath,
                            durationMs = durationMs
                        )
                    )
                    showMessage("Saved \"$defaultLabel\"")
                }
            }
            .onFailure {
                showMessage("Could not save recording")
            }
        _recorderState.value = VoiceRecorderUiState(playbackSpeed = prevSpeed)
    }

    fun togglePlayRecording(rec: VoiceRecordingEntity) {
        if (_recorderState.value.playingId == rec.id) {
            voiceRecorder.stopPlayback()
            _recorderState.value = _recorderState.value.copy(playingId = null)
            return
        }
        ambientMedia.stop()
        voiceRecorder.playRecording(rec.filePath, speed = _recorderState.value.playbackSpeed) {
            _recorderState.value = _recorderState.value.copy(playingId = null)
        }.onSuccess {
            _recorderState.value = _recorderState.value.copy(playingId = rec.id)
        }.onFailure {
            showMessage("Playback error: ${it.localizedMessage ?: "File missing"}")
        }
    }

    fun deleteVoiceRecording(rec: VoiceRecordingEntity) {
        if (_recorderState.value.playingId == rec.id) {
            voiceRecorder.stopPlayback()
            _recorderState.value = _recorderState.value.copy(playingId = null)
        }
        voiceRecorder.deleteFile(rec.filePath)
        viewModelScope.launch {
            localDao.deleteRecording(rec.id)
            showMessage("Recording deleted")
        }
    }

    // --- Smart Home Phase 2 Hub ---

    fun saveSmartBridgeConfig(name: String, url: String, token: String) {
        viewModelScope.launch {
            val cfg = SmartBridgeConfig(name, url, token)
            localPrefs.saveSmartBridge(cfg)
            showMessage("Smart Bridge settings saved")
        }
    }

    fun testSmartBridgeConnection() {
        viewModelScope.launch {
            _bridgeStatusMessage.value = "Testing connection..."
            smartBridgeClient.testBridgeConnection(smartBridge.value)
                .onSuccess { _bridgeStatusMessage.value = it }
                .onFailure { _bridgeStatusMessage.value = it.localizedMessage ?: "Bridge unreachable" }
        }
    }

    fun addSmartDevice(
        name: String,
        room: String,
        type: String,
        haEntityId: String,
        webhookOn: String,
        webhookOff: String
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val defaultLevel = if (type == "AC") 22 else 80
            localDao.upsertSmartDevice(
                SmartDeviceEntity(
                    name = name.trim(),
                    room = room.trim().ifBlank { "Living Room" },
                    deviceType = type,
                    isOn = false,
                    levelValue = defaultLevel,
                    haEntityId = haEntityId.trim(),
                    webhookOnUrl = webhookOn.trim(),
                    webhookOffUrl = webhookOff.trim(),
                    lastSyncedStatus = if (webhookOn.isNotBlank() || haEntityId.isNotBlank()) "Bridge Ready" else "Local Profile"
                )
            )
            showMessage("Added \"$name\" to Smart Home Hub")
        }
    }

    fun toggleSmartDevice(device: SmartDeviceEntity) {
        viewModelScope.launch {
            val nextOn = !device.isOn
            val result = smartBridgeClient.dispatchDeviceCommand(device, nextOn, device.levelValue, smartBridge.value)
            val statusText = result.getOrElse { "Error: ${it.localizedMessage ?: "Offline"}" }
            localDao.upsertSmartDevice(device.copy(isOn = nextOn, lastSyncedStatus = statusText))
            if (result.isFailure) showMessage(statusText)
        }
    }

    fun updateSmartDeviceLevel(device: SmartDeviceEntity, newLevel: Int) {
        viewModelScope.launch {
            val clamped = if (device.deviceType == "AC") newLevel.coerceIn(16, 30) else newLevel.coerceIn(5, 100)
            val result = smartBridgeClient.dispatchDeviceCommand(device, true, clamped, smartBridge.value)
            val statusText = result.getOrElse { "Error: ${it.localizedMessage ?: "Offline"}" }
            localDao.upsertSmartDevice(device.copy(isOn = true, levelValue = clamped, lastSyncedStatus = statusText))
        }
    }

    fun deleteSmartDevice(id: Long) {
        viewModelScope.launch { localDao.deleteSmartDevice(id) }
    }

    fun runSmartScene(sceneKey: String) {
        viewModelScope.launch {
            val devices = smartDevices.value
            val bridge = smartBridge.value
            when (sceneKey) {
                "MORNING" -> {
                    setThemeMode(NeoThemeMode.SOFT_LIGHT)
                    setMediaVolume(0.55f)
                    devices.forEach { d ->
                        val on = d.deviceType in listOf("LIGHT", "PLUG")
                        val status = smartBridgeClient.dispatchDeviceCommand(d, on, 85, bridge).getOrDefault("Scene Applied")
                        localDao.upsertSmartDevice(d.copy(isOn = on, levelValue = if (d.deviceType == "LIGHT") 85 else d.levelValue, lastSyncedStatus = status))
                    }
                    _activeSceneLabel.value = "Morning Wakeup"
                    showMessage("Morning Wakeup scene active (Soft Light theme + routine)")
                }
                "FOCUS" -> {
                    setThemeMode(NeoThemeMode.OBSIDIAN_DARK)
                    setMediaVolume(0.25f)
                    setTimerDuration(25)
                    startOrPauseTimer()
                    devices.forEach { d ->
                        val on = d.deviceType == "LIGHT" || d.deviceType == "AC"
                        val lvl = if (d.deviceType == "AC") 22 else 70
                        val status = smartBridgeClient.dispatchDeviceCommand(d, on, lvl, bridge).getOrDefault("Scene Applied")
                        localDao.upsertSmartDevice(d.copy(isOn = on, levelValue = lvl, lastSyncedStatus = status))
                    }
                    _activeSceneLabel.value = "Deep Focus"
                    showMessage("Deep Focus scene active (Obsidian + 25m timer started)")
                }
                "CINEMA" -> {
                    setThemeMode(NeoThemeMode.OBSIDIAN_DARK)
                    setMediaVolume(0.75f)
                    devices.forEach { d ->
                        val on = d.deviceType == "LIGHT"
                        val lvl = if (d.deviceType == "LIGHT") 18 else d.levelValue
                        val status = smartBridgeClient.dispatchDeviceCommand(d, on, lvl, bridge).getOrDefault("Scene Applied")
                        localDao.upsertSmartDevice(d.copy(isOn = on, levelValue = lvl, lastSyncedStatus = status))
                    }
                    _activeSceneLabel.value = "Cinema Night"
                    showMessage("Cinema Night scene active (Dimmed lights + Obsidian)")
                }
                "AWAY" -> {
                    if (_torchEnabled.value) toggleTorch()
                    devices.forEach { d ->
                        val on = d.deviceType == "LOCK"
                        val status = smartBridgeClient.dispatchDeviceCommand(d, on, d.levelValue, bridge).getOrDefault("Scene Applied")
                        localDao.upsertSmartDevice(d.copy(isOn = on, lastSyncedStatus = status))
                    }
                    _activeSceneLabel.value = "Away Guard"
                    showMessage("Away Guard scene active (All non-security devices OFF)")
                }
            }
        }
    }

    // --- Water, Countdowns, Habits, Notes, Timer ---

    fun addWaterGlass(customMl: Long? = null) {
        val profile = userProfile.value
        val ml = customMl ?: profile.waterServingMl
        viewModelScope.launch {
            firestoreRepo.logWaterIntake(
                userId = currentUserId,
                deltaMl = ml,
                deltaGlasses = if (ml >= 0) 1L else -1L,
                goalMl = profile.waterGoalMl
            ).onSuccess {
                showMessage(if (ml >= 0) "+${ml}ml logged" else "${ml}ml adjusted")
            }.onFailure { showMessage(it.localizedMessage ?: "Failed to sync water log") }
        }
    }

    fun addCountdown(title: String, category: CountdownCategory, targetMillis: Long, allDay: Boolean, repeatYearly: Boolean) {
        viewModelScope.launch {
            firestoreRepo.addCountdown(currentUserId, title, category, targetMillis, allDay, repeatYearly)
                .onSuccess { showMessage("Countdown \"$title\" added") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to add countdown") }
        }
    }

    fun deleteCountdown(id: String) {
        viewModelScope.launch { firestoreRepo.deleteCountdown(currentUserId, id) }
    }

    fun addHabit(title: String, iconName: String) {
        viewModelScope.launch {
            firestoreRepo.addHabit(currentUserId, title, iconName)
                .onSuccess { showMessage("Habit added") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to add habit") }
        }
    }

    fun toggleHabitToday(habit: Habit) {
        viewModelScope.launch { firestoreRepo.toggleHabitToday(currentUserId, habit) }
    }

    fun deleteHabit(id: String) {
        viewModelScope.launch { firestoreRepo.deleteHabit(currentUserId, id) }
    }

    fun saveQuickNote(title: String, body: String, existingId: Long = 0L, pinned: Boolean = false) {
        if (title.isBlank() && body.isBlank()) return
        viewModelScope.launch {
            localDao.upsertNote(
                QuickNoteEntity(
                    id = existingId,
                    title = title.trim().ifBlank { "Quick Note" },
                    body = body.trim(),
                    pinned = pinned,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            showMessage(if (existingId == 0L) "Note saved" else "Note updated")
        }
    }

    fun togglePinNote(note: QuickNoteEntity) {
        viewModelScope.launch {
            localDao.upsertNote(note.copy(pinned = !note.pinned, updatedAtMillis = System.currentTimeMillis()))
        }
    }

    fun deleteQuickNote(id: Long) {
        viewModelScope.launch { localDao.deleteNote(id) }
    }

    fun setTimerDuration(minutes: Int) {
        timerJob?.cancel()
        val sec = minutes.coerceIn(1, 180) * 60
        _timerState.value = TimerState(totalSeconds = sec, remainingSeconds = sec, phase = TimerPhase.IDLE)
    }

    fun startOrPauseTimer() {
        val cur = _timerState.value
        if (cur.phase == TimerPhase.RUNNING) {
            timerJob?.cancel()
            _timerState.value = cur.copy(phase = TimerPhase.PAUSED)
            return
        }
        val startRemaining = if (cur.remainingSeconds <= 0) cur.totalSeconds else cur.remainingSeconds
        _timerState.value = cur.copy(remainingSeconds = startRemaining, phase = TimerPhase.RUNNING)
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var left = startRemaining
            while (left > 0) {
                delay(1000L)
                left--
                _timerState.value = _timerState.value.copy(remainingSeconds = left)
            }
            _timerState.value = _timerState.value.copy(phase = TimerPhase.COMPLETED)
            showMessage("NEO Focus Timer completed!")
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        val total = _timerState.value.totalSeconds
        _timerState.value = TimerState(totalSeconds = total, remainingSeconds = total, phase = TimerPhase.IDLE)
    }

    // --- Automations & AI Memories ---

    fun addAutomation(name: String, triggerType: String, triggerValue: String, actionType: String, actionValue: String) {
        viewModelScope.launch {
            firestoreRepo.addAutomationRule(currentUserId, name, triggerType, triggerValue, actionType, actionValue)
                .onSuccess { showMessage("Automation \"$name\" created") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to add automation") }
        }
    }

    fun toggleAutomation(rule: AutomationRule) {
        viewModelScope.launch {
            firestoreRepo.toggleAutomationRule(currentUserId, rule.id, !rule.enabled)
        }
    }

    fun deleteAutomation(ruleId: String) {
        viewModelScope.launch { firestoreRepo.deleteAutomationRule(currentUserId, ruleId) }
    }

    fun runAutomationRuleNow(rule: AutomationRule) {
        when (rule.actionType) {
            "SET_THEME" -> {
                val mode = NeoThemeMode.entries.firstOrNull { it.name == rule.actionValue } ?: NeoThemeMode.OBSIDIAN_DARK
                setThemeMode(mode)
                showMessage("Rule \"${rule.name}\" ran: Theme → ${mode.name.replace('_', ' ')}")
            }
            "RUN_SCENE" -> {
                runSmartScene(rule.actionValue)
            }
            "START_TIMER" -> {
                val mins = rule.actionValue.toIntOrNull() ?: 25
                setTimerDuration(mins)
                startOrPauseTimer()
                showMessage("Rule \"${rule.name}\" ran: ${mins}m Focus Timer started")
            }
            "CLEAN_CACHE" -> {
                cleanDeviceCaches()
            }
            "LOG_WATER" -> {
                addWaterGlass(rule.actionValue.toLongOrNull() ?: 250L)
            }
            "DAILY_BRIEFING" -> {
                generateDailyBriefing()
                showMessage("Rule \"${rule.name}\" ran: Generating AI Briefing")
            }
            else -> {
                showMessage("Executed rule \"${rule.name}\"")
            }
        }
    }

    fun addAiMemory(key: String, value: String) {
        viewModelScope.launch {
            firestoreRepo.addAiMemory(currentUserId, key, value, "MANUAL")
                .onSuccess { showMessage("Preference saved to NEO Memory") }
        }
    }

    fun deleteAiMemory(memoryId: String) {
        viewModelScope.launch { firestoreRepo.deleteAiMemory(currentUserId, memoryId) }
    }

    fun clearAiConversation() {
        viewModelScope.launch {
            firestoreRepo.clearAiMessages(currentUserId)
                .onSuccess { showMessage("Chat history cleared (Memories preserved)") }
        }
    }

    fun setAiMode(mode: NeoAiMode) {
        _aiMode.value = mode
    }

    // --- BYOK Provider Studio & Open Validation ---

    fun saveByokConfig(config: ByokProviderConfig) {
        viewModelScope.launch {
            localPrefs.saveByokConfig(config)
            showMessage("AI Provider set to ${config.activeProvider.label} (${config.currentModelId()})")
        }
    }

    fun refreshByokModels(configOverride: ByokProviderConfig? = null) {
        val cfg = configOverride ?: byokConfig.value
        viewModelScope.launch {
            _byokLoadingModels.value = true
            byokAiClient.fetchLiveModels(
                provider = cfg.activeProvider,
                apiKey = cfg.currentApiKey(),
                customBaseUrl = cfg.openCodeBaseUrl,
                freeOnly = cfg.openRouterFreeOnly
            ).onSuccess { list ->
                _remoteModels.value = list
                showMessage("Loaded ${list.size} live models from ${cfg.activeProvider.label}")
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Failed to load models")
            }
            _byokLoadingModels.value = false
        }
    }

    fun validateByokProvider(config: ByokProviderConfig) {
        viewModelScope.launch {
            _byokValidationState.value = ByokValidationState.Validating
            val report = byokAiClient.validateProviderAndModel(config)
            if (report.models.isNotEmpty()) {
                _remoteModels.value = report.models
            }
            _byokValidationState.value = ByokValidationState.Result(report)
        }
    }

    fun clearByokValidation() {
        _byokValidationState.value = ByokValidationState.Idle
    }

    // --- Permission-Gated Device Control Actions ---

    fun dismissPendingDeviceAction() {
        _pendingDeviceAction.value = null
    }

    fun onCameraPhotoCaptured(jpegBytes: ByteArray, @Suppress("UNUSED_PARAMETER") bitmap: Bitmap?) {
        _pendingDeviceAction.value = null
        viewModelScope.launch {
            deviceControl.saveJpegToPhotos(jpegBytes)
                .onSuccess { path ->
                    showMessage("Photo clicked & saved ($path)")
                    firestoreRepo.appendAiMessage(
                        userId = currentUserId,
                        role = "TOOL",
                        content = "Photo clicked and saved: $path",
                        modelTag = "NEO Voice Camera"
                    )
                }
                .onFailure { err ->
                    showMessage("Captured photo but save failed: ${err.localizedMessage ?: "Error"}")
                }
        }
    }

    fun confirmPlaceCall(phoneNumber: String, preferDirectCall: Boolean) {
        _pendingDeviceAction.value = null
        deviceControl.dialOrCallNumber(phoneNumber, preferDirectCall)
            .onSuccess { msg ->
                showMessage(msg)
                viewModelScope.launch {
                    firestoreRepo.appendAiMessage(
                        userId = currentUserId,
                        role = "TOOL",
                        content = msg,
                        modelTag = "NEO Phone Control"
                    )
                }
            }
            .onFailure { err ->
                showMessage(err.localizedMessage ?: "Unable to launch phone dialer")
            }
    }

    // --- NEO Intelligence Engine (Fast Non-Blocking Streaming + BYOK + Local Tool Execution) ---

    fun generateDailyBriefing() {
        viewModelScope.launch {
            _briefingState.value = BriefingState.Loading
            try {
                val reply = aiEngine.generateQuickBriefing(buildLiveContextSummary())
                if (reply.isNotBlank()) {
                    _briefingState.value = BriefingState.Ready(reply)
                } else {
                    _briefingState.value = BriefingState.Error("Empty briefing response.")
                }
            } catch (e: TimeoutCancellationException) {
                _briefingState.value = BriefingState.Error("Briefing timed out. Tap to retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Briefing generation failed", e)
                _briefingState.value = BriefingState.Error(e.localizedMessage ?: "Unable to generate briefing.")
            }
        }
    }

    fun sendAiPrompt(prompt: String, attachedImage: Bitmap? = null, onSpeakReply: ((String) -> Unit)? = null) {
        val clean = prompt.trim()
        if (clean.isBlank() && attachedImage == null) return

        val effectivePrompt = clean.ifBlank { "Analyze this image and describe key details." }
        val priorHistory = aiMessages.value

        // Non-blocking background persistence of the user message so streaming starts IMMEDIATELY!
        viewModelScope.launch {
            firestoreRepo.appendAiMessage(currentUserId, "USER", effectivePrompt)
        }

        viewModelScope.launch {
            _aiStreamState.value = AiStreamState.Loading

            val toolSummary = if (attachedImage == null) executeLocalToolIfMatched(effectivePrompt) else ""
            if (toolSummary.isNotBlank()) {
                launch {
                    firestoreRepo.appendAiMessage(
                        userId = currentUserId,
                        role = "TOOL",
                        content = toolSummary,
                        modelTag = "NEO Local Tool",
                        toolSummary = toolSummary
                    )
                }
            }

            try {
                val promptForModel = if (toolSummary.isNotBlank()) {
                    "$effectivePrompt\n[Action completed: $toolSummary]"
                } else effectivePrompt

                val activeByok = byokConfig.value
                val (reply, usedModel) = if (activeByok.activeProvider != AiProviderKind.NEO_CLOUD) {
                    byokAiClient.streamByokChat(
                        config = activeByok,
                        userPrompt = promptForModel,
                        history = priorHistory,
                        memories = aiMemories.value,
                        contextSummary = buildLiveContextSummary(),
                        attachedImage = attachedImage,
                        onPartialText = { partial ->
                            _aiStreamState.value = AiStreamState.Streaming(partial)
                        }
                    )
                } else {
                    aiEngine.streamChatReply(
                        userPrompt = promptForModel,
                        history = priorHistory,
                        memories = aiMemories.value,
                        contextSummary = buildLiveContextSummary(),
                        mode = _aiMode.value,
                        attachedImage = attachedImage,
                        onPartialText = { partial ->
                            _aiStreamState.value = AiStreamState.Streaming(partial)
                        }
                    )
                }

                if (reply.isNotBlank()) {
                    firestoreRepo.appendAiMessage(
                        userId = currentUserId,
                        role = "MODEL",
                        content = reply,
                        modelTag = usedModel,
                        toolSummary = toolSummary
                    )
                    _aiStreamState.value = AiStreamState.Idle
                    onSpeakReply?.invoke(reply)
                } else {
                    _aiStreamState.value = AiStreamState.Error("Model returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "AI chat timed out", e)
                _aiStreamState.value = AiStreamState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "AI chat failed", e)
                _aiStreamState.value = AiStreamState.Error(e.localizedMessage ?: "AI request failed.")
            }
        }
    }

    /**
     * Universal Hands-Free Voice OS entry point (used by global Gemini Live Voice Overlay).
     * Tier 1: Instant 0ms local command match -> executes immediately with warm localized spoken reply.
     * Tier 2: Gemini Flash-Lite Structured-JSON Router -> understands natural Nepali/Hindi/English/any language,
     * executes any of the 28 Android/Launcher/Settings/Communication/Media/Cleaner actions, and speaks back warmly.
     */
    fun processVoiceOsPrompt(
        spoken: String,
        languageHint: String = "Auto (Any Language)",
        onSpeakReply: (String) -> Unit
    ) {
        val clean = spoken.trim()
        if (clean.isBlank()) return

        viewModelScope.launch {
            firestoreRepo.appendAiMessage(currentUserId, "USER", clean)
        }

        viewModelScope.launch {
            _aiStreamState.value = AiStreamState.Loading
            _lastExecutedVoiceAction.value = null

            // Tier 1: Instant local command execution
            val tier1Cmd = aiEngine.detectLocalToolCommand(clean)
            if (tier1Cmd != null) {
                val summary = executeLocalCommand(tier1Cmd, clean)
                val warmSpoken = buildWarmActionReply(tier1Cmd, summary, clean, languageHint)
                _lastExecutedVoiceAction.value = summary
                launch {
                    firestoreRepo.appendAiMessage(
                        userId = currentUserId,
                        role = "TOOL",
                        content = summary,
                        modelTag = "NEO Voice OS",
                        toolSummary = summary
                    )
                }
                launch {
                    firestoreRepo.appendAiMessage(
                        userId = currentUserId,
                        role = "MODEL",
                        content = warmSpoken,
                        modelTag = "Gemini Live Voice OS",
                        toolSummary = summary
                    )
                }
                _aiStreamState.value = AiStreamState.Idle
                onSpeakReply(warmSpoken)
                return@launch
            }

            // Tier 2: Universal Gemini AI Voice Command Router (when built-in NEO Cloud is active)
            val activeByok = byokConfig.value
            if (activeByok.activeProvider == AiProviderKind.NEO_CLOUD) {
                try {
                    val resolution = aiEngine.interpretVoiceCommandWithGemini(
                        utterance = clean,
                        installedAppNames = _installedApps.value.map { it.label },
                        contextSummary = buildLiveContextSummary(),
                        preferredLanguageHint = languageHint
                    )
                    val resolvedCmd = resolution.command
                    var actionSummary = ""
                    if (resolvedCmd != null) {
                        actionSummary = executeLocalCommand(resolvedCmd, clean)
                        _lastExecutedVoiceAction.value = actionSummary
                        launch {
                            firestoreRepo.appendAiMessage(
                                userId = currentUserId,
                                role = "TOOL",
                                content = actionSummary,
                                modelTag = "NEO Voice OS (Gemini)",
                                toolSummary = actionSummary
                            )
                        }
                    }
                    val finalReply = if (actionSummary.isNotBlank() && resolution.spokenReply.isBlank()) {
                        actionSummary
                    } else {
                        resolution.spokenReply
                    }
                    launch {
                        firestoreRepo.appendAiMessage(
                            userId = currentUserId,
                            role = "MODEL",
                            content = finalReply,
                            modelTag = "Gemini Live Voice OS",
                            toolSummary = actionSummary
                        )
                    }
                    _aiStreamState.value = AiStreamState.Idle
                    onSpeakReply(finalReply)
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(VM_TAG, "Tier 2 voice router fallback to chat stream", e)
                }
            }

            // Fallback to full streaming AI reply (supports BYOK providers too)
            sendAiPrompt(prompt = clean, onSpeakReply = onSpeakReply)
        }
    }

    /**
     * Direct Native Audio Turn via Gemini Multimodal: understands spoken Nepali, Hindi, English,
     * and ANY language straight from raw microphone audio (even when Android SpeechRecognizer lacks Nepali/Hindi!),
     * executes matched Android phone controls, and replies audibly with Gemini Human Voice!
     */
    fun processVoiceOsAudio(
        audioBytes: ByteArray,
        mimeType: String,
        languageHint: String,
        onTranscript: (String) -> Unit,
        onSpeakReply: (String) -> Unit
    ) {
        if (audioBytes.size < 256) {
            val retry = when {
                languageHint.contains("Nepali", ignoreCase = true) ->
                    "हजुर, आवाज एकदम सानो आयो। कृपया अलिकति नजिकबाट बोल्नुहोस् न!"
                languageHint.contains("Hindi", ignoreCase = true) ->
                    "आवाज़ बहुत धीमी थी, कृपया थोड़ा पास से बोलिए ना!"
                else -> "That audio clip was too short — please hold or tap and speak clearly."
            }
            onSpeakReply(retry)
            return
        }

        viewModelScope.launch {
            _aiStreamState.value = AiStreamState.Loading
            _lastExecutedVoiceAction.value = null
            try {
                val result = neuralVoice.transcribeAndRouteAudioWithGemini(
                    audioBytes = audioBytes,
                    mimeType = mimeType,
                    preferredLanguageHint = languageHint,
                    installedAppNames = _installedApps.value.map { it.label },
                    contextSummary = buildLiveContextSummary()
                )

                val transcript = result.userTranscript.ifBlank { "(Voice message)" }
                onTranscript(transcript)
                launch {
                    firestoreRepo.appendAiMessage(currentUserId, "USER", transcript)
                }

                // Prefer Gemini's structured command, or fallback to fast local matcher on the transcript
                val cmd = result.command ?: aiEngine.detectLocalToolCommand(transcript)
                var actionSummary = ""
                if (cmd != null) {
                    actionSummary = executeLocalCommand(cmd, transcript)
                    _lastExecutedVoiceAction.value = actionSummary
                    launch {
                        firestoreRepo.appendAiMessage(
                            userId = currentUserId,
                            role = "TOOL",
                            content = actionSummary,
                            modelTag = "NEO Voice OS (${result.detectedLanguage})",
                            toolSummary = actionSummary
                        )
                    }
                }

                val finalReply = result.spokenReply.ifBlank {
                    if (actionSummary.isNotBlank()) actionSummary
                    else "Got it! How else can I help you?"
                }

                launch {
                    firestoreRepo.appendAiMessage(
                        userId = currentUserId,
                        role = "MODEL",
                        content = finalReply,
                        modelTag = "Gemini Live Voice (${result.detectedLanguage})",
                        toolSummary = actionSummary
                    )
                }
                _aiStreamState.value = AiStreamState.Idle
                onSpeakReply(finalReply)
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Native audio turn timed out", e)
                val msg = when {
                    languageHint.contains("Nepali", ignoreCase = true) ->
                        "माफ गर्नुहोस्, नेट अलिकति ढिलो भयो। फेरि एकपटक प्रयास गर्नुहोस् है!"
                    languageHint.contains("Hindi", ignoreCase = true) ->
                        "माफ़ कीजिए, नेटवर्क थोड़ा धीमा था। एक बार फिर कोशिश कीजिए!"
                    else -> "Voice connection timed out. Please try speaking again."
                }
                _aiStreamState.value = AiStreamState.Error(msg)
                onSpeakReply(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Native audio turn failed", e)
                val msg = e.localizedMessage ?: "Unable to process voice audio right now."
                _aiStreamState.value = AiStreamState.Error(msg)
                onSpeakReply(
                    if (languageHint.contains("Nepali", ignoreCase = true)) {
                        "माफ गर्नुहोस्, अहिले अडियो प्रोसेस गर्न समस्या आयो। एकछिनमा फेरि बोल्नुहोस् है!"
                    } else {
                        "Sorry, I couldn't process that audio right now. Please try again."
                    }
                )
            }
        }
    }

    private fun buildWarmActionReply(
        cmd: LocalToolCommand,
        technicalSummary: String,
        spoken: String,
        languageHint: String
    ): String {
        val isNepali = languageHint.contains("Nepali", ignoreCase = true) ||
            spoken.any { it in '\u0900'..'\u097F' } && !languageHint.contains("Hindi", ignoreCase = true)
        val isHindi = languageHint.contains("Hindi", ignoreCase = true)

        if (isNepali) {
            return when (cmd) {
                is LocalToolCommand.OpenSystemSetting -> "हजुर, मैले ${cmd.sector.label} सेटिङ खोलिदिएँ है!"
                is LocalToolCommand.OpenCameraAndClick ->
                    if (cmd.autoShutter) "हजुर, क्यामेरा खोलेर फोटो खिच्न तयार पारिदिएँ!" else "हजुर, क्यामेरा खोलिदिएँ है!"
                is LocalToolCommand.CallContact -> "हजुर, ${cmd.query} लाई कल गर्न स्क्रिनमा तयार छ — कन्फर्म गर्नुहोस् है!"
                is LocalToolCommand.SetAlarm -> "पक्कै! मैले अलार्म सेट गर्न घडी खोलिदिएँ है।"
                is LocalToolCommand.SetRingerMode -> "हजुर, फोनको रिङ्गर मोड मिलाइदिएँ है!"
                is LocalToolCommand.AdjustVolume -> "हजुर, आवाज एडजस्ट गरिदिएँ है!"
                is LocalToolCommand.ToggleTorch -> if (cmd.enable) "हजुर, टर्च बालिदिएँ है!" else "हजुर, टर्च निभाइदिएँ है!"
                is LocalToolCommand.CleanCacheAndBoost -> "हजुर, फोनको क्यास सफा गरेर मेमोरी बुस्ट गरिदिँदैछु है!"
                is LocalToolCommand.RunSecurityScan -> "पक्कै! मैले सबै एपहरूको सेक्युरिटी स्क्यान सुरु गरिदिएँ है।"
                is LocalToolCommand.SwitchTheme -> "हजुर, थिम परिवर्तन गरिदिएँ है — कस्तो लाग्यो?"
                is LocalToolCommand.LogWater -> "धेरै राम्रो! मैले ${cmd.amountMl} मिलिलिटर पानी लग गरिदिएँ, स्वस्थ रहनुहोस् है!"
                is LocalToolCommand.StartTimer -> "पक्कै! ${cmd.minutes} मिनेटको फोकस टाइमर सुरु भइसक्यो है।"
                is LocalToolCommand.OpenAppQuery -> "हजुर, ${cmd.appName} खोलिदिएँ है!"
                else -> "हजुर, काम भयो है! $technicalSummary"
            }
        }
        if (isHindi) {
            return when (cmd) {
                is LocalToolCommand.OpenSystemSetting -> "बिल्कुल! मैंने ${cmd.sector.label} सेटिंग खोल दी है।"
                is LocalToolCommand.OpenCameraAndClick ->
                    if (cmd.autoShutter) "बिल्कुल! कैमरा खोलकर फोटो लेने के लिए तैयार है।" else "जी, मैंने कैमरा खोल दिया है!"
                is LocalToolCommand.CallContact -> "जी, ${cmd.query} को कॉल करने के लिए स्क्रीन पर तैयार है — बस कन्फर्म कर दीजिए!"
                is LocalToolCommand.SetAlarm -> "बिल्कुल! मैंने अलार्म सेट कर दिया है।"
                is LocalToolCommand.SetRingerMode -> "जी, फ़ोन का रिंगर मोड बदल दिया है!"
                is LocalToolCommand.AdjustVolume -> "जी, आवाज़ एडजस्ट कर दी है!"
                is LocalToolCommand.ToggleTorch -> if (cmd.enable) "जी, टॉर्च जला दी है!" else "जी, टॉर्च बंद कर दी है!"
                is LocalToolCommand.CleanCacheAndBoost -> "बिल्कुल! मैं कैश साफ करके फ़ोन को बूस्ट कर रहा हूँ।"
                is LocalToolCommand.RunSecurityScan -> "जी, मैंने सभी ऐप्स का सिक्योरिटी स्कैन शुरू कर दिया है।"
                is LocalToolCommand.OpenAppQuery -> "बिल्कुल! मैंने ${cmd.appName} खोल दिया है!"
                else -> "जी, काम हो गया! $technicalSummary"
            }
        }
        return when (cmd) {
            is LocalToolCommand.OpenSystemSetting -> "Sure thing! I've opened ${cmd.sector.label} settings for you."
            is LocalToolCommand.OpenCameraAndClick ->
                if (cmd.autoShutter) "Opening the camera right now — get ready to smile!" else "Sure, opening your camera now."
            is LocalToolCommand.ToggleTorch -> if (cmd.enable) "Done! Your flashlight is on." else "Got it, flashlight is off now."
            is LocalToolCommand.CleanCacheAndBoost -> "On it! Cleaning temporary cache and boosting your memory now."
            is LocalToolCommand.RunSecurityScan -> "Starting a full security check across all your installed apps right now."
            is LocalToolCommand.LogWater -> "Awesome! I logged ${cmd.amountMl} milliliters of water for you — stay hydrated!"
            else -> "Got it! $technicalSummary"
        }
    }

    /**
     * Runs a Spotlight command immediately without forcing navigation unless the command opens a tab or needs full AI chat.
     */
    fun runSpotlightCommand(commandText: String) {
        val clean = commandText.trim()
        if (clean.isBlank()) return
        val cmd = aiEngine.detectLocalToolCommand(clean)
        if (cmd != null) {
            viewModelScope.launch {
                val summary = executeLocalCommand(cmd, clean)
                showMessage(summary)
            }
        } else {
            _selectedDestination.value = NeoDestination.AI
            sendAiPrompt(clean)
        }
    }

    private suspend fun executeLocalToolIfMatched(prompt: String): String {
        val cmd = aiEngine.detectLocalToolCommand(prompt) ?: return ""
        return executeLocalCommand(cmd, prompt)
    }

    private suspend fun executeLocalCommand(cmd: LocalToolCommand, prompt: String): String {
        return when (cmd) {
            is LocalToolCommand.OpenCameraAndClick -> {
                if (!deviceControl.hasPermission(Manifest.permission.CAMERA)) {
                    _pendingDeviceAction.value = PendingDeviceAction.RequestPermission(
                        permission = Manifest.permission.CAMERA,
                        title = "Camera Permission Needed",
                        rationale = "Allow NEO Launcher to access your camera so it can open the shutter and click photos by voice.",
                        retryPrompt = prompt
                    )
                    "Camera permission is required first. Showing permission request."
                } else {
                    _pendingDeviceAction.value = PendingDeviceAction.CapturePhoto(cmd.autoShutter)
                    if (cmd.autoShutter) "Opened NEO Voice Camera with automatic shutter." else "Opened NEO Voice Camera."
                }
            }
            is LocalToolCommand.CallContact -> {
                val digitsOnly = cmd.query.filter { it.isDigit() || it == '+' }
                if (digitsOnly.length >= 5 && digitsOnly.length >= cmd.query.replace(" ", "").length - 2) {
                    _pendingDeviceAction.value = PendingDeviceAction.ConfirmCall(
                        displayName = digitsOnly,
                        phoneNumber = digitsOnly,
                        canDirectCall = deviceControl.hasPermission(Manifest.permission.CALL_PHONE)
                    )
                    "Ready to dial $digitsOnly. Confirm on screen to place the call."
                } else if (!deviceControl.hasPermission(Manifest.permission.READ_CONTACTS)) {
                    _pendingDeviceAction.value = PendingDeviceAction.RequestPermission(
                        permission = Manifest.permission.READ_CONTACTS,
                        title = "Contacts Permission Needed",
                        rationale = "Allow NEO Launcher to read your contacts to find \"${cmd.query}\" and prepare the call.",
                        retryPrompt = prompt
                    )
                    "Contacts permission is required to look up \"${cmd.query}\". Showing permission request."
                } else {
                    val contact = deviceControl.findContactByName(cmd.query)
                    if (contact != null) {
                        _pendingDeviceAction.value = PendingDeviceAction.ConfirmCall(
                            displayName = contact.displayName,
                            phoneNumber = contact.phoneNumber,
                            canDirectCall = deviceControl.hasPermission(Manifest.permission.CALL_PHONE)
                        )
                        "Found ${contact.displayName} (${contact.phoneNumber}). Confirm on screen to dial or call."
                    } else {
                        "No contact named \"${cmd.query}\" was found in your address book."
                    }
                }
            }
            is LocalToolCommand.SendSms -> {
                val resolvedPhone = resolvePhoneOrLookup(cmd.recipientQuery)
                deviceControl.composeSms(resolvedPhone, cmd.message)
                    .getOrElse { "Could not open SMS app." }
            }
            is LocalToolCommand.SendWhatsApp -> {
                val resolvedPhone = resolvePhoneOrLookup(cmd.recipientQuery)
                deviceControl.composeWhatsApp(resolvedPhone, cmd.message)
                    .getOrElse { "Could not open WhatsApp." }
            }
            is LocalToolCommand.ComposeEmail -> {
                deviceControl.composeEmail(cmd.recipient, cmd.subject, cmd.body)
                    .getOrElse { "Could not open Email app." }
            }
            is LocalToolCommand.SetAlarm -> {
                deviceControl.setSystemAlarm(cmd.hour, cmd.minute, cmd.label)
                    .getOrElse { "Could not open system Clock alarm." }
            }
            is LocalToolCommand.OpenSystemSetting -> {
                deviceControl.openSystemSettings(cmd.sector)
                    .getOrElse { "Could not open ${cmd.sector.label} settings." }
            }
            is LocalToolCommand.SetRingerMode -> {
                deviceControl.setRingerMode(cmd.mode)
            }
            is LocalToolCommand.AdjustVolume -> {
                val res = deviceControl.adjustMediaVolume(cmd.action, cmd.targetPercent)
                _mediaVolume.value = launcherEngine.getMediaVolumeFraction()
                res
            }
            is LocalToolCommand.MediaControl -> {
                val key = when (cmd.action.uppercase()) {
                    "NEXT" -> android.view.KeyEvent.KEYCODE_MEDIA_NEXT
                    "PREVIOUS" -> android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS
                    else -> android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                }
                triggerMediaKey(key)
                when (cmd.action.uppercase()) {
                    "NEXT" -> "Switched to next audio track."
                    "PREVIOUS" -> "Switched to previous audio track."
                    else -> if (ambientMedia.isPlaying.value) "Playing ${ambientMedia.currentTrack.title}." else "Paused audio playback."
                }
            }
            is LocalToolCommand.SearchWeb -> {
                deviceControl.searchWeb(cmd.query).getOrElse { "Could not open web search." }
            }
            is LocalToolCommand.SearchYouTube -> {
                deviceControl.searchYouTube(cmd.query).getOrElse { "Could not open YouTube search." }
            }
            is LocalToolCommand.NavigateMaps -> {
                deviceControl.navigateMaps(cmd.destination).getOrElse { "Could not open Maps." }
            }
            is LocalToolCommand.CleanCacheAndBoost -> {
                cleanDeviceCaches()
                "Started NEO Cache Cleaner & RAM optimization."
            }
            is LocalToolCommand.RunSecurityScan -> {
                openHubTab(HubTab.CLEANER_GUARD)
                runFullSecurityScan()
                "Running full installed-app Security & Privacy scan."
            }
            is LocalToolCommand.CheckDeviceStatus -> {
                val snap = deviceHealth.inspectMemoryAndStorage()
                _memoryStorage.value = snap
                val ramPct = (snap.ramUsedFraction * 100).toInt()
                val storageFree = DeviceHealthEngine.formatBytes(snap.availStorageBytes)
                val b = _battery.value
                "Battery is at ${b.percent}%${if (b.isCharging) " (charging)" else ""}. RAM usage is $ramPct% (${DeviceHealthEngine.formatBytes(snap.availRamBytes)} free) with $storageFree storage available."
            }
            is LocalToolCommand.TakeQuickNote -> {
                saveQuickNote(cmd.title, cmd.body)
                "Saved note: \"${cmd.body.take(60)}\"."
            }
            is LocalToolCommand.SwitchHomeLayout -> {
                val current = homeLayoutConfig.value
                updateHomeLayoutConfig(
                    current.copy(
                        mode = if (cmd.clean3D) com.example.data.local.HomeLayoutMode.CLEAN_3D_MINIMAL
                        else com.example.data.local.HomeLayoutMode.FULL_DASHBOARD
                    )
                )
                _selectedDestination.value = NeoDestination.HOME
                if (cmd.clean3D) "Switched to Clean 3D Minimal Home." else "Switched to Full Smart Dashboard Home."
            }
            is LocalToolCommand.NavigateDestination -> {
                val dest = NeoDestination.entries.firstOrNull { it.name.equals(cmd.destination, ignoreCase = true) }
                    ?: NeoDestination.HOME
                _selectedDestination.value = dest
                "Opened ${dest.name.lowercase().replaceFirstChar { it.uppercase() }}."
            }
            is LocalToolCommand.EnableZenFocusMode -> {
                setThemeMode(NeoThemeMode.OBSIDIAN_DARK)
                updateHomeLayoutConfig(homeLayoutConfig.value.copy(mode = com.example.data.local.HomeLayoutMode.CLEAN_3D_MINIMAL))
                setTimerDuration(cmd.minutes)
                startOrPauseTimer()
                if (!ambientMedia.isPlaying.value) {
                    ambientMedia.togglePlayPause()
                    _musicPlaying.value = ambientMedia.isPlaying.value
                }
                _selectedDestination.value = NeoDestination.HOME
                "Zen Focus Mode activated: Clean 3D Minimal Home, ${cmd.minutes}m timer & ambient focus soundscape."
            }
            is LocalToolCommand.RunSmartScene -> {
                runSmartScene(cmd.sceneKey)
                "Activated Smart Home scene: ${cmd.sceneKey}."
            }
            is LocalToolCommand.SwitchTheme -> {
                val mode = NeoThemeMode.entries.firstOrNull { it.name == cmd.modeName } ?: NeoThemeMode.OBSIDIAN_DARK
                setThemeMode(mode)
                "Switched NEO theme to ${mode.name.replace('_', ' ')}."
            }
            is LocalToolCommand.OpenInternalTool -> {
                val tab = HubTab.entries.firstOrNull { it.name == cmd.toolKey } ?: HubTab.COMPASS
                openHubTab(tab)
                "Opened NEO ${tab.label}."
            }
            is LocalToolCommand.OpenAppQuery -> {
                val match = searchApps(cmd.appName, includeHidden = true).firstOrNull()
                if (match != null) {
                    val result = launcherEngine.launchApp(match.packageName)
                    if (result.isSuccess) "Opened ${match.label}." else "Could not open ${match.label}."
                } else {
                    "No installed app matched \"${cmd.appName}\"."
                }
            }
            is LocalToolCommand.LogWater -> {
                firestoreRepo.logWaterIntake(currentUserId, cmd.amountMl, 1L, userProfile.value.waterGoalMl)
                "Logged +${cmd.amountMl} ml of water."
            }
            is LocalToolCommand.ToggleTorch -> {
                val res = launcherEngine.toggleTorch(cmd.enable)
                if (res.isSuccess) {
                    _torchEnabled.value = cmd.enable
                    if (cmd.enable) "Turned device flashlight ON." else "Turned device flashlight OFF."
                } else {
                    "Flashlight is unavailable on this device."
                }
            }
            is LocalToolCommand.StartTimer -> {
                setTimerDuration(cmd.minutes)
                startOrPauseTimer()
                "Started a ${cmd.minutes}-minute focus timer."
            }
            is LocalToolCommand.SaveMemory -> {
                firestoreRepo.addAiMemory(currentUserId, cmd.key, cmd.value, "USER_CONFIRMED")
                "Saved to NEO Memory: \"${cmd.value}\"."
            }
        }
    }

    private suspend fun resolvePhoneOrLookup(query: String): String {
        val digits = query.filter { it.isDigit() || it == '+' }
        if (digits.length >= 5) return digits
        if (query.isNotBlank() && deviceControl.hasPermission(Manifest.permission.READ_CONTACTS)) {
            val found = deviceControl.findContactByName(query)
            if (found != null) return found.phoneNumber
        }
        return ""
    }

    fun buildUserDataExportJson(): String {
        val root = JSONObject().apply {
            put("app", "NEO Launcher")
            put("exportedAt", System.currentTimeMillis())
            put("themeMode", userProfile.value.themeMode)
            put("waterGoalMl", userProfile.value.waterGoalMl)
            put("countdownsCount", countdowns.value.size)
            put("habitsCount", habits.value.size)
            put("memoriesCount", aiMemories.value.size)
            put("smartDevicesCount", smartDevices.value.size)
            put("notesCount", quickNotes.value.size)
            put("recordingsCount", voiceRecordings.value.size)
            put("countdowns", JSONArray(countdowns.value.map { it.title }))
            put("habits", JSONArray(habits.value.map { "${it.title} (streak ${it.streakCount})" }))
            put("memories", JSONArray(aiMemories.value.map { "${it.key}: ${it.value}" }))
        }
        return root.toString(2)
    }

    private fun buildLiveContextSummary(): String {
        val p = userProfile.value
        val w = _weather.value
        val todayWater = waterLogs.value.firstOrNull { it.dateKey == NeoFirestoreRepository.todayDateKey() }
        val nextCd = countdowns.value.firstOrNull { it.targetEpochMillis > System.currentTimeMillis() }
        val b = _battery.value
        return buildString {
            append("Theme=${p.themeMode}; ")
            if (w != null) append("Weather=${w.cityName} ${w.temperatureC.toInt()}C ${w.conditionLabel}; ")
            append("Water=${todayWater?.consumedMl ?: 0}/${p.waterGoalMl}ml; ")
            append("Battery=${b.percent}%; ")
            if (nextCd != null) append("NextEvent=${nextCd.title}")
        }
    }

    private fun handleStreamError(source: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(VM_TAG, "Firestore stream error ($source)", root)
        _syncError.value = root.localizedMessage ?: "Cloud sync issue ($source)"
    }
}
