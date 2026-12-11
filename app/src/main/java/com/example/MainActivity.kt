package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.MediaStore
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiNeuralVoiceEngine
import com.example.ai.NeoIntelligenceEngine
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.core.signOutGoogle
import com.example.data.local.AiProviderKind
import com.example.data.local.HomeLayoutMode
import com.example.data.local.LocalPreferencesStore
import com.example.data.local.LocalThemeConfig
import com.example.data.local.NeoLocalDatabase
import com.example.data.remote.NeoFirestoreRepository
import com.example.data.remote.WeatherRepository
import com.example.launcher.LauncherEngine
import com.example.tools.LiveVoiceSessionEngine
import com.example.tools.NEO_AMBIENT_TRACKS
import com.example.ui.components.GeminiLiveVoiceOverlay
import com.example.ui.components.NeoSpotlightCommandSheet
import com.example.ui.components.VoiceAutoShutterCameraDialog
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AppDrawerScreen
import com.example.ui.screens.AuthOnboardingScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ProductivityHubScreen
import com.example.ui.screens.SettingsCenterScreen
import com.example.ui.theme.LocalNeoTokens
import com.example.ui.theme.NeoLauncherTheme
import com.example.ui.theme.NeoThemeMode
import com.example.viewmodel.AiStreamState
import com.example.viewmodel.NeoDestination
import com.example.viewmodel.NeoLauncherViewModel
import com.example.viewmodel.PendingDeviceAction
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private data class NavTabItem(
    val destination: NeoDestination,
    val label: String,
    val icon: ImageVector,
    val tag: String
)

private val NEO_NAV_ITEMS = listOf(
    NavTabItem(NeoDestination.HOME, "Home", Icons.Rounded.Home, "nav_home"),
    NavTabItem(NeoDestination.APPS, "Apps", Icons.Rounded.Apps, "nav_apps"),
    NavTabItem(NeoDestination.AI, "NEO AI", Icons.Rounded.AutoAwesome, "nav_ai"),
    NavTabItem(NeoDestination.PRODUCTIVITY, "Hub", Icons.Rounded.Dashboard, "nav_hub"),
    NavTabItem(NeoDestination.SETTINGS, "Settings", Icons.Rounded.Settings, "nav_settings")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MUST be the first Firebase/AppCheck call before setContent or ViewModels
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            NeoLauncherRoot()
        }
    }
}

@Composable
private fun NeoLauncherRoot() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()

    val localPrefs = remember(appContext) { LocalPreferencesStore(appContext) }
    val localThemeConfig by localPrefs.themeConfig.collectAsStateWithLifecycle(initialValue = LocalThemeConfig())

    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val activeUser = currentUser
    if (activeUser == null) {
        NeoLauncherTheme(
            themeMode = localThemeConfig.themeMode,
            dayStartHour = localThemeConfig.dayStartHour,
            nightStartHour = localThemeConfig.nightStartHour
        ) {
            AuthOnboardingScreen(
                themeMode = localThemeConfig.themeMode,
                onSelectTheme = { mode: NeoThemeMode ->
                    scope.launch { localPrefs.saveTheme(mode) }
                },
                onAuthSuccess = { /* authStateFlow automatically transitions to authenticated shell */ }
            )
        }
    } else {
        key(activeUser.uid) {
            AuthenticatedNeoShell(
                user = activeUser,
                localPrefs = localPrefs
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthenticatedNeoShell(
    user: FirebaseUser,
    localPrefs: LocalPreferencesStore
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val launcherEngine = remember(appContext) { LauncherEngine(appContext) }
    val neuralVoiceEngine = remember(appContext) { GeminiNeuralVoiceEngine(appContext) }

    val viewModel: NeoLauncherViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val localDao = NeoLocalDatabase.getInstance(appContext).dao()
                val firestoreRepo = NeoFirestoreRepository(appContext)
                val weatherRepo = WeatherRepository(localDao)
                val aiEngine = NeoIntelligenceEngine()
                val compassEngine = com.example.tools.CompassSensorEngine(appContext)
                val voiceRecorder = com.example.tools.VoiceRecorderEngine(appContext)
                val smartBridgeClient = com.example.tools.SmartHomeBridgeClient()
                val byokAiClient = com.example.ai.ByokAiClient()
                val deviceControl = com.example.tools.DeviceControlEngine(appContext)
                val deviceHealth = com.example.tools.DeviceHealthEngine(appContext)
                val ambientMedia = com.example.tools.AmbientMediaEngine()
                NeoLauncherViewModel(
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: "NEO User",
                    firestoreRepo = firestoreRepo,
                    localDao = localDao,
                    localPrefs = localPrefs,
                    weatherRepo = weatherRepo,
                    launcherEngine = launcherEngine,
                    aiEngine = aiEngine,
                    compassEngine = compassEngine,
                    voiceRecorder = voiceRecorder,
                    smartBridgeClient = smartBridgeClient,
                    byokAiClient = byokAiClient,
                    deviceControl = deviceControl,
                    deviceHealth = deviceHealth,
                    ambientMedia = ambientMedia,
                    neuralVoice = neuralVoiceEngine
                )
            }
        }
    )

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val homeLayout by viewModel.homeLayoutConfig.collectAsStateWithLifecycle()
    val destination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val liveVoiceOpen by viewModel.liveVoiceOpen.collectAsStateWithLifecycle()
    val spotlightOpen by viewModel.spotlightOpen.collectAsStateWithLifecycle()
    val lastExecutedAction by viewModel.lastExecutedVoiceAction.collectAsStateWithLifecycle()
    val pendingDeviceAction by viewModel.pendingDeviceAction.collectAsStateWithLifecycle()
    val messages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val streamState by viewModel.aiStreamState.collectAsStateWithLifecycle()
    val byokConfig by viewModel.byokConfig.collectAsStateWithLifecycle()
    val aiMode by viewModel.aiMode.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val notes by viewModel.quickNotes.collectAsStateWithLifecycle()
    val miniPlayerVisible by viewModel.miniPlayerVisible.collectAsStateWithLifecycle()
    val ambientPlaying by viewModel.ambientPlaying.collectAsStateWithLifecycle()
    val ambientTrackIndex by viewModel.ambientTrackIndex.collectAsStateWithLifecycle()

    var pendingRetryPrompt by remember { mutableStateOf<String?>(null) }
    var pendingCallPhoneNumber by remember { mutableStateOf<String?>(null) }

    // Global Live Voice OS Engine with Gemini Neural Human Voice & Native Multilingual Audio
    val liveEngine = remember(context, neuralVoiceEngine) { LiveVoiceSessionEngine(context, neuralVoiceEngine) }
    val livePhase by liveEngine.phase.collectAsStateWithLifecycle()
    val liveRms by liveEngine.rmsLevel.collectAsStateWithLifecycle()
    val liveTranscript by liveEngine.liveTranscript.collectAsStateWithLifecycle()
    val liveError by liveEngine.errorMessage.collectAsStateWithLifecycle()
    val voiceLocale by liveEngine.voiceLocale.collectAsStateWithLifecycle()
    val voicePersona by liveEngine.voicePersona.collectAsStateWithLifecycle()
    val voiceInputMode by liveEngine.voiceInputMode.collectAsStateWithLifecycle()
    val speakingEngineLabel by liveEngine.speakingEngineLabel.collectAsStateWithLifecycle()
    val isNativeRecording by liveEngine.isNativeRecording.collectAsStateWithLifecycle()
    val handsFreeLoop by liveEngine.handsFreeLoop.collectAsStateWithLifecycle()

    DisposableEffect(liveEngine) {
        onDispose { liveEngine.destroy() }
    }

    fun sendLivePrompt(spoken: String) {
        liveEngine.setThinking(spoken)
        viewModel.processVoiceOsPrompt(
            spoken = spoken,
            languageHint = liveEngine.voiceLocale.value.promptHint,
            onSpeakReply = { reply ->
                if (viewModel.liveVoiceOpen.value && viewModel.pendingDeviceAction.value == null) {
                    liveEngine.speakReply(reply, resumeListeningAfter = true)
                }
            }
        )
    }

    fun sendLiveAudioTurn(audioBytes: ByteArray, mimeType: String) {
        viewModel.processVoiceOsAudio(
            audioBytes = audioBytes,
            mimeType = mimeType,
            languageHint = liveEngine.voiceLocale.value.promptHint,
            onTranscript = { transcript ->
                liveEngine.updateLiveTranscript(transcript)
            },
            onSpeakReply = { reply ->
                if (viewModel.liveVoiceOpen.value && viewModel.pendingDeviceAction.value == null) {
                    liveEngine.speakReply(reply, resumeListeningAfter = true)
                }
            }
        )
    }

    val liveMicPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshDeviceState()
        if (granted) {
            liveEngine.startSession(
                onFinalSpeech = { spoken -> sendLivePrompt(spoken) },
                onAudioCaptured = { bytes, mime -> sendLiveAudioTurn(bytes, mime) }
            )
        } else {
            viewModel.showMessage("Mic permission denied — you can still type or tap voice commands in Live OS.")
        }
    }

    // Start/stop Live Voice engine in sync with global ViewModel state
    LaunchedEffect(liveVoiceOpen) {
        if (liveVoiceOpen) {
            val micGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (micGranted) {
                liveEngine.startSession(
                    onFinalSpeech = { spoken -> sendLivePrompt(spoken) },
                    onAudioCaptured = { bytes, mime -> sendLiveAudioTurn(bytes, mime) }
                )
            } else {
                liveMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else {
            liveEngine.stopSession()
        }
    }

    // Pause Live Voice cleanly if a camera shutter or call confirmation needs foreground hardware
    LaunchedEffect(pendingDeviceAction) {
        if (pendingDeviceAction != null && liveVoiceOpen) {
            liveEngine.stopSession()
            viewModel.closeLiveVoice()
        }
    }

    val actionPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshDeviceState()
        val retry = pendingRetryPrompt
        pendingRetryPrompt = null
        if (granted && !retry.isNullOrBlank()) {
            viewModel.runSpotlightCommand(retry)
        } else if (!granted) {
            viewModel.showMessage("Permission denied. Enable it anytime in Settings → Permission Center.")
        }
    }

    val directCallPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshDeviceState()
        val num = pendingCallPhoneNumber
        pendingCallPhoneNumber = null
        if (!num.isNullOrBlank()) {
            viewModel.confirmPlaceCall(num, preferDirectCall = granted)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val defaultHomeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDeviceState()
    }

    val requestDefaultLauncher: () -> Unit = {
        runCatching {
            defaultHomeLauncher.launch(launcherEngine.createDefaultHomeRoleIntent())
        }.onFailure {
            viewModel.showMessage("Open Android Settings → Default Apps → Home App to select NEO.")
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDeviceState()
                viewModel.refreshInstalledApps()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = destination != NeoDestination.HOME) {
        viewModel.navigateTo(NeoDestination.HOME)
    }

    val imeVisible = WindowInsets.isImeVisible

    NeoLauncherTheme(
        themeMode = profile.resolvedThemeMode(),
        dayStartHour = profile.dayStartHour.toInt(),
        nightStartHour = profile.nightStartHour.toInt()
    ) {
        val tokens = LocalNeoTokens.current

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.background)
        ) {
            val useNavigationRail = maxWidth >= 600.dp
            val isClean3DHome = destination == NeoDestination.HOME && homeLayout.mode == HomeLayoutMode.CLEAN_3D_MINIMAL
            val showFloatingVoiceButton = !imeVisible && destination != NeoDestination.AI && !isClean3DHome

            Scaffold(
                containerColor = tokens.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (showFloatingVoiceButton) {
                        SmallFloatingActionButton(
                            onClick = { viewModel.openLiveVoice() },
                            shape = CircleShape,
                            containerColor = tokens.primary,
                            contentColor = if (tokens.isDark) tokens.background else Color.White,
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                            modifier = Modifier.testTag("global_live_voice_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Start NEO Live Voice Controller",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useNavigationRail && !imeVisible) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(thickness = 0.75.dp, color = tokens.outlineSubtle)
                            NavigationBar(
                                containerColor = tokens.surface,
                                contentColor = tokens.textPrimary,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                NEO_NAV_ITEMS.forEach { item ->
                                    val selected = destination == item.destination
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.navigateTo(item.destination) },
                                        icon = {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = item.label,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = item.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = if (tokens.isDark) tokens.background else Color.White,
                                            selectedTextColor = tokens.primary,
                                            indicatorColor = tokens.primary,
                                            unselectedIconColor = tokens.textSecondary,
                                            unselectedTextColor = tokens.textSecondary
                                        ),
                                        modifier = Modifier.testTag(item.tag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = tokens.surface,
                            contentColor = tokens.textPrimary,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            NEO_NAV_ITEMS.forEach { item ->
                                val selected = destination == item.destination
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(item.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = if (tokens.isDark) tokens.background else Color.White,
                                        selectedTextColor = tokens.primary,
                                        indicatorColor = tokens.primary,
                                        unselectedIconColor = tokens.textSecondary,
                                        unselectedTextColor = tokens.textSecondary
                                    ),
                                    modifier = Modifier.testTag(item.tag)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        // Persistent Compact Minimizable Mini Music Player Bar across ALL screens
                        AnimatedVisibility(
                            visible = miniPlayerVisible && !imeVisible,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            val currentTrack = NEO_AMBIENT_TRACKS[ambientTrackIndex.coerceIn(NEO_AMBIENT_TRACKS.indices)]
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = tokens.elevatedSurface,
                                border = BorderStroke(1.dp, tokens.primary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .testTag("persistent_mini_music_bar")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(tokens.primary.copy(alpha = 0.18f))
                                    ) {
                                        Icon(
                                            imageVector = if (ambientPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = tokens.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = currentTrack.title,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (ambientPlaying) "Playing • ${currentTrack.category}" else "Paused • NEO Audio",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.textSecondary,
                                            maxLines = 1
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MiniBarIcon(
                                            icon = Icons.Rounded.SkipPrevious,
                                            description = "Previous",
                                            tint = tokens.textSecondary,
                                            onClick = { viewModel.triggerMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
                                        )
                                        MiniBarIcon(
                                            icon = if (ambientPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            description = if (ambientPlaying) "Pause" else "Play",
                                            tint = tokens.primary,
                                            onClick = { viewModel.triggerMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
                                        )
                                        MiniBarIcon(
                                            icon = Icons.Rounded.SkipNext,
                                            description = "Next",
                                            tint = tokens.textSecondary,
                                            onClick = { viewModel.triggerMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) }
                                        )
                                        MiniBarIcon(
                                            icon = Icons.Rounded.Close,
                                            description = "Close mini player",
                                            tint = tokens.textSecondary,
                                            onClick = { viewModel.dismissMiniPlayer() }
                                        )
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (destination) {
                                NeoDestination.HOME -> HomeDashboardScreen(
                                    viewModel = viewModel,
                                    launcherEngine = launcherEngine,
                                    onRequestDefaultLauncher = requestDefaultLauncher
                                )
                                NeoDestination.APPS -> AppDrawerScreen(
                                    viewModel = viewModel,
                                    launcherEngine = launcherEngine
                                )
                                NeoDestination.AI -> AiAssistantScreen(
                                    viewModel = viewModel,
                                    onSpeakWithHumanVoice = { text -> liveEngine.speakOneShot(text) }
                                )
                                NeoDestination.PRODUCTIVITY -> ProductivityHubScreen(
                                    viewModel = viewModel
                                )
                                NeoDestination.SETTINGS -> SettingsCenterScreen(
                                    viewModel = viewModel,
                                    userEmail = user.email,
                                    onRequestDefaultLauncher = requestDefaultLauncher,
                                    onSignOut = {
                                        signOutGoogle(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Global Universal Spotlight Command Sheet
            if (spotlightOpen) {
                NeoSpotlightCommandSheet(
                    installedApps = installedApps,
                    notes = notes,
                    onLaunchApp = { viewModel.launchApp(it) },
                    onRunCommand = { viewModel.runSpotlightCommand(it) },
                    onOpenLiveVoice = { viewModel.openLiveVoice() },
                    onDismiss = { viewModel.closeSpotlight() }
                )
            }

            // Global Gemini Live Voice OS Studio Overlay
            if (liveVoiceOpen) {
                val activeProviderSummary = if (byokConfig.activeProvider == AiProviderKind.NEO_CLOUD) {
                    "${aiMode.badge} • NEO Cloud"
                } else {
                    "${byokConfig.activeProvider.label} • ${byokConfig.currentModelId()}"
                }
                val latestReply = when (val st = streamState) {
                    is AiStreamState.Streaming -> st.partialText
                    is AiStreamState.Error -> st.message
                    else -> messages.lastOrNull { it.role == "MODEL" || it.role == "TOOL" }?.content.orEmpty()
                }
                GeminiLiveVoiceOverlay(
                    phase = livePhase,
                    rmsLevel = liveRms,
                    liveTranscript = liveTranscript,
                    latestReply = latestReply,
                    lastExecutedAction = lastExecutedAction,
                    errorMessage = liveError,
                    activeProviderLabel = activeProviderSummary,
                    speakingEngineLabel = speakingEngineLabel,
                    voiceLocale = voiceLocale,
                    voicePersona = voicePersona,
                    voiceInputMode = voiceInputMode,
                    isNativeRecording = isNativeRecording,
                    handsFreeLoop = handsFreeLoop,
                    onSelectLocale = { liveEngine.setVoiceLocale(it) },
                    onSelectPersona = { liveEngine.setVoicePersona(it) },
                    onToggleInputMode = { liveEngine.toggleVoiceInputMode() },
                    onToggleHandsFree = { liveEngine.toggleHandsFreeLoop() },
                    onOrbTap = { liveEngine.onOrbPrimaryAction() },
                    onQuickVoiceCommand = { cmd -> sendLivePrompt(cmd) },
                    onSendToChat = { text ->
                        liveEngine.stopSession()
                        viewModel.sendLiveTextToChat(text)
                    },
                    onCopyFeedback = { msg -> viewModel.showMessage(msg) },
                    onEndSession = {
                        liveEngine.stopSession()
                        viewModel.closeLiveVoice()
                    }
                )
            }

            // Global Hardware / Permission Action Dialogs (accessible from ANY screen!)
            when (val action = pendingDeviceAction) {
                is PendingDeviceAction.CapturePhoto -> {
                    VoiceAutoShutterCameraDialog(
                        autoClick = action.autoShutter,
                        onPhotoCaptured = { bytes, bmp ->
                            viewModel.onCameraPhotoCaptured(bytes, bmp)
                        },
                        onFallbackSystemCamera = {
                            runCatching {
                                context.startActivity(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
                            }.onFailure {
                                viewModel.showMessage("No camera app available on this device.")
                            }
                        },
                        onDismiss = { viewModel.dismissPendingDeviceAction() }
                    )
                }

                is PendingDeviceAction.ConfirmCall -> {
                    AlertDialog(
                        onDismissRequest = { viewModel.dismissPendingDeviceAction() },
                        containerColor = tokens.surface,
                        titleContentColor = tokens.textPrimary,
                        textContentColor = tokens.textPrimary,
                        icon = { Icon(Icons.Rounded.Call, contentDescription = null, tint = tokens.primary) },
                        title = { Text("Call ${action.displayName}?") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Phone number: ${action.phoneNumber}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Choose Open Dialer to review before calling, or Direct Call with your Phone permission.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textSecondary
                                )
                            }
                        },
                        confirmButton = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = { viewModel.confirmPlaceCall(action.phoneNumber, preferDirectCall = false) }) {
                                    Text("Open Dialer")
                                }
                                TextButton(onClick = {
                                    if (action.canDirectCall) {
                                        viewModel.confirmPlaceCall(action.phoneNumber, preferDirectCall = true)
                                    } else {
                                        pendingCallPhoneNumber = action.phoneNumber
                                        viewModel.dismissPendingDeviceAction()
                                        directCallPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                                    }
                                }) {
                                    Text(if (action.canDirectCall) "Direct Call" else "Grant & Call")
                                }
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { viewModel.dismissPendingDeviceAction() }) { Text("Cancel") }
                        }
                    )
                }

                is PendingDeviceAction.RequestPermission -> {
                    AlertDialog(
                        onDismissRequest = { viewModel.dismissPendingDeviceAction() },
                        containerColor = tokens.surface,
                        titleContentColor = tokens.textPrimary,
                        textContentColor = tokens.textPrimary,
                        title = { Text(action.title) },
                        text = { Text(action.rationale) },
                        confirmButton = {
                            TextButton(onClick = {
                                pendingRetryPrompt = action.retryPrompt
                                viewModel.dismissPendingDeviceAction()
                                actionPermissionLauncher.launch(action.permission)
                            }) {
                                Text("Allow Permission")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { viewModel.dismissPendingDeviceAction() }) { Text("Not Now") }
                        }
                    )
                }

                null -> Unit
            }
        }
    }
}

@Composable
private fun MiniBarIcon(
    icon: ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}
